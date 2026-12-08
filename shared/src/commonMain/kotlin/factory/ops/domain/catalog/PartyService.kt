package factory.ops.domain.catalog

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class PartyService(
    private val store: FloorStore,
    private val clock: () -> String = { "2026-12-03T00:00:00Z" },
) {
    fun registerRequestingParty(
        actor: Actor,
        name: String,
        details: PartyDetails = PartyDetails(),
        contacts: List<Pair<String, String>> = emptyList(),
    ): Outcome<PartyRecord> =
        register(actor, kind = "CUSTOMER", name = name, details = details, contacts = contacts, allowed = ::canRegisterParty, refused = FloorMessages.CANNOT_ADD_PARTY)

    fun updateRequestingParty(
        actor: Actor,
        partyId: String,
        name: String,
        details: PartyDetails = PartyDetails(),
        contacts: List<Pair<String, String>> = emptyList(),
    ): Outcome<PartyRecord> =
        update(actor, partyId, kind = "CUSTOMER", name = name, details = details, contacts = contacts, allowed = ::canRegisterParty, refused = FloorMessages.CANNOT_ADD_PARTY)

    fun deactivateRequestingParty(actor: Actor, partyId: String): Outcome<PartyRecord> =
        deactivate(actor, partyId, kind = "CUSTOMER", allowed = ::canRegisterParty, refused = FloorMessages.CANNOT_ADD_PARTY)

    fun registerWorker(
        actor: Actor,
        name: String,
        details: PartyDetails = PartyDetails(),
        contacts: List<Pair<String, String>> = emptyList(),
    ): Outcome<PartyRecord> =
        register(actor, kind = "WORKER", name = name, details = details, contacts = contacts, allowed = ::canRegisterFloor, refused = FloorMessages.CANNOT_ADD_WORKER)

    fun updateWorker(
        actor: Actor,
        partyId: String,
        name: String,
        details: PartyDetails = PartyDetails(),
        contacts: List<Pair<String, String>> = emptyList(),
    ): Outcome<PartyRecord> =
        update(actor, partyId, kind = "WORKER", name = name, details = details, contacts = contacts, allowed = ::canRegisterFloor, refused = FloorMessages.CANNOT_ADD_WORKER)

    fun deactivateWorker(actor: Actor, partyId: String): Outcome<PartyRecord> {
        if (actor.userId == partyId || actor.roles == setOf("WORKER")) {
            return Outcome.Refused(FloorMessages.CANNOT_ADD_WORKER)
        }
        return deactivate(actor, partyId, kind = "WORKER", allowed = ::canRegisterFloor, refused = FloorMessages.CANNOT_ADD_WORKER)
    }

    fun requireActiveCustomer(actor: Actor, partyId: String): Outcome<PartyRecord> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) {
            return Outcome.Refused(FloorMessages.NO_FACTORY)
        }
        val party = store.findParty(partyId)
        if (party == null || party.factoryId != actor.factoryId || party.kind != "CUSTOMER" || party.status != "ACTIVE") {
            return Outcome.Refused(FloorMessages.PARTY_UNUSABLE)
        }
        return Outcome.Saved(party)
    }

    fun requireActiveWorker(actor: Actor, partyId: String): Outcome<PartyRecord> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) {
            return Outcome.Refused(FloorMessages.NO_FACTORY)
        }
        val party = store.findParty(partyId)
        if (party == null || party.factoryId != actor.factoryId || party.kind != "WORKER" || party.status != "ACTIVE") {
            return Outcome.Refused(FloorMessages.WORKER_UNASSIGNABLE)
        }
        return Outcome.Saved(party)
    }

    fun list(actor: Actor, kind: String): List<PartyRecord> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return store.listParties(actor.factoryId, kind)
    }

    fun contacts(actor: Actor, partyId: String): List<PartyContact> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        val party = store.findParty(partyId) ?: return emptyList()
        if (party.factoryId != actor.factoryId) return emptyList()
        return store.listContacts(partyId)
    }

    fun paymentsForWorker(actor: Actor, workerId: String): List<WorkerPayment> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return store.listWorkerPayments(actor.factoryId).filter { it.workerId == workerId }
    }

    private fun register(
        actor: Actor,
        kind: String,
        name: String,
        details: PartyDetails,
        contacts: List<Pair<String, String>> = emptyList(),
        allowed: (Actor) -> Boolean,
        refused: String,
    ): Outcome<PartyRecord> {
        if (!allowed(actor)) return Outcome.Refused(refused)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Outcome.Refused(FloorMessages.NAME_REQUIRED)
        if (store.findPartyByName(actor.factoryId, kind, trimmed) != null) {
            return Outcome.Refused(FloorMessages.PARTY_EXISTS)
        }
        val checked = checkedDetails(details) ?: return Outcome.Refused(detailsError(details))
        val extra = checkedContacts(contacts) ?: return Outcome.Refused(FloorMessages.PHONE_REQUIRED)
        val now = clock()
        val party = checked.copy(
            id = newId(),
            factoryId = actor.factoryId,
            kind = kind,
            name = trimmed,
            status = "ACTIVE",
        )
        store.insertParty(party, now, actor.userId)
        store.replaceContacts(party.id, extra.map { PartyContact(newId(), party.id, it.first, it.second) })
        store.audit(newId(), kind, "REGISTER", null, "ACTIVE ${party.name}", actor.userId, now)
        return Outcome.Saved(party)
    }

    private fun update(
        actor: Actor,
        partyId: String,
        kind: String,
        name: String,
        details: PartyDetails,
        contacts: List<Pair<String, String>>,
        allowed: (Actor) -> Boolean,
        refused: String,
    ): Outcome<PartyRecord> {
        if (!allowed(actor)) return Outcome.Refused(refused)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val party = store.findParty(partyId)
            ?: return Outcome.Refused(if (kind == "WORKER") FloorMessages.WORKER_UNASSIGNABLE else FloorMessages.PARTY_UNUSABLE)
        if (party.factoryId != actor.factoryId || party.kind != kind) {
            return Outcome.Refused(if (kind == "WORKER") FloorMessages.WORKER_UNASSIGNABLE else FloorMessages.PARTY_UNUSABLE)
        }
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Outcome.Refused(FloorMessages.NAME_REQUIRED)
        val named = store.findPartyByName(actor.factoryId, kind, trimmed)
        if (named != null && named.id != party.id) return Outcome.Refused(FloorMessages.PARTY_EXISTS)
        val checked = checkedDetails(details) ?: return Outcome.Refused(detailsError(details))
        val extra = checkedContacts(contacts) ?: return Outcome.Refused(FloorMessages.PHONE_REQUIRED)
        val saved = party.copy(
            name = trimmed,
            phone = checked.phone,
            address = checked.address,
            city = checked.city,
            region = checked.region,
            postalCode = checked.postalCode,
            gstin = checked.gstin,
            contactName = checked.contactName,
            email = checked.email,
        )
        store.updateParty(saved)
        store.replaceContacts(saved.id, extra.map { PartyContact(newId(), saved.id, it.first, it.second) })
        store.audit(newId(), kind, "UPDATE", party.name, saved.name, actor.userId, clock())
        return Outcome.Saved(saved)
    }

    private fun checkedDetails(details: PartyDetails): PartyRecord? {
        val gstin = details.gstin?.trim()?.replace(" ", "")?.uppercase()?.ifEmpty { null }
        if (gstin != null && !gstin.matches(Regex("^[0-9A-Z]{15}$"))) return null
        val email = blank(details.email)
        if (email != null && !email.contains('@')) return null
        return PartyRecord(
            id = "",
            factoryId = "",
            kind = "",
            name = "",
            phone = blank(details.phone),
            address = blank(details.address),
            city = blank(details.city),
            region = blank(details.region),
            postalCode = blank(details.postalCode),
            gstin = gstin,
            contactName = blank(details.contactName),
            email = email,
            status = "",
        )
    }

    private fun detailsError(details: PartyDetails): String {
        val gstin = details.gstin?.trim()?.replace(" ", "")?.uppercase()?.ifEmpty { null }
        if (gstin != null && !gstin.matches(Regex("^[0-9A-Z]{15}$"))) return FloorMessages.GST_INVALID
        return FloorMessages.EMAIL_INVALID
    }

    private fun checkedContacts(contacts: List<Pair<String, String>>): List<Pair<String, String>>? {
        val kept = contacts.map { it.first.trim() to it.second.trim() }.filter { it.first.isNotEmpty() || it.second.isNotEmpty() }
        if (kept.any { it.second.isEmpty() }) return null
        return kept
    }

    private fun deactivate(
        actor: Actor,
        partyId: String,
        kind: String,
        allowed: (Actor) -> Boolean,
        refused: String,
    ): Outcome<PartyRecord> {
        if (!allowed(actor)) return Outcome.Refused(refused)
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        val party = store.findParty(partyId)
            ?: return Outcome.Refused(if (kind == "WORKER") FloorMessages.WORKER_UNASSIGNABLE else FloorMessages.PARTY_UNUSABLE)
        if (party.factoryId != actor.factoryId || party.kind != kind) {
            return Outcome.Refused(if (kind == "WORKER") FloorMessages.WORKER_UNASSIGNABLE else FloorMessages.PARTY_UNUSABLE)
        }
        store.updatePartyStatus(party.id, "INACTIVE")
        val saved = party.copy(status = "INACTIVE")
        store.audit(newId(), kind, "DEACTIVATE", party.status, "INACTIVE", actor.userId, clock())
        return Outcome.Saved(saved)
    }

    private fun canRegisterParty(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "FACTORY_ADMIN" }

    private fun canRegisterFloor(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "FACTORY_ADMIN" }

    private fun blank(value: String?): String? = value?.trim()?.ifEmpty { null }
}

@OptIn(ExperimentalUuidApi::class)
internal fun newId(): String = Uuid.random().toString()

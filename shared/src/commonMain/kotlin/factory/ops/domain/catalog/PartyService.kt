package factory.ops.domain.catalog

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class PartyService(
    private val store: FloorStore,
    private val clock: () -> String = { "2026-12-03T00:00:00Z" },
) {
    fun registerRequestingParty(actor: Actor, name: String, details: PartyDetails = PartyDetails()): Outcome<PartyRecord> =
        register(actor, kind = "CUSTOMER", name = name, details = details, allowed = ::canRegisterParty, refused = FloorMessages.CANNOT_ADD_PARTY)

    fun deactivateRequestingParty(actor: Actor, partyId: String): Outcome<PartyRecord> =
        deactivate(actor, partyId, kind = "CUSTOMER", allowed = ::canRegisterParty, refused = FloorMessages.CANNOT_ADD_PARTY)

    fun registerWorker(actor: Actor, name: String, details: PartyDetails = PartyDetails()): Outcome<PartyRecord> =
        register(actor, kind = "WORKER", name = name, details = details, allowed = ::canRegisterFloor, refused = FloorMessages.CANNOT_ADD_WORKER)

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

    fun paymentsForWorker(actor: Actor, workerId: String): List<WorkerPayment> {
        if (!store.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        return store.listWorkerPayments(actor.factoryId).filter { it.workerId == workerId }
    }

    private fun register(
        actor: Actor,
        kind: String,
        name: String,
        details: PartyDetails,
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
        val gstin = details.gstin?.trim()?.replace(" ", "")?.uppercase()?.ifEmpty { null }
        if (gstin != null && !gstin.matches(Regex("^[0-9A-Z]{15}$"))) {
            return Outcome.Refused(FloorMessages.GST_INVALID)
        }
        val email = blank(details.email)
        if (email != null && !email.contains('@')) return Outcome.Refused(FloorMessages.EMAIL_INVALID)
        val now = clock()
        val party = PartyRecord(
            id = newId(),
            factoryId = actor.factoryId,
            kind = kind,
            name = trimmed,
            phone = blank(details.phone),
            address = blank(details.address),
            city = blank(details.city),
            region = blank(details.region),
            postalCode = blank(details.postalCode),
            gstin = gstin,
            contactName = blank(details.contactName),
            email = email,
            status = "ACTIVE",
        )
        store.insertParty(party, now, actor.userId)
        store.audit(newId(), kind, "REGISTER", null, "ACTIVE ${party.name}", actor.userId, now)
        return Outcome.Saved(party)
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

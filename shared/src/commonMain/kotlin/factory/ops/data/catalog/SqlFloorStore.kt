package factory.ops.data.catalog

import factory.ops.db.FactoryDatabase
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.PartyContact
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.catalog.WorkerLoomAssignment
import factory.ops.domain.catalog.WorkerPayment

class SqlFloorStore(private val database: FactoryDatabase) : FloorStore {
    override fun hasFactoryAccess(userId: String, factoryId: String): Boolean =
        database.identityQueries.countFactoryAccess(userId, factoryId).executeAsOne() > 0

    override fun userCount(): Long = database.identityQueries.countUsers().executeAsOne()

    override fun findPartyByName(factoryId: String, kind: String, name: String): PartyRecord? =
        database.catalogQueries.findPartyByName(factoryId, kind, name).executeAsOneOrNull()?.toParty()

    override fun findParty(id: String): PartyRecord? =
        database.catalogQueries.findParty(id).executeAsOneOrNull()?.toParty()

    override fun listParties(factoryId: String, kind: String): List<PartyRecord> =
        database.catalogQueries.listPartiesByKind(factoryId, kind).executeAsList().map { it.toParty() }

    override fun insertParty(party: PartyRecord, createdAt: String, createdBy: String) {
        database.catalogQueries.insertParty(
            id = party.id,
            factory_id = party.factoryId,
            kind = party.kind,
            name = party.name,
            phone = party.phone,
            address = party.address,
            city = party.city,
            region = party.region,
            postal_code = party.postalCode,
            gstin = party.gstin,
            contact_name = party.contactName,
            email = party.email,
            status = party.status,
            created_at = createdAt,
            created_by = createdBy,
        )
    }

    override fun updatePartyStatus(id: String, status: String) {
        database.catalogQueries.updatePartyStatus(status, id)
    }

    override fun updateParty(party: PartyRecord) {
        database.catalogQueries.updateParty(
            party.name, party.phone, party.address, party.city, party.region, party.postalCode,
            party.gstin, party.contactName, party.email, party.id,
        )
    }

    override fun listContacts(partyId: String): List<PartyContact> =
        database.catalogQueries.listContacts(partyId).executeAsList().map {
            PartyContact(it.id, it.party_id, it.name, it.phone)
        }

    override fun replaceContacts(partyId: String, contacts: List<PartyContact>) {
        database.catalogQueries.deleteContacts(partyId)
        contacts.forEach { contact ->
            database.catalogQueries.insertContact(contact.id, partyId, contact.name, contact.phone)
        }
    }

    override fun findLoomByCode(factoryId: String, code: String): LoomRecord? =
        database.productionQueries.findLoomByCode(factoryId, code).executeAsOneOrNull()?.toLoom()

    override fun findLoom(id: String): LoomRecord? =
        database.productionQueries.findLoom(id).executeAsOneOrNull()?.toLoom()

    override fun listLooms(factoryId: String): List<LoomRecord> =
        database.productionQueries.listLooms(factoryId).executeAsList().map { it.toLoom() }

    override fun insertLoom(loom: LoomRecord, createdAt: String, createdBy: String) {
        database.productionQueries.insertLoom(
            id = loom.id,
            factory_id = loom.factoryId,
            code = loom.code,
            loom_type = loom.loomType,
            status = loom.status,
            created_at = createdAt,
            created_by = createdBy,
        )
    }

    override fun updateLoomStatus(id: String, status: String) {
        database.productionQueries.updateLoomStatus(status, id)
    }

    override fun insertAllocation(id: String, loomId: String, endsAt: String?) {
        database.productionQueries.insertAllocation(id, loomId, endsAt)
    }

    override fun hasOpenAllocation(loomId: String, now: String): Boolean {
        val day = now.take(10)
        return database.productionQueries.countOpenAllocations(loomId, now).executeAsOne() > 0 ||
            database.productionQueries.countOpenWorkerLooms(loomId, day).executeAsOne() > 0
    }

    override fun insertWorkerLoom(assignment: WorkerLoomAssignment) {
        database.productionQueries.insertWorkerLoom(
            id = assignment.id,
            factory_id = assignment.factoryId,
            worker_id = assignment.workerId,
            loom_id = assignment.loomId,
            starts_on = assignment.startsOn,
            ends_on = assignment.endsOn,
        )
    }

    override fun updateWorkerLoomEnd(id: String, endsOn: String, reason: String) {
        database.productionQueries.endWorkerLoom(endsOn, reason, id)
    }

    override fun listWorkerLooms(factoryId: String): List<WorkerLoomAssignment> =
        database.productionQueries.listWorkerLooms(factoryId).executeAsList().map {
            WorkerLoomAssignment(it.id, it.factory_id, it.worker_id, it.loom_id, it.starts_on, it.ends_on, it.end_reason)
        }

    override fun countLoomOverlap(loomId: String, startsOn: String, endsOn: String): Long =
        database.productionQueries.countLoomOverlap(loomId, endsOn, startsOn).executeAsOne()

    override fun listWorkerPayments(factoryId: String): List<WorkerPayment> =
        database.productionQueries.listWorkerPayments(factoryId).executeAsList().map {
            WorkerPayment(it.id, it.factory_id, it.worker_id, it.paid_on, it.reference, it.amount, it.currency, it.idempotency_key)
        }

    override fun findWorkerPayment(factoryId: String, key: String): WorkerPayment? =
        database.productionQueries.findWorkerPayment(factoryId, key).executeAsOneOrNull()?.let {
            WorkerPayment(it.id, it.factory_id, it.worker_id, it.paid_on, it.reference, it.amount, it.currency, it.idempotency_key)
        }

    override fun insertWorkerPayment(payment: WorkerPayment) {
        database.productionQueries.insertWorkerPayment(
            payment.id, payment.factoryId, payment.workerId, payment.paidOn, payment.reference,
            payment.amount, payment.currency, payment.idempotencyKey,
        )
    }

    override fun audit(id: String, entity: String, action: String, before: String?, after: String?, actorId: String, at: String) {
        database.auditQueries.insertAudit(id, entity, action, before, after, null, actorId, at)
    }

    override fun auditCount(): Long = database.auditQueries.countAudit().executeAsOne()
}

private fun factory.ops.db.FindParty.toParty() = partyRecord(
    id, factory_id, kind, name, phone, address, city, region, postal_code, gstin, contact_name, email, status,
)

private fun factory.ops.db.FindPartyByName.toParty() = partyRecord(
    id, factory_id, kind, name, phone, address, city, region, postal_code, gstin, contact_name, email, status,
)

private fun factory.ops.db.ListPartiesByKind.toParty() = partyRecord(
    id, factory_id, kind, name, phone, address, city, region, postal_code, gstin, contact_name, email, status,
)

private fun partyRecord(
    id: String,
    factoryId: String,
    kind: String,
    name: String,
    phone: String?,
    address: String?,
    city: String?,
    region: String?,
    postalCode: String?,
    gstin: String?,
    contactName: String?,
    email: String?,
    status: String,
) = PartyRecord(id, factoryId, kind, name, phone, address, city, region, postalCode, gstin, contactName, email, status)

private fun factory.ops.db.FindLoom.toLoom() = LoomRecord(id, factory_id, code, loom_type, status)

private fun factory.ops.db.FindLoomByCode.toLoom() = LoomRecord(id, factory_id, code, loom_type, status)

private fun factory.ops.db.ListLooms.toLoom() = LoomRecord(id, factory_id, code, loom_type, status)

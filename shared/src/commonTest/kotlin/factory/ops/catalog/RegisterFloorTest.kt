package factory.ops.catalog

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyContact
import factory.ops.domain.catalog.PartyDetails
import factory.ops.domain.catalog.WorkerLoomAssignment
import factory.ops.domain.catalog.WorkerPayment
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.production.LoomService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RegisterFloorTest {
    private val store = MemoryFloor()
    private val parties = PartyService(store)
    private val looms = LoomService(store)
    private val coordinator = Actor("user-coordinator", "factory-pilot", setOf("ORDER_COORDINATOR"))
    private val admin = Actor("user-admin", "factory-pilot", setOf("FACTORY_ADMIN"))
    private val owner = Actor("user-owner", "factory-pilot", setOf("OWNER"))
    private val master = Actor("user-master", "factory-pilot", setOf("WEAVING_MASTER"))
    private val worker = Actor("user-worker", "factory-pilot", setOf("WORKER"))

    @Test
    fun duplicatePartyNameIsRefused() {
        assertIs<Outcome.Saved<PartyRecord>>(parties.registerRequestingParty(admin, "Sharma"))
        val second = parties.registerRequestingParty(owner, "  Sharma  ", PartyDetails(phone = "999"))
        assertEquals(FloorMessages.PARTY_EXISTS, (second as Outcome.Refused).reason)
    }

    @Test
    fun ownerEditsAPartyAndAddsAContact() {
        val saved = parties.registerRequestingParty(owner, "Sharma", PartyDetails(phone = "111")) as Outcome.Saved
        val updated = parties.updateRequestingParty(
            owner,
            saved.value.id,
            "Sharma Textiles",
            PartyDetails(phone = "222", email = "a@b.com"),
            listOf("" to "  ", "Mehta" to "333"),
        ) as Outcome.Saved
        assertEquals("Sharma Textiles", updated.value.name)
        assertEquals("222", updated.value.phone)
        assertEquals(listOf("Mehta" to "333"), parties.contacts(owner, saved.value.id).map { it.name to it.phone })
        assertEquals(FloorMessages.CANNOT_ADD_PARTY, (parties.updateRequestingParty(worker, saved.value.id, "Nope") as Outcome.Refused).reason)
        assertEquals(
            FloorMessages.PHONE_REQUIRED,
            (parties.updateRequestingParty(admin, saved.value.id, "Sharma Textiles", contacts = listOf("Desk" to " ")) as Outcome.Refused).reason,
        )
        val other = parties.registerRequestingParty(admin, "Other") as Outcome.Saved
        assertEquals(FloorMessages.PARTY_EXISTS, (parties.updateRequestingParty(admin, other.value.id, "Sharma Textiles") as Outcome.Refused).reason)
        assertEquals(FloorMessages.GST_INVALID, (parties.updateRequestingParty(owner, saved.value.id, "Sharma Textiles", PartyDetails(gstin = "123")) as Outcome.Refused).reason)
    }

    @Test
    fun ownerEditsAWorker() {
        val saved = parties.registerWorker(admin, "Raju", PartyDetails(phone = "444")) as Outcome.Saved
        val updated = parties.updateWorker(owner, saved.value.id, "Raju Desai", PartyDetails(city = "Surat"), listOf("Home" to "555")) as Outcome.Saved
        assertEquals("Raju Desai", updated.value.name)
        assertEquals("Surat", updated.value.city)
        assertEquals(listOf("Home" to "555"), parties.contacts(admin, saved.value.id).map { it.name to it.phone })
        assertEquals(FloorMessages.CANNOT_ADD_WORKER, (parties.updateWorker(master, saved.value.id, "X") as Outcome.Refused).reason)
    }

    @Test
    fun inactivePartyCannotStartAnOrder() {
        val saved = parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved
        parties.deactivateRequestingParty(admin, saved.value.id)
        val refused = parties.requireActiveCustomer(coordinator, saved.value.id)
        assertEquals(FloorMessages.PARTY_UNUSABLE, (refused as Outcome.Refused).reason)
    }

    @Test
    fun duplicateLoomNumberIsRefused() {
        looms.registerLoom(admin, "1", "Rapier")
        val second = looms.registerLoom(owner, "1", "Airjet")
        assertEquals(FloorMessages.LOOM_EXISTS, (second as Outcome.Refused).reason)
    }

    @Test
    fun retireIsRefusedWhileAnAllocationIsOpen() {
        val saved = looms.registerLoom(admin, "1", "Rapier") as Outcome.Saved
        store.insertAllocation("alloc-1", saved.value.id, null)
        val refused = looms.setLoomStatus(admin, saved.value.id, "RETIRED")
        assertEquals(FloorMessages.LOOM_OPEN, (refused as Outcome.Refused).reason)
        assertEquals("AVAILABLE", store.findLoom(saved.value.id)?.status)
    }

    @Test
    fun endingAnAssignmentStopsItOnToday() {
        val loom = (looms.registerLoom(admin, "3", "Rapier") as Outcome.Saved).value
        val person = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val assigned = looms.assignWorker(master, person.id, loom.id, "2026-12-01", "2026-12-20") as Outcome.Saved
        assertEquals(FloorMessages.CANNOT_ASSIGN, (looms.endAssignment(worker, assigned.value.id, "Worker moved") as Outcome.Refused).reason)
        assertEquals(FloorMessages.REASON_REQUIRED, (looms.endAssignment(master, assigned.value.id, "  ") as Outcome.Refused).reason)
        val ended = looms.endAssignment(master, assigned.value.id, "Worker moved") as Outcome.Saved
        assertEquals("2026-12-03", ended.value.endsOn)
        assertEquals("Worker moved", ended.value.endReason)
        val later = looms.assignWorker(owner, person.id, loom.id, "2026-12-04", "2026-12-20")
        assertIs<Outcome.Saved<WorkerLoomAssignment>>(later)
    }

    @Test
    fun downOrRetiredLoomCannotBeAssigned() {
        val saved = looms.registerLoom(admin, "2", "Rapier") as Outcome.Saved
        looms.setLoomStatus(admin, saved.value.id, "DOWN")
        assertEquals(FloorMessages.LOOM_UNASSIGNABLE, (looms.requireAssignable(master, saved.value.id) as Outcome.Refused).reason)
        looms.setLoomStatus(admin, saved.value.id, "RETIRED")
        assertEquals(FloorMessages.LOOM_UNASSIGNABLE, (looms.requireAssignable(master, saved.value.id) as Outcome.Refused).reason)
    }

    @Test
    fun inactiveWorkerCannotBeAssignedAndHasNoLoginOrRate() {
        val before = store.userCount()
        val saved = parties.registerWorker(admin, "Raju", PartyDetails(phone = "900", address = "Lane 2", city = "Surat")) as Outcome.Saved
        assertEquals("900", saved.value.phone)
        assertEquals("Lane 2", saved.value.address)
        assertEquals("Surat", saved.value.city)
        assertEquals(before, store.userCount())
        parties.deactivateWorker(admin, saved.value.id)
        assertEquals(FloorMessages.WORKER_UNASSIGNABLE, (parties.requireActiveWorker(master, saved.value.id) as Outcome.Refused).reason)
    }

    @Test
    fun coordinatorCannotRegisterFloorRecords() {
        assertIs<Outcome.Saved<PartyRecord>>(parties.registerRequestingParty(admin, "Patel"))
        assertEquals(FloorMessages.CANNOT_ADD_PARTY, (parties.registerRequestingParty(coordinator, "Other") as Outcome.Refused).reason)
        assertEquals(FloorMessages.CANNOT_ADD_LOOM, (looms.registerLoom(coordinator, "3", "Rapier") as Outcome.Refused).reason)
        assertEquals(FloorMessages.CANNOT_ADD_WORKER, (parties.registerWorker(coordinator, "Asha") as Outcome.Refused).reason)
        assertEquals(FloorMessages.CANNOT_ADD_LOOM, (looms.registerLoom(master, "4", "Rapier") as Outcome.Refused).reason)
        assertEquals(FloorMessages.CANNOT_ADD_WORKER, (parties.registerWorker(worker, "Self") as Outcome.Refused).reason)
    }

    @Test
    fun partyStoresContactDetailsAndRefusesABadGstNumber() {
        val bad = parties.registerRequestingParty(admin, "Shah", PartyDetails(gstin = "123", email = "mill"))
        assertEquals(FloorMessages.GST_INVALID, (bad as Outcome.Refused).reason)
        val saved = parties.registerRequestingParty(
            admin,
            "Shah",
            PartyDetails(
                phone = "98111",
                address = "Mill Road",
                city = "Surat",
                region = "Gujarat",
                postalCode = "395003",
                gstin = "24abcde1234f1z5",
                contactName = "Asha",
                email = "a@mill.test",
            ),
        ) as Outcome.Saved
        assertEquals("24ABCDE1234F1Z5", saved.value.gstin)
        assertEquals("Mill Road", saved.value.address)
        assertEquals("Asha", saved.value.contactName)
        assertEquals("a@mill.test", saved.value.email)
    }

    @Test
    fun oneWorkerCanHoldTwoLoomsAndTheSameLoomCannotOverlap() {
        val raju = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val asha = (parties.registerWorker(admin, "Asha") as Outcome.Saved).value
        val first = (looms.registerLoom(admin, "1", "Rapier") as Outcome.Saved).value
        val second = (looms.registerLoom(admin, "2", "Airjet") as Outcome.Saved).value
        assertIs<Outcome.Saved<WorkerLoomAssignment>>(looms.assignWorker(master, raju.id, first.id, "2026-12-01", "2026-12-31"))
        assertEquals(setOf(first.id), looms.assignedLoomIds(master))
        assertIs<Outcome.Saved<WorkerLoomAssignment>>(looms.assignWorker(master, raju.id, second.id, "2026-12-01", "2026-12-31"))
        assertEquals(2, looms.assignmentsForWorker(master, raju.id).size)
        assertEquals(emptyList<WorkerPayment>(), parties.paymentsForWorker(owner, raju.id))
        val later = (looms.registerLoom(admin, "3", "Rapier") as Outcome.Saved).value
        assertIs<Outcome.Saved<WorkerLoomAssignment>>(looms.assignWorker(master, raju.id, later.id, "2027-02-01", "2027-02-28"))
        assertEquals(setOf(first.id, second.id), looms.assignedLoomIds(admin))
        assertEquals(FloorMessages.LOOM_DATE_OVERLAP, (looms.assignWorker(owner, asha.id, first.id, "2026-12-15", "2027-01-15") as Outcome.Refused).reason)
        assertIs<Outcome.Saved<WorkerLoomAssignment>>(looms.assignWorker(owner, asha.id, first.id, "2027-01-01", "2027-01-31"))
        assertEquals(FloorMessages.DATE_ORDER, (looms.assignWorker(master, raju.id, second.id, "2027-02-10", "2027-02-01") as Outcome.Refused).reason)
        assertEquals(FloorMessages.DATE_INVALID, (looms.assignWorker(master, raju.id, second.id, "03-12-2026", "2026-12-31") as Outcome.Refused).reason)
        parties.deactivateWorker(admin, raju.id)
        assertEquals(FloorMessages.WORKER_UNASSIGNABLE, (looms.assignWorker(master, raju.id, second.id, "2027-03-01", "2027-03-31") as Outcome.Refused).reason)
        assertEquals(FloorMessages.CANNOT_ASSIGN, (looms.assignWorker(coordinator, asha.id, second.id, "2027-04-01", "2027-04-30") as Outcome.Refused).reason)
        assertEquals(FloorMessages.LOOM_OPEN, (looms.setLoomStatus(admin, second.id, "RETIRED") as Outcome.Refused).reason)
    }

    @Test
    fun loomCountIgnoresRetiredMachines() {
        val first = looms.registerLoom(admin, "1", "Rapier") as Outcome.Saved
        looms.registerLoom(admin, "2", "Rapier")
        looms.setLoomStatus(admin, first.value.id, "RETIRED")
        assertEquals(1, looms.loomCount(admin))
    }
}

private class MemoryFloor : FloorStore {
    private val access = setOf(
        "user-coordinator" to "factory-pilot",
        "user-admin" to "factory-pilot",
        "user-owner" to "factory-pilot",
        "user-master" to "factory-pilot",
        "user-worker" to "factory-pilot",
    )
    private val parties = mutableListOf<PartyRecord>()
    private val contacts = mutableListOf<PartyContact>()
    private val looms = mutableListOf<LoomRecord>()
    private val allocations = mutableListOf<Triple<String, String, String?>>()
    private val workerLooms = mutableListOf<WorkerLoomAssignment>()
    private var audits = 0
    private var users = 5L

    override fun hasFactoryAccess(userId: String, factoryId: String) = (userId to factoryId) in access
    override fun userCount(): Long = users
    override fun findPartyByName(factoryId: String, kind: String, name: String) =
        parties.firstOrNull { it.factoryId == factoryId && it.kind == kind && it.name == name }
    override fun findParty(id: String) = parties.firstOrNull { it.id == id }
    override fun listParties(factoryId: String, kind: String) =
        parties.filter { it.factoryId == factoryId && it.kind == kind }
    override fun insertParty(party: PartyRecord, createdAt: String, createdBy: String) {
        parties += party
    }
    override fun updatePartyStatus(id: String, status: String) {
        val index = parties.indexOfFirst { it.id == id }
        parties[index] = parties[index].copy(status = status)
    }
    override fun updateParty(party: PartyRecord) {
        val index = parties.indexOfFirst { it.id == party.id }
        parties[index] = party
    }
    override fun listContacts(partyId: String) = contacts.filter { it.partyId == partyId }
    override fun replaceContacts(partyId: String, contacts: List<PartyContact>) {
        this.contacts.removeAll { it.partyId == partyId }
        this.contacts += contacts
    }
    override fun findLoomByCode(factoryId: String, code: String) =
        looms.firstOrNull { it.factoryId == factoryId && it.code == code }
    override fun findLoom(id: String) = looms.firstOrNull { it.id == id }
    override fun listLooms(factoryId: String) = looms.filter { it.factoryId == factoryId }
    override fun insertLoom(loom: LoomRecord, createdAt: String, createdBy: String) {
        looms += loom
    }
    override fun updateLoomStatus(id: String, status: String) {
        val index = looms.indexOfFirst { it.id == id }
        looms[index] = looms[index].copy(status = status)
    }
    override fun insertAllocation(id: String, loomId: String, endsAt: String?) {
        allocations += Triple(id, loomId, endsAt)
    }
    override fun hasOpenAllocation(loomId: String, now: String): Boolean {
        val day = now.take(10)
        return allocations.any { it.second == loomId && (it.third == null || it.third!! > now) } ||
            workerLooms.any { it.loomId == loomId && it.endsOn >= day }
    }
    override fun insertWorkerLoom(assignment: WorkerLoomAssignment) {
        workerLooms += assignment
    }
    override fun updateWorkerLoomEnd(id: String, endsOn: String, reason: String) {
        val index = workerLooms.indexOfFirst { it.id == id }
        workerLooms[index] = workerLooms[index].copy(endsOn = endsOn, endReason = reason)
    }
    override fun listWorkerLooms(factoryId: String) = workerLooms.filter { it.factoryId == factoryId }
    override fun listWorkerPayments(factoryId: String): List<WorkerPayment> = emptyList()
    override fun findWorkerPayment(factoryId: String, key: String): WorkerPayment? = null
    override fun insertWorkerPayment(payment: WorkerPayment) = Unit
    override fun countLoomOverlap(loomId: String, startsOn: String, endsOn: String) =
        workerLooms.count { it.loomId == loomId && it.startsOn <= endsOn && it.endsOn >= startsOn }.toLong()
    override fun audit(id: String, entity: String, action: String, before: String?, after: String?, actorId: String, at: String) {
        audits += 1
    }
    override fun auditCount(): Long = audits.toLong()
}

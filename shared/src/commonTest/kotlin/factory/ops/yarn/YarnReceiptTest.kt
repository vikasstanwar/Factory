package factory.ops.yarn

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.catalog.WorkerLoomAssignment
import factory.ops.domain.catalog.WorkerPayment
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.OrderKind
import factory.ops.domain.yarn.PARTY_YARN
import factory.ops.domain.yarn.YarnMessages
import factory.ops.domain.yarn.YarnReceipt
import factory.ops.domain.yarn.YarnService
import factory.ops.domain.yarn.YarnStore
import kotlin.test.Test
import kotlin.test.assertEquals

class YarnReceiptTest {
    private val floor = YarnFloor()
    private val parties = PartyService(floor)
    private var known: CustomerOrder? = null
    private val yarn = YarnService(MemoryYarn(), floor, findOrder = { id -> known?.takeIf { it.id == id } })
    private val master = Actor("user-master", "factory-pilot", setOf("WEAVING_MASTER"))
    private val owner = Actor("user-owner", "factory-pilot", setOf("OWNER"))
    private val store = Actor("user-store", "factory-pilot", setOf("STOREKEEPER"))
    private val coordinator = Actor("user-coordinator", "factory-pilot", setOf("ORDER_COORDINATOR"))

    @Test
    fun weavingMasterReceivesYarnFromThePartyOnce() {
        val mehta = (parties.registerRequestingParty(owner, "Mehta Textiles") as Outcome.Saved).value
        known = CustomerOrder("order-1", "factory-pilot", mehta.id, "PO-10", "2026-12-03", "2026-12-20", "IN_PRODUCTION")
        assertEquals(YarnMessages.CANNOT_RECEIVE, (yarn.receive(coordinator, mehta.id, known!!.id, "LOT-1", "40", "key-1") as Outcome.Refused).reason)
        assertEquals(YarnMessages.ORDER_REQUIRED, (yarn.receive(master, mehta.id, "", "LOT-1", "40", "key-1") as Outcome.Refused).reason)
        assertEquals(YarnMessages.ORDER_REQUIRED, (yarn.receive(master, mehta.id, "missing", "LOT-1", "40", "key-1") as Outcome.Refused).reason)
        known = known!!.copy(partyId = "other-party")
        assertEquals(YarnMessages.ORDER_REQUIRED, (yarn.receive(master, mehta.id, known!!.id, "LOT-1", "40", "key-1") as Outcome.Refused).reason)
        known = known!!.copy(partyId = mehta.id)
        assertEquals(YarnMessages.LOT_REQUIRED, (yarn.receive(master, mehta.id, known!!.id, " ", "40", "key-1") as Outcome.Refused).reason)
        assertEquals(YarnMessages.QUANTITY_REQUIRED, (yarn.receive(master, mehta.id, known!!.id, "LOT-1", "0", "key-1") as Outcome.Refused).reason)
        val received = yarn.receive(master, mehta.id, known!!.id, "LOT-1", "40", "key-1", price = "10") as Outcome.Saved
        assertEquals(PARTY_YARN, received.value.ownership)
        assertEquals("kg", received.value.unit)
        assertEquals("40", received.value.quantity)
        assertEquals(mehta.id, received.value.partyId)
        assertEquals(known!!.id, received.value.orderId)
        assertEquals(null, received.value.yarnType)
        assertEquals(null, received.value.image)
        val detailed = yarn.receive(
            master, mehta.id, known!!.id, "LOT-4", "5", "key-4",
            yarnType = "Cotton", quality = "Combed", color = "Blue", count = "40s", form = "Cone",
            image = byteArrayOf(1, 2), vehicleNumber = "GJ05AB1234", driverName = "Imran", driverPhone = "9811100099",
            price = "8",
        ) as Outcome.Saved
        assertEquals("Cotton", detailed.value.yarnType)
        assertEquals("Combed", detailed.value.quality)
        assertEquals("Blue", detailed.value.color)
        assertEquals("40s", detailed.value.count)
        assertEquals("Cone", detailed.value.form)
        assertEquals(2, detailed.value.image?.size)
        assertEquals("GJ05AB1234", detailed.value.vehicleNumber)
        assertEquals("Imran", detailed.value.driverName)
        assertEquals("9811100099", detailed.value.driverPhone)
        assertEquals("10", received.value.priceAmount)
        assertEquals(null, received.value.vehicleNumber)
        val again = yarn.receive(master, mehta.id, known!!.id, "LOT-1", "40", "key-1") as Outcome.Saved
        assertEquals(received.value.id, again.value.id)
        assertEquals(2, yarn.receipts(master).size)
        val second = yarn.receive(store, mehta.id, known!!.id, "LOT-2", "10", "key-2", price = "4") as Outcome.Saved
        assertEquals(setOf(received.value.id, detailed.value.id, second.value.id), yarn.receipts(owner).map { it.id }.toSet())
        parties.deactivateRequestingParty(owner, mehta.id)
        assertEquals(FloorMessages.PARTY_UNUSABLE, (yarn.receive(master, mehta.id, known!!.id, "LOT-3", "1", "key-3") as Outcome.Refused).reason)
    }

    @Test
    fun purchaseOrderRequiresAYarnPriceAndJobWorkDropsIt() {
        val mehta = (parties.registerRequestingParty(owner, "Shah") as Outcome.Saved).value
        known = CustomerOrder("order-2", "factory-pilot", mehta.id, "JOB-1", "2026-12-03", "2026-12-20", "OPEN", OrderKind.JOB_WORK)
        val rated = yarn.receive(master, mehta.id, known!!.id, "LOT-5", "2", "key-5", price = "12") as Outcome.Saved
        assertEquals("12", rated.value.priceAmount)
        known = known!!.copy(id = "order-3", reference = "BUY-1", kind = OrderKind.PURCHASE)
        assertEquals(YarnMessages.PRICE_REQUIRED, (yarn.receive(master, mehta.id, known!!.id, "LOT-6", "2", "key-6") as Outcome.Refused).reason)
        assertEquals(YarnMessages.PRICE_INVALID, (yarn.receive(master, mehta.id, known!!.id, "LOT-6", "2", "key-6", price = "abc") as Outcome.Refused).reason)
        val priced = yarn.receive(master, mehta.id, known!!.id, "LOT-6", "2", "key-6", price = "15") as Outcome.Saved
        assertEquals("15", priced.value.priceAmount)
    }
}

private class MemoryYarn : YarnStore {
    private val rows = mutableListOf<YarnReceipt>()
    override fun findByKey(factoryId: String, key: String) = rows.firstOrNull { it.factoryId == factoryId && it.idempotencyKey == key }
    override fun insert(receipt: YarnReceipt, movementId: String) { rows += receipt }
    override fun list(factoryId: String) = rows.filter { it.factoryId == factoryId }.sortedByDescending { it.receivedOn }
}

private class YarnFloor : FloorStore {
    private val parties = mutableListOf<PartyRecord>()
    private val access = setOf("user-owner", "user-master", "user-store", "user-coordinator").map { it to "factory-pilot" }.toSet()
    override fun hasFactoryAccess(userId: String, factoryId: String) = (userId to factoryId) in access
    override fun userCount(): Long = 1
    override fun findPartyByName(factoryId: String, kind: String, name: String) =
        parties.firstOrNull { it.factoryId == factoryId && it.kind == kind && it.name == name }
    override fun findParty(id: String) = parties.firstOrNull { it.id == id }
    override fun listParties(factoryId: String, kind: String) = parties.filter { it.factoryId == factoryId && it.kind == kind }
    override fun insertParty(party: PartyRecord, createdAt: String, createdBy: String) { parties += party }
    override fun updatePartyStatus(id: String, status: String) {
        val index = parties.indexOfFirst { it.id == id }
        parties[index] = parties[index].copy(status = status)
    }
    override fun updateParty(party: PartyRecord) = Unit
    override fun listContacts(partyId: String) = emptyList<factory.ops.domain.catalog.PartyContact>()
    override fun replaceContacts(partyId: String, contacts: List<factory.ops.domain.catalog.PartyContact>) = Unit
    override fun findLoomByCode(factoryId: String, code: String): LoomRecord? = null
    override fun findLoom(id: String): LoomRecord? = null
    override fun listLooms(factoryId: String): List<LoomRecord> = emptyList()
    override fun insertLoom(loom: LoomRecord, createdAt: String, createdBy: String) = Unit
    override fun updateLoomStatus(id: String, status: String) = Unit
    override fun insertAllocation(id: String, loomId: String, endsAt: String?) = Unit
    override fun hasOpenAllocation(loomId: String, now: String) = false
    override fun insertWorkerLoom(assignment: WorkerLoomAssignment) = Unit
    override fun updateWorkerLoomEnd(id: String, endsOn: String, reason: String) = Unit
    override fun listWorkerLooms(factoryId: String): List<WorkerLoomAssignment> = emptyList()
    override fun listWorkerPayments(factoryId: String): List<WorkerPayment> = emptyList()
    override fun findWorkerPayment(factoryId: String, key: String): WorkerPayment? = null
    override fun insertWorkerPayment(payment: WorkerPayment) = Unit
    override fun countLoomOverlap(loomId: String, startsOn: String, endsOn: String) = 0L
    override fun audit(id: String, entity: String, action: String, before: String?, after: String?, actorId: String, at: String) = Unit
    override fun auditCount(): Long = 0
}

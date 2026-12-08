package factory.ops.orders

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
import factory.ops.domain.yarn.YarnReceipt
import factory.ops.domain.orders.DailyProduction
import factory.ops.domain.orders.OrderDraft
import factory.ops.domain.orders.OrderKind
import factory.ops.domain.orders.OrderRateBasis
import factory.ops.domain.orders.OrderUnit
import factory.ops.domain.orders.ProductionResult
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.orders.OrderLine
import factory.ops.domain.orders.OrderMessages
import factory.ops.domain.orders.PayMessages
import factory.ops.domain.orders.PayService
import factory.ops.domain.orders.PayWeek
import factory.ops.domain.orders.OrderService
import factory.ops.domain.yarn.YarnService
import factory.ops.domain.yarn.YarnStore
import factory.ops.domain.orders.InspectionEntry
import factory.ops.domain.orders.OrderStep
import factory.ops.domain.orders.OrderStore
import factory.ops.domain.orders.OutputEntry
import factory.ops.domain.orders.SampleRevision
import factory.ops.domain.orders.StaffMember
import factory.ops.domain.orders.WeavingJob
import factory.ops.domain.orders.WorkerRateBasis
import factory.ops.domain.orders.WorkerRateCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OrderFlowTest {
    private val floor = OrderFloor()
    private val parties = PartyService(floor)
    private val store = MemoryOrders()
    private val yarnReceipts = mutableListOf<YarnReceipt>()
    private val orders = OrderService(store, floor, yarnFor = { factory, orderId ->
        yarnReceipts.filter { it.factoryId == factory && it.orderId == orderId }
    })
    private val owner = Actor("user-owner", "factory-pilot", setOf("OWNER"))
    private val coordinator = Actor("user-coordinator", "factory-pilot", setOf("ORDER_COORDINATOR"))
    private val sample = Actor("user-sample", "factory-pilot", setOf("SAMPLE_COORDINATOR"))
    private val master = Actor("user-master", "factory-pilot", setOf("WEAVING_MASTER"))
    private val inspector = Actor("user-inspector", "factory-pilot", setOf("QUALITY_INSPECTOR"))
    private val supervisor = Actor("user-preparation", "factory-pilot", setOf("PRODUCTION_SUPERVISOR"))
    private val admin = Actor("user-admin", "factory-pilot", setOf("FACTORY_ADMIN"))

    @Test
    fun sampleOrderBecomesReadyOnlyAfterEvidenceAndCannotSkipAhead() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val draft = OrderDraft("PO-1", "2026-12-01", "2026-12-20", "Shirting", "120", "m", "per metre", true, "v1", allowedVariance = "8")
        assertEquals(OrderMessages.CANNOT_CREATE, (orders.create(master, mehta.id, draft) as Outcome.Refused).reason)
        val created = orders.create(coordinator, mehta.id, draft) as Outcome.Saved
        assertEquals("SAMPLE_PENDING", created.value.status)
        assertEquals(OrderMessages.SAMPLE_REQUIRED, (orders.startWeaving(master, created.value.id) as Outcome.Refused).reason)
        assertEquals(OrderMessages.SAMPLE_REQUIRED, (orders.assignJob(owner, created.value.id, "loom", "worker", "2026-12-01", "2026-12-20", "12.5", WorkerRateBasis.PER_METER) as Outcome.Refused).reason)
        assertEquals(OrderMessages.CANNOT_CONFIRM, (orders.approveSample(sample, created.value.id, "Customer signed") as Outcome.Refused).reason)
        orders.submitSample(sample, created.value.id)
        assertEquals(OrderMessages.FEEDBACK_REQUIRED, (orders.requestRevision(coordinator, created.value.id, " ") as Outcome.Refused).reason)
        orders.requestRevision(coordinator, created.value.id, "Tighten the selvedge")
        orders.submitSample(sample, created.value.id)
        assertEquals(2, orders.samples(owner, created.value.id).size)
        assertEquals(OrderMessages.EVIDENCE_REQUIRED, (orders.approveSample(owner, created.value.id, "") as Outcome.Refused).reason)
        val ready = orders.approveSample(coordinator, created.value.id, "Customer signed the swatch") as Outcome.Saved
        assertEquals("OPEN", ready.value.status)
        assertEquals(OrderMessages.NOT_READY, (orders.startWeaving(master, created.value.id) as Outcome.Refused).reason)
        assertEquals(OrderMessages.NOT_RELEASED, (orders.ship(owner, created.value.id) as Outcome.Refused).reason)
        assertEquals(OrderMessages.RECONCILIATION, (orders.close(owner, created.value.id) as Outcome.Refused).reason)
        assertEquals(OrderMessages.RATE, (orders.pay(owner, created.value.id) as Outcome.Refused).reason)
    }

    @Test
    fun holdRecordsTheReasonAndStopsTheOrder() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-H", "2026-12-01", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals(OrderMessages.HOLD_REASON_REQUIRED, (orders.hold(owner, created.value.id, " ", "Waiting") as Outcome.Refused).reason)
        assertEquals(OrderMessages.HOLD_COMMENT_REQUIRED, (orders.hold(owner, created.value.id, "Waiting for yarn", " ") as Outcome.Refused).reason)
        assertEquals(OrderMessages.CANNOT_HOLD, (orders.hold(inspector, created.value.id, "Waiting for yarn", "No cones") as Outcome.Refused).reason)
        val held = orders.hold(owner, created.value.id, "Waiting for yarn", "No cones") as Outcome.Saved
        assertEquals("ON_HOLD", held.value.status)
        assertEquals("ON_HOLD", orders.stage(held.value, emptyList()))
        val note = orders.holdFor(owner, created.value.id)
        assertEquals("Waiting for yarn", note?.reason)
        assertEquals("No cones", note?.comment)
        assertEquals("OPEN", note?.previousStatus)
        assertEquals(listOf("Waiting for yarn"), orders.holdReasons(owner))
        assertEquals(OrderMessages.CANNOT_HOLD, (orders.hold(owner, created.value.id, "Yarn problem", "Still waiting") as Outcome.Refused).reason)
        assertEquals(OrderMessages.CANNOT_RESUME, (orders.resume(inspector, created.value.id, "Yarn arrived") as Outcome.Refused).reason)
        assertEquals(OrderMessages.RESUME_NOTE_REQUIRED, (orders.resume(owner, created.value.id, " ") as Outcome.Refused).reason)
        val resumed = orders.resume(owner, created.value.id, "Yarn arrived") as Outcome.Saved
        assertEquals("OPEN", resumed.value.status)
        assertEquals("OPEN", orders.stage(resumed.value, emptyList()))
        val kept = orders.holdFor(owner, created.value.id)
        assertEquals("Waiting for yarn", kept?.reason)
        assertEquals("Yarn arrived", kept?.resumeNote)
        assertEquals(OrderStep.ASSIGN_JOB, orders.nextStep(owner, created.value.id))
        assertEquals(OrderMessages.CANNOT_RESUME, (orders.resume(owner, created.value.id, "Again") as Outcome.Refused).reason)
    }

    @Test
    fun masterRunsTheFloorWithoutARate() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-master", "factory-pilot", "M", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-M", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals(OrderStep.ASSIGN_JOB, orders.nextStep(master, created.value.id))
        val assigned = orders.assignJob(master, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "", "")
        assertIs<Outcome.Saved<WeavingJob>>(assigned)
        assertEquals("", orders.jobs(master, created.value.id).first().rateAmount)
        assertEquals(OrderStep.START_PREPARATION, orders.nextStep(master, created.value.id))
        assertEquals(OrderStep.ASSIGN_JOB, orders.nextStep(owner, created.value.id))
        assertEquals("YARN_PREPARATION", (orders.advance(master, created.value.id) as Outcome.Saved).value.status)
        assertEquals("LOOM_SETUP", (orders.advance(master, created.value.id) as Outcome.Saved).value.status)
        assertEquals("PRODUCTION", (orders.advance(master, created.value.id) as Outcome.Saved).value.status)
        assertEquals(OrderMessages.NOT_READY, (orders.advance(master, created.value.id) as Outcome.Refused).reason)
        val held = orders.hold(master, created.value.id, "Yarn problem", "Breakage on the loom") as Outcome.Saved
        assertEquals("ON_HOLD", held.value.status)
        val resumed = orders.resume(master, created.value.id, "Beam replaced") as Outcome.Saved
        assertEquals("PRODUCTION", resumed.value.status)
        val loom2 = LoomRecord("loom-master-2", "factory-pilot", "M2", "Rapier", "AVAILABLE")
        floor.insertLoom(loom2, "2026-12-03T00:00:00Z", admin.userId)
        val added = orders.assignJob(master, created.value.id, loom2.id, worker.id, "2026-12-04", "2026-12-20", "", "")
        assertIs<Outcome.Saved<WeavingJob>>(added)
        val job = orders.jobs(master, created.value.id).first()
        assertEquals(OrderMessages.REASON_REQUIRED, (orders.endMapping(master, job.id, " ") as Outcome.Refused).reason)
        val ended = orders.endMapping(master, job.id, "Worker moved") as Outcome.Saved
        assertEquals("2026-12-03", ended.value.endsOn)
        assertEquals("Worker moved", ended.value.endReason)
        assertEquals(OrderMessages.NOT_READY, (orders.endMapping(inspector, job.id, "Worker moved") as Outcome.Refused).reason)
        assertIs<Outcome.Saved<DailyProduction>>(
            orders.recordProduction(inspector, job.id, "2026-12-03", "4", ProductionUnit.METERS, ProductionResult.GOOD),
        )
    }

    @Test
    fun supervisorCoversTheMasterAndTheInspector() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-supervisor", "factory-pilot", "S", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-S", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val assigned = orders.assignJob(supervisor, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "", "")
        assertIs<Outcome.Saved<WeavingJob>>(assigned)
        assertEquals("", orders.jobs(supervisor, created.value.id).first().rateAmount)
        assertEquals("YARN_PREPARATION", (orders.advance(supervisor, created.value.id) as Outcome.Saved).value.status)
        assertEquals("LOOM_SETUP", (orders.advance(supervisor, created.value.id) as Outcome.Saved).value.status)
        assertEquals("PRODUCTION", (orders.advance(supervisor, created.value.id) as Outcome.Saved).value.status)
        val job = orders.jobs(supervisor, created.value.id).first()
        assertIs<Outcome.Saved<DailyProduction>>(
            orders.recordProduction(supervisor, job.id, "2026-12-03", "4", ProductionUnit.METERS, ProductionResult.GOOD),
        )
        val held = orders.hold(supervisor, created.value.id, "Yarn problem", "Beam slipped") as Outcome.Saved
        assertEquals("ON_HOLD", held.value.status)
        assertEquals("PRODUCTION", (orders.resume(supervisor, created.value.id, "Reset") as Outcome.Saved).value.status)
    }

    @Test
    fun repeatProductCanBeReadyWithoutASample() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-2", "2026-12-03", "2026-12-18", "Shirting", "40", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals("OPEN", created.value.status)
        assertEquals(1, orders.ready(master).size)
        assertEquals(null, orders.line(owner, created.value.id)?.image)
    }

    @Test
    fun orderKeepsAnOptionalProductImage() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-photo", "2026-12-03", "2026-12-18", "Shirting", "40", "m", "per metre", false, "v1", byteArrayOf(1, 2, 3), allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals(3, orders.line(owner, created.value.id)?.image?.size)
    }

    @Test
    fun readyOrderOffersLoomThenRateThenMasterThenInspector() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-1", "factory-pilot", "1", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-9", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals("OPEN", created.value.status)
        assertEquals(OrderStep.ASSIGN_JOB, orders.nextStep(owner, created.value.id))
        val wrongBasis = orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "12.5", "per area")
        assertEquals(OrderMessages.RATE_BASIS_REQUIRED, (wrongBasis as Outcome.Refused).reason)
        assertEquals(emptyList(), orders.jobs(owner, created.value.id))
        val assigned = orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "12.5", WorkerRateBasis.PER_METER)
        assertIs<Outcome.Saved<WeavingJob>>(assigned)
        val overlap = orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-10", "2026-12-25", "12.5", WorkerRateBasis.PER_METER)
        assertEquals(FloorMessages.LOOM_DATE_OVERLAP, (overlap as Outcome.Refused).reason)
        val loom2 = LoomRecord("loom-2", "factory-pilot", "2", "Rapier", "AVAILABLE")
        floor.insertLoom(loom2, "2026-12-03T00:00:00Z", admin.userId)
        val second = orders.assignJob(owner, created.value.id, loom2.id, worker.id, "2026-12-03", "2026-12-20", "9", WorkerRateBasis.PER_PIECE)
        assertIs<Outcome.Saved<WeavingJob>>(second)
        val assignedJobs = orders.jobs(owner, created.value.id)
        assertEquals(listOf(loom.id, loom2.id), assignedJobs.map { it.loomId })
        assertEquals("12.5", assignedJobs.first().rateAmount)
        assertEquals(WorkerRateBasis.PER_METER, assignedJobs.first().rateBasis)
        assertEquals(WorkerRateBasis.PER_PIECE, assignedJobs.last().rateBasis)
        assertEquals(OrderStep.ASSIGN_MASTER, orders.nextStep(owner, created.value.id))
        assertIs<Outcome.Saved<WeavingJob>>(orders.assignMaster(owner, created.value.id, "user-master"))
        assertEquals(listOf("user-master", "user-master"), orders.jobs(owner, created.value.id).map { it.masterUserId })
        assertEquals("SCHEDULED", orders.list(owner).first { it.id == created.value.id }.status)
        assertEquals(OrderStep.START_PREPARATION, orders.nextStep(owner, created.value.id))
        assertEquals("YARN_PREPARATION", (orders.advance(owner, created.value.id) as Outcome.Saved).value.status)
        assertEquals("LOOM_SETUP", (orders.advance(owner, created.value.id) as Outcome.Saved).value.status)
        assertEquals("PRODUCTION", (orders.advance(owner, created.value.id) as Outcome.Saved).value.status)
        assertEquals(OrderMessages.DELIVERY_REMAINING, (orders.advance(owner, created.value.id) as Outcome.Refused).reason)
        assertEquals("PRODUCTION", orders.list(owner).first { it.id == created.value.id }.status)
        assertIs<Outcome.Saved<String>>(orders.recordDelivery(owner, created.value.id, factory.ops.domain.orders.DeliveryKind.PRODUCT, "4", "1"))
        assertEquals("PRODUCTION", orders.list(owner).first { it.id == created.value.id }.status)
        assertIs<Outcome.Saved<String>>(orders.recordDelivery(owner, created.value.id, factory.ops.domain.orders.DeliveryKind.PRODUCT, "6", "1"))
        assertEquals("COMPLETED", orders.list(owner).first { it.id == created.value.id }.status)
        assertEquals(null, orders.nextStep(owner, created.value.id))
    }

    @Test
    fun completingRequiresARemarkWhenProductionOrDeliveryDiffers() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-complete", "factory-pilot", "4", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-complete", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val job = (orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        orders.assignMaster(owner, created.value.id, "user-master")
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        orders.recordProduction(master, job.id, "2026-12-03", "10.0", ProductionUnit.METERS, ProductionResult.GOOD)
        orders.recordProduction(master, job.id, "2026-12-03", "3", ProductionUnit.METERS, ProductionResult.REJECTED, comment = "Short length")
        store.insertShipment("ship-1", created.value.id, "10.000", "")
        val matched = orders.completion(owner, created.value.id)
        assertEquals(false, matched?.remarkRequired)
        assertEquals("10", matched?.produced)
        assertEquals("10", matched?.delivered)
        assertEquals("COMPLETED", (orders.advance(owner, created.value.id) as Outcome.Saved).value.status)

        val short = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-short", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val shortJob = (orders.assignJob(owner, short.value.id, loom.id, worker.id, "2026-12-21", "2026-12-28", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        orders.assignMaster(owner, short.value.id, "user-master")
        orders.advance(owner, short.value.id)
        orders.advance(owner, short.value.id)
        orders.advance(owner, short.value.id)
        orders.recordProduction(master, shortJob.id, "2026-12-21", "8", ProductionUnit.METERS, ProductionResult.GOOD)
        store.insertShipment("ship-2", short.value.id, "10", "")
        assertEquals(false, orders.completion(owner, short.value.id)?.remarkRequired)
        assertEquals("8", orders.completion(owner, short.value.id)?.produced)
        assertEquals("COMPLETED", (orders.advance(owner, short.value.id) as Outcome.Saved).value.status)

        val undelivered = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-held", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val heldJob = (orders.assignJob(owner, undelivered.value.id, loom.id, worker.id, "2026-12-29", "2027-01-05", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        orders.assignMaster(owner, undelivered.value.id, "user-master")
        orders.advance(owner, undelivered.value.id)
        orders.advance(owner, undelivered.value.id)
        orders.advance(owner, undelivered.value.id)
        orders.recordProduction(master, heldJob.id, "2026-12-29", "10", ProductionUnit.METERS, ProductionResult.GOOD)
        store.insertShipment("ship-3", undelivered.value.id, "6", "")
        assertEquals(true, orders.completion(owner, undelivered.value.id)?.remarkRequired)
        assertEquals(OrderMessages.DELIVERY_REMAINING, (orders.advance(owner, undelivered.value.id, "Four metres stay in the factory.") as Outcome.Refused).reason)
        assertEquals("PRODUCTION", orders.list(owner).first { it.id == undelivered.value.id }.status)
        assertIs<Outcome.Saved<String>>(orders.recordDelivery(owner, undelivered.value.id, factory.ops.domain.orders.DeliveryKind.PRODUCT, "4", "1"))
        assertEquals("COMPLETED", orders.list(owner).first { it.id == undelivered.value.id }.status)
    }

    @Test
    fun orderIsLoggedFromCreateThroughCompletion() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-journey", "factory-pilot", "9", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val yarn = YarnService(MemoryYarn(yarnReceipts), floor, findOrder = { id -> store.findOrder(id) })
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-journey", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        val orderId = created.value.id
        assertEquals("OPEN", created.value.status)
        assertEquals(OrderStep.ASSIGN_JOB, orders.nextStep(owner, orderId))
        val job = (orders.assignJob(owner, orderId, loom.id, worker.id, "2026-12-03", "2026-12-20", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        assertEquals(OrderStep.ASSIGN_MASTER, orders.nextStep(owner, orderId))
        assertIs<Outcome.Saved<WeavingJob>>(orders.assignMaster(owner, orderId, "user-master"))
        assertEquals("SCHEDULED", orders.list(owner).first { it.id == orderId }.status)
        assertEquals(OrderStep.START_PREPARATION, orders.nextStep(owner, orderId))
        assertEquals("YARN_PREPARATION", (orders.advance(owner, orderId) as Outcome.Saved).value.status)
        assertIs<Outcome.Saved<YarnReceipt>>(yarn.receive(owner, mehta.id, orderId, "LOT-J", "20", "journey-yarn", price = "10"))
        assertEquals("20", orders.yarnOnHand(owner, orderId))
        assertEquals(OrderStep.FINISH_PREPARATION, orders.nextStep(owner, orderId))
        assertEquals("LOOM_SETUP", (orders.advance(owner, orderId) as Outcome.Saved).value.status)
        assertEquals(OrderStep.FINISH_SETUP, orders.nextStep(owner, orderId))
        assertEquals("PRODUCTION", (orders.advance(owner, orderId) as Outcome.Saved).value.status)
        val made = orders.recordProduction(master, job.id, "2026-12-03", "10", ProductionUnit.METERS, ProductionResult.GOOD, weight = "8") as Outcome.Saved
        assertEquals("800", made.value.gramsPerUnit)
        assertEquals("12", orders.yarnOnHand(owner, orderId))
        assertEquals("0", orders.completion(owner, orderId)?.delivered)
        assertEquals(OrderMessages.DELIVERY_REMAINING, (orders.advance(owner, orderId) as Outcome.Refused).reason)
        assertIs<Outcome.Saved<String>>(orders.recordDelivery(owner, orderId, factory.ops.domain.orders.DeliveryKind.PRODUCT, "4", "3"))
        assertEquals("PRODUCTION", orders.list(owner).first { it.id == orderId }.status)
        assertEquals("4", orders.completion(owner, orderId)?.delivered)
        assertEquals(listOf("4"), orders.deliveryLines(owner, orderId).map { it.first })
        assertIs<Outcome.Saved<String>>(orders.recordDelivery(owner, orderId, factory.ops.domain.orders.DeliveryKind.PRODUCT, "6", "5"))
        assertEquals("COMPLETED", orders.list(owner).first { it.id == orderId }.status)
        assertEquals(null, orders.nextStep(owner, orderId))
        assertEquals(listOf("4", "6"), orders.deliveryLines(owner, orderId).map { it.first })
        val logged = floor.journey().filter { line ->
            line.startsWith("ORDER") || line.startsWith("RATE") || line.startsWith("YARN") || line.startsWith("OUTPUT")
        }
        assertEquals(
            listOf(
                "ORDER CREATE OPEN PO-journey",
                "ORDER ASSIGN OPEN 9 Raju",
                "RATE SET 12.5",
                "ORDER ASSIGN WEAVING_MASTER Weaving Master",
                "ORDER ADVANCE SCHEDULED YARN_PREPARATION",
                "YARN RECEIVE 20 kg LOT-J",
                "ORDER ADVANCE YARN_PREPARATION LOOM_SETUP",
                "ORDER ADVANCE LOOM_SETUP PRODUCTION",
                "OUTPUT RECORD 10 m",
                "ORDER DELIVER 4 3",
                "ORDER DISPATCH D-1",
                "ORDER DELIVER 6 5",
                "ORDER DISPATCH D-2",
                "ORDER COMPLETE PRODUCTION COMPLETED",
            ),
            logged,
        )
    }

    @Test
    fun dailyProductionIsTaggedToTheWorkerAndTheOrderRate() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-1", "factory-pilot", "1", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-11", "2026-12-03", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val job = (orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-03", "2026-12-20", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        orders.assignMaster(owner, created.value.id, "user-master")
        assertEquals(OrderMessages.NOT_READY, (orders.recordProduction(master, job.id, "2026-12-03", "10", ProductionUnit.METERS, ProductionResult.GOOD) as Outcome.Refused).reason)
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        assertEquals(OrderMessages.CANNOT_RECORD, (orders.recordProduction(owner, job.id, "2026-12-03", "10", ProductionUnit.METERS, ProductionResult.GOOD) as Outcome.Refused).reason)
        assertEquals(OrderMessages.PRODUCTION_DATE, (orders.recordProduction(master, job.id, "2026-11-01", "10", ProductionUnit.METERS, ProductionResult.GOOD) as Outcome.Refused).reason)
        val photo = byteArrayOf(1, 2, 3)
        val first = orders.recordProduction(master, job.id, "2026-12-03", "10", ProductionUnit.METERS, ProductionResult.GOOD, photo, "2.5") as Outcome.Saved
        assertEquals("2.5", first.value.weight)
        assertEquals("250", first.value.gramsPerUnit)
        assertEquals("250", orders.gramsPerUnit("10", ProductionUnit.METERS, "2.5"))
        assertEquals("500", orders.gramsPerUnit("2", ProductionUnit.PIECES, "1"))
        assertEquals(OrderMessages.WEIGHT_INVALID, (orders.recordProduction(master, job.id, "2026-12-03", "1", ProductionUnit.METERS, ProductionResult.GOOD, weight = "abc") as Outcome.Refused).reason)
        val pieces = orders.recordProduction(inspector, job.id, "2026-12-03", "2", ProductionUnit.PIECES, ProductionResult.GOOD) as Outcome.Saved
        assertEquals(OrderMessages.COMMENT_REQUIRED, (orders.recordProduction(master, job.id, "2026-12-03", "3", ProductionUnit.METERS, ProductionResult.REJECTED, weight = "1") as Outcome.Refused).reason)
        val rejected = orders.recordProduction(master, job.id, "2026-12-03", "3", ProductionUnit.METERS, ProductionResult.REJECTED, weight = "1", comment = "Broken pick") as Outcome.Saved
        assertEquals("Broken pick", rejected.value.comment)
        assertEquals(null, first.value.comment)
        assertEquals(worker.id, first.value.workerId)
        assertEquals("125", orders.payable(first.value))
        assertEquals(null, orders.payable(pieces.value))
        assertEquals(null, orders.payable(rejected.value))
        assertEquals(3, first.value.image?.size)
        assertEquals("125", orders.payableTotal(orders.production(owner)))
        assertEquals(null, orders.billTotal(owner, created.value.id))
        assertEquals(OrderMessages.ORDER_RATE, (orders.setOrderRate(owner, created.value.id, "abc") as Outcome.Refused).reason)
        assertEquals("20", (orders.setOrderRate(owner, created.value.id, "20") as Outcome.Saved).value.rateAmount)
        store.insertShipment("ship-bill", created.value.id, "4", "")
        assertEquals("80", orders.billTotal(owner, created.value.id))
        assertEquals(3, orders.production(owner).size)
        val yarn = orders.yarnByOrder(owner, listOf(created.value.id to "40", "other-order" to "10"))
        val balance = yarn.first { it.orderId == created.value.id }
        assertEquals("40", balance.received)
        assertEquals("3.5", balance.used)
        assertEquals("36.5", balance.remaining)
        assertEquals("10", yarn.first { it.orderId == "other-order" }.remaining)
        assertEquals("0", yarn.first { it.orderId == "other-order" }.used)
        val days = orders.yarnDays(owner, listOf(Triple(created.value.id, "2026-12-01", "40")))
        val receivedDay = days.first { it.orderId == created.value.id && it.date == "2026-12-01" }
        val usedDay = days.first { it.orderId == created.value.id && it.date == "2026-12-03" }
        assertEquals("40", receivedDay.received)
        assertEquals("0", receivedDay.used)
        assertEquals("0", usedDay.received)
        assertEquals("3.5", usedDay.used)
        val onOrder = orders.productionForOrder(owner, created.value.id)
        val onWorker = orders.productionForWorker(owner, worker.id)
        assertEquals(setOf(first.value.id, pieces.value.id), onOrder.map { it.id }.toSet())
        assertEquals(onOrder.map { it.id }.toSet(), onWorker.map { it.id }.toSet())
        assertEquals(listOf(created.value.id), onWorker.map { it.orderId }.distinct())
    }

    @Test
    fun inactivePartyCannotPlaceAnOrder() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        parties.deactivateRequestingParty(admin, mehta.id)
        val refused = orders.create(
            coordinator,
            mehta.id,
            OrderDraft("PO-3", "2026-12-03", "2026-12-18", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Refused
        assertEquals(OrderMessages.PARTY, refused.reason)
    }

    @Test
    fun invoiceOnACompleteOrderListsYarnAndDeliveries() {
        val store = MemoryOrders()
        val yarns = mutableListOf<YarnReceipt>()
        val service = OrderService(store, floor, yarnFor = { factory, orderId ->
            yarns.filter { it.factoryId == factory && it.orderId == orderId }
        })
        val order = CustomerOrder("order-1", "factory-pilot", "party-1", "PO-9", "2026-12-01", "2026-12-20", "IN_PRODUCTION")
        store.insertOrder(order)
        store.insertLine(OrderLine("line-1", order.id, "Shirting", "100", "m", "per metre", false, "v1"))
        store.insertShipment("ship-1", order.id, "30", "")
        store.insertShipment("ship-2", order.id, "50", "")
        yarns += YarnReceipt(
            "yarn-1", "factory-pilot", "party-1", "LOT-1", "40", "kg", "CUSTOMER", "2026-12-04", "user-owner", "key",
            orderId = order.id,
        )
        assertEquals(OrderMessages.ORDER_NOT_COMPLETE, (service.issueInvoice(owner, order.id, "7") as Outcome.Refused).reason)
        store.updateOrderStatus(order.id, "RECONCILIATION_PENDING")
        assertEquals(OrderMessages.ALLOWANCE_REQUIRED, (service.issueInvoice(owner, order.id, " ") as Outcome.Refused).reason)
        assertEquals(OrderMessages.ALLOWANCE_RANGE, (service.issueInvoice(owner, order.id, "4") as Outcome.Refused).reason)
        assertEquals(OrderMessages.ALLOWANCE_RANGE, (service.issueInvoice(owner, order.id, "11") as Outcome.Refused).reason)
        val issued = service.issueInvoice(owner, order.id, "7.5") as Outcome.Saved
        assertEquals("40", issued.value.yarnTotal)
        assertEquals("kg", issued.value.yarnUnit)
        assertEquals("80", issued.value.deliveredTotal)
        assertEquals("m", issued.value.deliveredUnit)
        assertEquals("7.5", issued.value.allowancePercent)
        assertEquals("UNCOMPARED", issued.value.variance)
        assertEquals(issued.value.id, (service.issueInvoice(owner, order.id, "10") as Outcome.Saved).value.id)
        assertEquals(listOf("30", "50"), service.shipments(owner, order.id))
        val matched = CustomerOrder("order-2", "factory-pilot", "party-1", "PO-8", "2026-12-01", "2026-12-20", "CLOSED")
        store.insertOrder(matched)
        store.insertLine(OrderLine("line-2", matched.id, "Yarn", "40", "kg", "per kg", false, "v1"))
        store.insertShipment("ship-3", matched.id, "36", "")
        yarns += YarnReceipt(
            "yarn-2", "factory-pilot", "party-1", "LOT-2", "40", "kg", "CUSTOMER", "2026-12-04", "user-owner", "key-2",
            orderId = matched.id,
        )
        val outside = service.issueInvoice(owner, matched.id, "7.5") as Outcome.Saved
        assertEquals("OUTSIDE", outside.value.variance)
        val insideOrder = matched.copy(id = "order-3", reference = "PO-7")
        store.insertOrder(insideOrder)
        store.insertLine(OrderLine("line-3", insideOrder.id, "Yarn", "40", "kg", "per kg", false, "v1"))
        store.insertShipment("ship-4", insideOrder.id, "36", "")
        yarns += yarns.last().copy(id = "yarn-3", orderId = insideOrder.id, idempotencyKey = "key-3")
        assertEquals("WITHIN", (service.issueInvoice(owner, insideOrder.id, "10") as Outcome.Saved).value.variance)
    }

    @Test
    fun payWeekRunsMondayToSunday() {
        assertEquals("2026-11-30", PayWeek.startOf("2026-12-04"))
        assertEquals("2026-12-06", PayWeek.endOf("2026-11-30"))
        assertEquals("2024-01-01", PayWeek.startOf("2024-01-01"))
        assertEquals("2024-01-01", PayWeek.startOf("2024-01-07"))
        assertEquals("2026-11-23", PayWeek.shift("2026-11-30", -1))
        assertEquals("2026-12-07", PayWeek.shift("2026-11-30", 1))
        assertEquals(true, PayWeek.contains("2026-11-30", "2026-12-06"))
        assertEquals(false, PayWeek.contains("2026-11-30", "2026-12-07"))
        assertEquals(null, PayWeek.startOf("2026-02-31"))
    }

    @Test
    fun weeklyPayShowsPayableAndKeepsARepeatedPayment() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val worker = (parties.registerWorker(admin, "Raju") as Outcome.Saved).value
        val loom = LoomRecord("loom-pay", "factory-pilot", "9", "Rapier", "AVAILABLE")
        floor.insertLoom(loom, "2026-12-03T00:00:00Z", admin.userId)
        val created = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-pay", "2026-12-01", "2026-12-20", "Shirting", "10", "m", "per metre", false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        val job = (orders.assignJob(owner, created.value.id, loom.id, worker.id, "2026-12-01", "2026-12-20", "12.5", WorkerRateBasis.PER_METER) as Outcome.Saved).value
        orders.assignMaster(owner, created.value.id, "user-master")
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        orders.advance(owner, created.value.id)
        orders.recordProduction(master, job.id, "2026-12-04", "10", ProductionUnit.METERS, ProductionResult.GOOD)
        orders.recordProduction(master, job.id, "2026-12-04", "3", ProductionUnit.METERS, ProductionResult.REJECTED, comment = "Short length")
        orders.recordProduction(master, job.id, "2026-11-20", "4", ProductionUnit.METERS, ProductionResult.GOOD)
        val pay = PayService(orders, floor)
        val week = "2026-11-30"
        val rows = pay.week(owner, week)
        assertEquals(1, rows.size)
        assertEquals(worker.id, rows.first().workerId)
        assertEquals("125", rows.first().payable)
        assertEquals("0", rows.first().paid)
        assertEquals("125", rows.first().remaining)
        assertEquals("25", orders.amountDifference("125", "100"))
        assertEquals("-25", orders.amountDifference("100", "125"))
        assertEquals("2.5", orders.amountDifference("12.5", "10"))
        assertEquals(PayMessages.CANNOT_PAY, (pay.pay(master, worker.id, week, "2026-12-04", "125", "key-1") as Outcome.Refused).reason)
        assertEquals("125", pay.week(supervisor, week).first().payable)
        assertEquals("0", pay.week(supervisor, week).first().paid)
        assertEquals(PayMessages.CANNOT_PAY, (pay.pay(supervisor, worker.id, week, "2026-12-04", "125", "key-supervisor") as Outcome.Refused).reason)
        assertEquals(PayMessages.OUTSIDE_WEEK, (pay.pay(owner, worker.id, week, "2026-12-07", "50", "key-2") as Outcome.Refused).reason)
        assertEquals(PayMessages.AMOUNT_REQUIRED, (pay.pay(owner, worker.id, week, "2026-12-04", " ", "key-3") as Outcome.Refused).reason)
        val paid = pay.pay(owner, worker.id, week, "2026-12-04", "100", "key-1") as Outcome.Saved
        assertEquals(paid.value.id, (pay.pay(owner, worker.id, week, "2026-12-05", "40", "key-1") as Outcome.Saved).value.id)
        assertEquals("100", pay.week(owner, week).first().paid)
        assertEquals("25", pay.week(owner, week).first().remaining)
        val more = pay.pay(owner, worker.id, week, "2026-12-05", "25", "key-4") as Outcome.Saved
        assertEquals("125", pay.week(owner, week).first().paid)
        assertEquals("0", pay.week(owner, week).first().remaining)
        assertEquals(more.value.amount, "25")
        assertEquals(emptyList(), pay.week(master, week))
        assertEquals("125", pay.week(supervisor, week).first().paid)
    }

    @Test
    fun orderUnitAndKindDecideTheRateBasisAndTheYarnCost() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val purchase = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-buy", "2026-12-03", "2026-12-20", "Voile", "100", OrderUnit.METERS, OrderRateBasis.PER_SQUARE_METER, false, "v1", rateAmount = "45", kind = OrderKind.PURCHASE),
        ) as Outcome.Saved
        assertEquals(OrderKind.PURCHASE, purchase.value.kind)
        assertEquals(OrderRateBasis.PER_SQUARE_METER, orders.line(owner, purchase.value.id)?.rateBasis)
        assertEquals(
            OrderMessages.RATE_BASIS_REQUIRED,
            (orders.create(owner, mehta.id, OrderDraft("PO-bad", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_METER, false, "v1", allowedVariance = "8")) as Outcome.Refused).reason,
        )
        assertEquals(
            OrderMessages.UNIT_REQUIRED,
            (orders.create(owner, mehta.id, OrderDraft("PO-cm", "2026-12-03", "2026-12-20", "Voile", "10", "cm", OrderRateBasis.PER_FOOT, false, "v1", allowedVariance = "8")) as Outcome.Refused).reason,
        )
        val feet = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-ft", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.FEET, OrderRateBasis.PER_SQUARE_FOOT, false, "v1", allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals(OrderRateBasis.PER_SQUARE_FOOT, orders.line(owner, feet.value.id)?.rateBasis)
        val yarns = mutableListOf<YarnReceipt>()
        val billed = OrderService(store, floor, yarnFor = { factory, orderId ->
            yarns.filter { it.factoryId == factory && it.orderId == orderId }
        })
        orders.setOrderRate(owner, purchase.value.id, "45")
        store.insertShipment("ship-buy", purchase.value.id, "10", "4")
        assertEquals(listOf("10" to "4"), orders.deliveryLines(owner, purchase.value.id))
        yarns += YarnReceipt("yarn-buy", "factory-pilot", mehta.id, "LOT", "60", "kg", "CUSTOMER", "2026-12-05", owner.userId, "buy", orderId = purchase.value.id)
        assertEquals(null, billed.yarnCost(owner, purchase.value.id))
        assertEquals(null, billed.invoiceTotal(owner, purchase.value.id))
        assertEquals("450", billed.billTotal(owner, purchase.value.id))
        yarns[0] = yarns[0].copy(priceAmount = "10")
        assertEquals("600", billed.yarnCost(owner, purchase.value.id))
        assertEquals("1050", billed.invoiceTotal(owner, purchase.value.id))
        val job = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-job", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        assertEquals("8", job.value.allowedVariance)
        assertEquals("", purchase.value.allowedVariance)
        assertEquals(
            OrderMessages.VARIANCE_REQUIRED,
            (orders.create(owner, mehta.id, OrderDraft("PO-job-blank", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", kind = OrderKind.JOB_WORK)) as Outcome.Refused).reason,
        )
        assertEquals(
            OrderMessages.VARIANCE_INVALID,
            (orders.create(owner, mehta.id, OrderDraft("PO-job-bad", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", kind = OrderKind.JOB_WORK, allowedVariance = "abc")) as Outcome.Refused).reason,
        )
        store.insertShipment("ship-job", job.value.id, "10", "")
        yarns += yarns[0].copy(id = "yarn-job", orderId = job.value.id, idempotencyKey = "job", priceAmount = "10")
        assertEquals(null, billed.yarnCost(owner, job.value.id))
        assertEquals("450", billed.invoiceTotal(owner, job.value.id))
    }

    @Test
    fun completedJobWorkSubtractsYarnBeyondTheAllowedVariance() {
        val mehta = (parties.registerRequestingParty(admin, "Mehta") as Outcome.Saved).value
        val yarns = mutableListOf<YarnReceipt>()
        val billed = OrderService(store, floor, yarnFor = { factory, orderId ->
            yarns.filter { it.factoryId == factory && it.orderId == orderId }
        })
        val job = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-var", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-var", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "var", orderId = job.value.id, priceAmount = "10")
        store.insertShipment("ship-var", job.value.id, "10", "80")
        assertEquals(null, billed.jobWorkVariance(owner, job.value.id))
        assertEquals("450", billed.invoiceTotal(owner, job.value.id))
        store.updateOrderStatus(job.value.id, "COMPLETED")
        val over = billed.jobWorkVariance(owner, job.value.id)
        assertEquals("100", over?.received)
        assertEquals("80", over?.deliveredWeight)
        assertEquals("20", over?.difference)
        assertEquals("12", over?.excess)
        assertEquals("120", over?.deduction)
        assertEquals("330", billed.invoiceTotal(owner, job.value.id))
        val held = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-held-var", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-held", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "held", orderId = held.value.id, priceAmount = "10")
        store.insertShipment("ship-held", held.value.id, "10", "95")
        store.updateOrderStatus(held.value.id, "COMPLETED")
        assertEquals("0", billed.jobWorkVariance(owner, held.value.id)?.excess)
        assertEquals("0", billed.jobWorkVariance(owner, held.value.id)?.deduction)
        assertEquals("450", billed.invoiceTotal(owner, held.value.id))
        val exact = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-exact", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-exact", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "exact", orderId = exact.value.id, priceAmount = "10")
        store.insertShipment("ship-exact", exact.value.id, "10", "92")
        store.updateOrderStatus(exact.value.id, "COMPLETED")
        assertEquals("0", billed.jobWorkVariance(owner, exact.value.id)?.deduction)
        assertEquals("450", billed.invoiceTotal(owner, exact.value.id))
        val missingRate = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-rate", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-rate", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "rate", orderId = missingRate.value.id)
        store.insertShipment("ship-rate", missingRate.value.id, "10", "80")
        store.updateOrderStatus(missingRate.value.id, "COMPLETED")
        assertEquals("12", billed.jobWorkVariance(owner, missingRate.value.id)?.excess)
        assertEquals(null, billed.jobWorkVariance(owner, missingRate.value.id)?.deduction)
        assertEquals("450", billed.invoiceTotal(owner, missingRate.value.id))
        val mixed = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-mix", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-mix-a", "factory-pilot", mehta.id, "A", "60", "kg", "CUSTOMER", "2026-12-05", owner.userId, "mix-a", orderId = mixed.value.id, priceAmount = "10")
        yarns += YarnReceipt("yarn-mix-b", "factory-pilot", mehta.id, "B", "40", "kg", "CUSTOMER", "2026-12-06", owner.userId, "mix-b", orderId = mixed.value.id, priceAmount = "20")
        store.insertShipment("ship-mix", mixed.value.id, "10", "80")
        store.updateOrderStatus(mixed.value.id, "COMPLETED")
        assertEquals("168", billed.jobWorkVariance(owner, mixed.value.id)?.deduction)
        assertEquals("282", billed.invoiceTotal(owner, mixed.value.id))
        val heavy = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-heavy", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-heavy", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "heavy", orderId = heavy.value.id, priceAmount = "10")
        store.insertShipment("ship-heavy-a", heavy.value.id, "6", "70")
        store.insertShipment("ship-heavy-b", heavy.value.id, "4", "50")
        store.updateOrderStatus(heavy.value.id, "COMPLETED")
        assertEquals("120", heavy.let { billed.jobWorkVariance(owner, it.value.id)?.deliveredWeight })
        assertEquals("120", billed.jobWorkVariance(owner, heavy.value.id)?.deduction)
        assertEquals("330", billed.invoiceTotal(owner, heavy.value.id))
        val openWeight = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-open-weight", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-open", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "open", orderId = openWeight.value.id, priceAmount = "10")
        store.insertShipment("ship-open", openWeight.value.id, "10", "")
        store.updateOrderStatus(openWeight.value.id, "COMPLETED")
        assertEquals(null, billed.jobWorkVariance(owner, openWeight.value.id))
        assertEquals("450", billed.invoiceTotal(owner, openWeight.value.id))
        val returned = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-return", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-return", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "return", orderId = returned.value.id, priceAmount = "10")
        store.insertShipment("ship-return", returned.value.id, "10", "80")
        store.updateOrderStatus(returned.value.id, "COMPLETED")
        assertEquals("12", billed.jobWorkVariance(owner, returned.value.id)?.excess)
        assertEquals("120", billed.jobWorkVariance(owner, returned.value.id)?.deduction)
        val back = billed.recordDelivery(owner, returned.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "12")
        assertIs<Outcome.Saved<String>>(back)
        assertEquals("12", billed.jobWorkVariance(owner, returned.value.id)?.returned)
        assertEquals("0", billed.jobWorkVariance(owner, returned.value.id)?.excess)
        assertEquals("450", billed.invoiceTotal(owner, returned.value.id))
        assertEquals(
            OrderMessages.YARN_RETURN_OVER,
            (billed.recordDelivery(owner, returned.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "90") as Outcome.Refused).reason,
        )
        val partial = orders.create(
            owner,
            mehta.id,
            OrderDraft("PO-partial", "2026-12-03", "2026-12-20", "Voile", "10", OrderUnit.PIECES, WorkerRateBasis.PER_PIECE, false, "v1", rateAmount = "45", kind = OrderKind.JOB_WORK, allowedVariance = "8"),
        ) as Outcome.Saved
        yarns += YarnReceipt("yarn-partial", "factory-pilot", mehta.id, "LOT", "100", "kg", "CUSTOMER", "2026-12-05", owner.userId, "partial", orderId = partial.value.id, priceAmount = "10")
        store.insertShipment("ship-partial", partial.value.id, "10", "80")
        store.updateOrderStatus(partial.value.id, "COMPLETED")
        assertIs<Outcome.Saved<String>>(billed.recordDelivery(owner, partial.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "5"))
        assertEquals("7", billed.jobWorkVariance(owner, partial.value.id)?.excess)
        assertEquals("70", billed.jobWorkVariance(owner, partial.value.id)?.deduction)
        assertEquals("380", billed.invoiceTotal(owner, partial.value.id))
        assertEquals("95", billed.yarnByOrder(owner, listOf(partial.value.id to "100")).first().remaining)
        assertEquals(
            OrderMessages.YARN_RETURN_OVER,
            (billed.recordDeliveries(
                owner,
                listOf(
                    factory.ops.domain.orders.DeliveryDraft(partial.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "50"),
                    factory.ops.domain.orders.DeliveryDraft(partial.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "50"),
                ),
            ) as Outcome.Refused).reason,
        )
        assertEquals("95", billed.yarnByOrder(owner, listOf(partial.value.id to "100")).first().remaining)
        val batch = billed.recordDeliveries(
            owner,
            listOf(
                factory.ops.domain.orders.DeliveryDraft(partial.value.id, factory.ops.domain.orders.DeliveryKind.PRODUCT, "1", "1"),
                factory.ops.domain.orders.DeliveryDraft(partial.value.id, factory.ops.domain.orders.DeliveryKind.YARN, "10"),
            ),
        ) as Outcome.Saved
        assertEquals("85", billed.yarnByOrder(owner, listOf(partial.value.id to "100")).first().remaining)
        val grouped = billed.dispatchNotes(owner).first { it.id == batch.value }
        assertEquals(2, grouped.lines.size)
        assertEquals(factory.ops.domain.orders.DeliveryStatus.IN_PROCESS, grouped.status)
        assertTrue(grouped.reference.startsWith("D-"))
        val earlier = billed.dispatchNotes(owner).first { note -> note.lines.any { it.quantity == "5" } }
        assertTrue(earlier.id != grouped.id)
        assertEquals(
            OrderMessages.NAME_REQUIRED,
            (billed.updateDispatch(owner, grouped.id, factory.ops.domain.orders.DeliveryStatus.DONE, "  ", "Noted", null) as Outcome.Refused).reason,
        )
        assertEquals(
            OrderMessages.CANNOT_DELIVER,
            (billed.updateDispatch(Actor("user-worker", "factory-pilot", setOf("WORKER")), grouped.id, factory.ops.domain.orders.DeliveryStatus.DONE, "Ramesh", "Noted", null) as Outcome.Refused).reason,
        )
        assertIs<Outcome.Saved<String>>(billed.updateDispatch(owner, grouped.id, factory.ops.domain.orders.DeliveryStatus.DONE, "Ramesh", "Handed to the driver", byteArrayOf(9)))
        val closed = billed.dispatchNotes(owner).first { it.id == grouped.id }
        assertEquals(factory.ops.domain.orders.DeliveryStatus.DONE, closed.status)
        assertEquals("Ramesh", closed.receiverName)
        assertEquals("Handed to the driver", closed.comment)
        assertEquals(listOf(9.toByte()), closed.evidence?.toList())
        assertEquals(2, closed.lines.size)
        assertIs<Outcome.Saved<String>>(billed.updateDispatch(owner, grouped.id, factory.ops.domain.orders.DeliveryStatus.PARTIAL, "Ramesh", "One roll still here", null))
        assertEquals(factory.ops.domain.orders.DeliveryStatus.PARTIAL, billed.dispatchNotes(owner).first { it.id == grouped.id }.status)
    }
}

private data class StoredShipment(val id: String, val orderId: String, val quantity: String, val weight: String, val dispatchId: String = "")

private class MemoryOrders : OrderStore {
    private val orders = mutableListOf<CustomerOrder>()
    private val lines = mutableListOf<OrderLine>()
    private val samples = mutableListOf<SampleRevision>()

    override fun findOrderByReference(factoryId: String, reference: String) =
        orders.firstOrNull { it.factoryId == factoryId && it.reference == reference }
    override fun findOrder(id: String) = orders.firstOrNull { it.id == id }
    override fun listOrders(factoryId: String) = orders.filter { it.factoryId == factoryId }
    override fun insertOrder(order: CustomerOrder) { orders += order }
    override fun updateOrderStatus(id: String, status: String) {
        val index = orders.indexOfFirst { it.id == id }
        orders[index] = orders[index].copy(status = status)
    }
    override fun lineFor(orderId: String) = lines.firstOrNull { it.orderId == orderId }
    override fun insertLine(line: OrderLine) { lines += line }
    override fun updateLineRate(orderId: String, rateAmount: String) {
        val index = lines.indexOfFirst { it.orderId == orderId }
        lines[index] = lines[index].copy(rateAmount = rateAmount)
    }
    override fun samplesFor(orderId: String) = samples.filter { it.orderId == orderId }
    override fun insertSample(sample: SampleRevision) { samples += sample }
    override fun updateSample(sample: SampleRevision) {
        val index = samples.indexOfFirst { it.id == sample.id }
        samples[index] = sample
    }
    override fun listStaff(factoryId: String) = listOf(
        StaffMember("user-master", "Weaving Master", "WEAVING_MASTER"),
        StaffMember("user-inspector", "Quality Inspector", "QUALITY_INSPECTOR"),
    )
    private val jobs = mutableListOf<WeavingJob>()
    private val rates = mutableListOf<WorkerRateCard>()
    private val production = mutableListOf<DailyProduction>()
    private val outputs = mutableListOf<OutputEntry>()
    private val inspections = mutableListOf<InspectionEntry>()
    private val shipments = mutableListOf<StoredShipment>()
    private val marks = mutableListOf<factory.ops.domain.orders.DeliveryMark>()
    private val dispatches = mutableListOf<factory.ops.domain.orders.DispatchRecord>()
    override fun jobById(id: String) = jobs.firstOrNull { it.id == id }
    override fun jobsFor(orderId: String) = jobs.filter { it.orderId == orderId }.sortedBy { it.startsOn }
    override fun insertJob(job: WeavingJob) { jobs += job }
    override fun updateJob(job: WeavingJob) {
        val index = jobs.indexOfFirst { it.id == job.id }
        jobs[index] = job
    }
    override fun endJob(id: String, endsOn: String, reason: String) {
        val index = jobs.indexOfFirst { it.id == id }
        jobs[index] = jobs[index].copy(endsOn = endsOn, endReason = reason)
    }
    override fun countJobOverlap(loomId: String, startsOn: String, endsOn: String) =
        jobs.count { it.loomId == loomId && it.startsOn <= endsOn && it.endsOn >= startsOn }.toLong()
    override fun ratesFor(factoryId: String, workerId: String) = rates.filter { it.factoryId == factoryId && it.workerId == workerId }
    override fun insertRate(rate: WorkerRateCard) { rates += rate }
    override fun insertProduction(entry: DailyProduction) { production += entry }
    override fun listProduction(factoryId: String) = production.filter { it.factoryId == factoryId }
    override fun outputFor(orderId: String) = outputs.firstOrNull { it.orderId == orderId }
    override fun insertOutput(entry: OutputEntry) { outputs += entry }
    override fun inspectionFor(orderId: String) = inspections.firstOrNull { it.orderId == orderId }
    override fun insertInspection(entry: InspectionEntry) { inspections += entry }
    override fun shipped(orderId: String) = shipments.filter { it.orderId == orderId }.map { it.quantity }
    override fun shipmentLines(orderId: String) = shipments.filter { it.orderId == orderId }.map { it.quantity to it.weight }
    override fun shipmentRecords(orderId: String) = shipments.filter { it.orderId == orderId }.map { factory.ops.domain.orders.ShipmentRecord(it.id, it.quantity, it.weight, it.dispatchId) }
    override fun insertShipment(id: String, orderId: String, quantity: String, weight: String, dispatchId: String) { shipments += StoredShipment(id, orderId, quantity, weight, dispatchId) }
    fun insertShipment(id: String, orderId: String, quantity: String, weight: String) { insertShipment(id, orderId, quantity, weight, "") }
    override fun listDispatches(factoryId: String) = dispatches.filter { it.factoryId == factoryId }
    override fun insertDispatch(record: factory.ops.domain.orders.DispatchRecord) { dispatches += record }
    override fun updateDispatch(record: factory.ops.domain.orders.DispatchRecord) {
        val index = dispatches.indexOfFirst { it.id == record.id }
        dispatches[index] = record
    }
    override fun listDeliveryMarks() = marks.toList()
    override fun insertDeliveryMark(mark: factory.ops.domain.orders.DeliveryMark) { marks += mark }
    private val yarnReturns = mutableListOf<factory.ops.domain.orders.YarnReturn>()
    override fun yarnReturns(orderId: String) = yarnReturns.filter { it.orderId == orderId }
    override fun insertYarnReturn(entry: factory.ops.domain.orders.YarnReturn) { yarnReturns += entry }
    private val invoices = mutableListOf<factory.ops.domain.orders.OrderInvoice>()
    override fun findInvoice(orderId: String) = invoices.firstOrNull { it.orderId == orderId }
    override fun insertInvoice(invoice: factory.ops.domain.orders.OrderInvoice) { invoices += invoice }
    private val holds = mutableListOf<factory.ops.domain.orders.OrderHold>()
    override fun insertHold(hold: factory.ops.domain.orders.OrderHold) { holds += hold }
    override fun noteResume(holdId: String, note: String) {
        val index = holds.indexOfFirst { it.id == holdId }
        if (index >= 0) holds[index] = holds[index].copy(resumeNote = note)
    }
    override fun holdsFor(orderId: String) = holds.filter { it.orderId == orderId }.sortedByDescending { it.heldOn }
    override fun holdReasons(factoryId: String) =
        holds.filter { hold -> orders.any { it.id == hold.orderId && it.factoryId == factoryId } }
            .map { it.reason }
            .distinct()
            .sorted()
}

private class OrderFloor : FloorStore {
    private val parties = mutableListOf<PartyRecord>()
    private val looms = mutableListOf<LoomRecord>()
    private val access = setOf(
        "user-owner" to "factory-pilot",
        "user-coordinator" to "factory-pilot",
        "user-sample" to "factory-pilot",
        "user-master" to "factory-pilot",
        "user-inspector" to "factory-pilot",
        "user-preparation" to "factory-pilot",
        "user-admin" to "factory-pilot",
    )

    override fun hasFactoryAccess(userId: String, factoryId: String) = (userId to factoryId) in access
    override fun userCount(): Long = 5
    override fun findPartyByName(factoryId: String, kind: String, name: String) =
        parties.firstOrNull { it.factoryId == factoryId && it.kind == kind && it.name == name }
    override fun findParty(id: String) = parties.firstOrNull { it.id == id }
    override fun listParties(factoryId: String, kind: String) =
        parties.filter { it.factoryId == factoryId && it.kind == kind }
    override fun insertParty(party: PartyRecord, createdAt: String, createdBy: String) { parties += party }
    override fun updatePartyStatus(id: String, status: String) {
        val index = parties.indexOfFirst { it.id == id }
        parties[index] = parties[index].copy(status = status)
    }
    override fun updateParty(party: PartyRecord) = Unit
    override fun listContacts(partyId: String) = emptyList<factory.ops.domain.catalog.PartyContact>()
    override fun replaceContacts(partyId: String, contacts: List<factory.ops.domain.catalog.PartyContact>) = Unit
    override fun findLoomByCode(factoryId: String, code: String) = looms.firstOrNull { it.factoryId == factoryId && it.code == code }
    override fun findLoom(id: String) = looms.firstOrNull { it.id == id }
    override fun listLooms(factoryId: String) = looms.filter { it.factoryId == factoryId }
    override fun insertLoom(loom: LoomRecord, createdAt: String, createdBy: String) { looms += loom }
    override fun updateLoomStatus(id: String, status: String) = Unit
    override fun insertAllocation(id: String, loomId: String, endsAt: String?) = Unit
    override fun hasOpenAllocation(loomId: String, now: String) = false
    override fun insertWorkerLoom(assignment: WorkerLoomAssignment) = Unit
    override fun updateWorkerLoomEnd(id: String, endsOn: String, reason: String) = Unit
    override fun listWorkerLooms(factoryId: String): List<WorkerLoomAssignment> = emptyList()
    override fun countLoomOverlap(loomId: String, startsOn: String, endsOn: String) = 0L
    private val payments = mutableListOf<WorkerPayment>()
    override fun listWorkerPayments(factoryId: String) = payments.filter { it.factoryId == factoryId }
    override fun findWorkerPayment(factoryId: String, key: String) =
        payments.firstOrNull { it.factoryId == factoryId && it.idempotencyKey == key }
    override fun insertWorkerPayment(payment: WorkerPayment) { payments += payment }
    private val log = mutableListOf<AuditLine>()
    fun journey() = log.map { entry ->
        listOf(entry.entity, entry.action, entry.before, entry.after).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")
    }
    override fun audit(id: String, entity: String, action: String, before: String?, after: String?, actorId: String, at: String) {
        log += AuditLine(entity, action, before, after)
    }
    override fun auditCount(): Long = log.size.toLong()
}

private data class AuditLine(val entity: String, val action: String, val before: String?, val after: String?)

private class MemoryYarn(private val receipts: MutableList<YarnReceipt>) : YarnStore {
    override fun findByKey(factoryId: String, key: String) =
        receipts.firstOrNull { it.factoryId == factoryId && it.idempotencyKey == key }
    override fun insert(receipt: YarnReceipt, movementId: String) { receipts += receipt }
    override fun list(factoryId: String) = receipts.filter { it.factoryId == factoryId }
}

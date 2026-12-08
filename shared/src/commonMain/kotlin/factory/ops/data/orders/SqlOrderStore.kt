package factory.ops.data.orders

import factory.ops.db.FactoryDatabase
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.InspectionEntry
import factory.ops.domain.orders.OrderHold
import factory.ops.domain.orders.OrderInvoice
import factory.ops.domain.orders.OrderLine
import factory.ops.domain.orders.OrderStore
import factory.ops.domain.orders.DailyProduction
import factory.ops.domain.orders.OutputEntry
import factory.ops.domain.orders.SampleRevision
import factory.ops.domain.orders.StaffMember
import factory.ops.domain.orders.WeavingJob
import factory.ops.domain.orders.WorkerRateCard
import factory.ops.domain.orders.DeliveryMark
import factory.ops.domain.orders.DispatchRecord
import factory.ops.domain.orders.ShipmentRecord
import factory.ops.domain.orders.YarnReturn

class SqlOrderStore(private val database: FactoryDatabase) : OrderStore {
    private val queries = database.ordersQueries

    override fun findOrderByReference(factoryId: String, reference: String): CustomerOrder? =
        queries.findOrderByReference(factoryId, reference, ::toOrder).executeAsOneOrNull()

    override fun findOrder(id: String): CustomerOrder? =
        queries.findOrder(id, ::toOrder).executeAsOneOrNull()

    override fun listOrders(factoryId: String): List<CustomerOrder> =
        queries.listOrders(factoryId, ::toOrder).executeAsList()

    override fun insertOrder(order: CustomerOrder) {
        queries.insertOrder(
            order.id, order.factoryId, order.partyId, order.reference, order.orderedOn, order.dueOn, order.status, order.kind, order.allowedVariance,
        )
    }

    override fun updateOrderStatus(id: String, status: String) {
        queries.updateOrderStatus(status, id)
    }

    override fun lineFor(orderId: String): OrderLine? =
        queries.lineForOrder(orderId).executeAsOneOrNull()?.let {
            OrderLine(
                it.id, it.order_id, it.product, it.quantity, it.unit, it.rate_basis,
                it.sample_required != 0L, it.spec_version, it.image, it.rate_amount,
            )
        }

    override fun insertLine(line: OrderLine) {
        queries.insertLine(
            line.id,
            line.orderId,
            line.product,
            line.quantity,
            line.unit,
            line.rateBasis,
            if (line.sampleRequired) 1 else 0,
            line.specVersion,
            line.image,
            line.rateAmount,
        )
    }

    override fun updateLineRate(orderId: String, rateAmount: String) {
        queries.updateLineRate(rateAmount, orderId)
    }

    override fun samplesFor(orderId: String): List<SampleRevision> =
        queries.samplesForOrder(orderId).executeAsList().map {
            SampleRevision(it.id, it.order_id, it.revision.toInt(), it.status, it.feedback, it.evidence)
        }

    override fun insertSample(sample: SampleRevision) {
        queries.insertSample(sample.id, sample.orderId, sample.revision.toLong(), sample.status, sample.feedback, sample.evidence)
    }

    override fun updateSample(sample: SampleRevision) {
        queries.updateSample(sample.status, sample.feedback, sample.evidence, sample.id)
    }

    override fun listStaff(factoryId: String): List<StaffMember> =
        database.identityQueries.listUsersInFactory(factoryId) { id, name, role ->
            StaffMember(id, name, role)
        }.executeAsList()

    override fun jobById(id: String): WeavingJob? =
        queries.jobById(id, ::toJob).executeAsOneOrNull()

    override fun jobsFor(orderId: String): List<WeavingJob> =
        queries.jobsForOrder(orderId, ::toJob).executeAsList()

    override fun insertJob(job: WeavingJob) {
        queries.insertJob(
            job.id, job.factoryId, job.orderId, job.loomId, job.workerId, job.masterUserId, job.inspectorUserId,
            job.startsOn, job.endsOn, job.rateAmount, job.rateBasis,
        )
    }

    override fun updateJob(job: WeavingJob) {
        queries.updateJob(job.masterUserId, job.inspectorUserId, job.rateAmount, job.rateBasis, job.id)
    }

    override fun endJob(id: String, endsOn: String, reason: String) {
        queries.endJob(endsOn, reason, id)
    }

    override fun countJobOverlap(loomId: String, startsOn: String, endsOn: String): Long =
        queries.countJobOverlap(loomId, endsOn, startsOn).executeAsOne()

    override fun ratesFor(factoryId: String, workerId: String): List<WorkerRateCard> =
        queries.ratesForWorker(factoryId, workerId) { id, factory, worker, effectiveOn, amount, currency, basis ->
            WorkerRateCard(id, factory, worker, effectiveOn, amount, currency, basis)
        }.executeAsList()

    override fun insertRate(rate: WorkerRateCard) {
        queries.insertRate(rate.id, rate.factoryId, rate.workerId, rate.effectiveOn, rate.amount, rate.currency, rate.rateBasis)
    }

    override fun insertProduction(entry: DailyProduction) {
        queries.insertDailyProduction(
            entry.id, entry.factoryId, entry.orderId, entry.jobId, entry.workerId, entry.loomId, entry.workedOn,
            entry.quantity, entry.unit, entry.disposition, entry.rateAmount, entry.rateBasis, entry.recordedBy, entry.image, entry.weight, entry.gramsPerUnit, entry.comment,
        )
    }

    override fun listProduction(factoryId: String): List<DailyProduction> =
        queries.listDailyProduction(factoryId) { id, factory, order, job, worker, loom, workedOn, quantity, unit, disposition, rate, basis, recordedBy, image, weight, grams, comment ->
            DailyProduction(id, factory, order, job, worker, loom, workedOn, quantity, unit, disposition, rate, basis, recordedBy, image, weight, grams, comment)
        }.executeAsList()

    override fun outputFor(orderId: String): OutputEntry? =
        queries.outputForOrder(orderId) { id, order, good, rejected, rework, unit ->
            OutputEntry(id, order, good, rejected, rework, unit)
        }.executeAsOneOrNull()

    override fun insertOutput(entry: OutputEntry) {
        queries.insertOutput(entry.id, entry.orderId, entry.good, entry.rejected, entry.rework, entry.unit)
    }

    override fun inspectionFor(orderId: String): InspectionEntry? =
        queries.inspectionForOrder(orderId) { id, order, inspected, accepted, held, rejected, rework, released, unit ->
            InspectionEntry(id, order, inspected, accepted, held, rejected, rework, released, unit)
        }.executeAsOneOrNull()

    override fun insertInspection(entry: InspectionEntry) {
        queries.insertInspection(
            entry.id, entry.orderId, entry.inspected, entry.accepted, entry.held, entry.rejected, entry.rework, entry.released, entry.unit,
        )
    }

    override fun shipped(orderId: String): List<String> = shipmentLines(orderId).map { it.first }

    override fun insertShipment(id: String, orderId: String, quantity: String, weight: String, dispatchId: String) {
        queries.insertShipment(id, orderId, quantity, weight, dispatchId)
    }

    override fun shipmentLines(orderId: String): List<Pair<String, String>> =
        shipmentRecords(orderId).map { it.quantity to it.weight }

    override fun shipmentRecords(orderId: String): List<ShipmentRecord> =
        queries.shipmentsForOrder(orderId).executeAsList().map { ShipmentRecord(it.id, it.quantity, it.weight, it.dispatch_id) }

    override fun listDeliveryMarks(): List<DeliveryMark> =
        queries.listDeliveryMarks().executeAsList().map { DeliveryMark(it.line_id, it.status, it.comment, it.evidence) }

    override fun insertDeliveryMark(mark: DeliveryMark) {
        queries.insertDeliveryMark(mark.lineId, mark.status, mark.comment, mark.evidence)
    }

    override fun yarnReturns(orderId: String): List<YarnReturn> =
        queries.yarnReturnsForOrder(orderId).executeAsList().map { row ->
            YarnReturn(row.id, row.order_id, row.returned_on, row.quantity, row.lot, row.dispatch_id)
        }

    override fun insertYarnReturn(entry: YarnReturn) {
        queries.insertYarnReturn(entry.id, entry.orderId, entry.returnedOn, entry.quantity, entry.lot, entry.dispatchId)
    }

    override fun listDispatches(factoryId: String): List<DispatchRecord> =
        queries.listDispatches(factoryId).executeAsList().map {
            DispatchRecord(it.id, it.factory_id, it.party_id, it.reference, it.status, it.receiver_name, it.comment, it.evidence)
        }

    override fun insertDispatch(record: DispatchRecord) {
        queries.insertDispatch(record.id, record.factoryId, record.partyId, record.reference, record.status, record.receiverName, record.comment, record.evidence)
    }

    override fun updateDispatch(record: DispatchRecord) {
        queries.updateDispatch(record.status, record.receiverName, record.comment, record.evidence, record.id)
    }

    override fun findInvoice(orderId: String): OrderInvoice? =
        queries.findOrderInvoice(orderId) { id, factoryId, order, yarnTotal, yarnUnit, deliveredTotal, deliveredUnit, allowance, variance, issuedOn, issuedBy ->
            OrderInvoice(id, factoryId, order, yarnTotal, yarnUnit, deliveredTotal, deliveredUnit, allowance, variance, issuedOn, issuedBy)
        }.executeAsOneOrNull()

    override fun insertInvoice(invoice: OrderInvoice) {
        queries.insertOrderInvoice(
            invoice.id, invoice.factoryId, invoice.orderId, invoice.yarnTotal, invoice.yarnUnit,
            invoice.deliveredTotal, invoice.deliveredUnit, invoice.allowancePercent, invoice.variance,
            invoice.issuedOn, invoice.issuedBy,
        )
    }

    override fun insertHold(hold: OrderHold) {
        queries.insertOrderHold(
            hold.id, hold.orderId, hold.reason, hold.comment, hold.previousStatus, hold.heldBy, hold.heldOn, hold.resumeNote,
        )
    }

    override fun noteResume(holdId: String, note: String) {
        queries.noteOrderHoldResume(note, holdId)
    }

    override fun holdsFor(orderId: String): List<OrderHold> =
        queries.holdsForOrder(orderId) { id, order, reason, comment, previous, heldBy, heldOn, resumeNote ->
            OrderHold(id, order, reason, comment, previous, heldBy, heldOn, resumeNote)
        }.executeAsList()

    override fun holdReasons(factoryId: String): List<String> =
        queries.holdReasons(factoryId).executeAsList()
}

private fun toJob(
    id: String,
    factoryId: String,
    orderId: String,
    loomId: String,
    workerId: String,
    masterUserId: String?,
    inspectorUserId: String?,
    startsOn: String,
    endsOn: String,
    rateAmount: String,
    rateBasis: String,
    endReason: String?,
) = WeavingJob(id, factoryId, orderId, loomId, workerId, masterUserId, inspectorUserId, startsOn, endsOn, rateAmount, rateBasis, endReason)

private fun toOrder(
    id: String,
    factoryId: String,
    partyId: String,
    reference: String,
    orderedOn: String,
    dueOn: String,
    status: String,
    kind: String,
    allowedVariance: String,
) = CustomerOrder(id, factoryId, partyId, reference, orderedOn, dueOn, status, kind, allowedVariance)

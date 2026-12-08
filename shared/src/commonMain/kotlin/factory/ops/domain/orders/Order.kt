package factory.ops.domain.orders

data class YarnDay(
    val orderId: String,
    val date: String,
    val received: String,
    val used: String,
)

data class YarnBalance(
    val orderId: String,
    val received: String,
    val used: String,
    val remaining: String,
)

data class CustomerOrder(
    val id: String,
    val factoryId: String,
    val partyId: String,
    val reference: String,
    val orderedOn: String,
    val dueOn: String,
    val status: String,
    val kind: String = OrderKind.JOB_WORK,
    val allowedVariance: String = "",
)

data class OrderLine(
    val id: String,
    val orderId: String,
    val product: String,
    val quantity: String,
    val unit: String,
    val rateBasis: String,
    val sampleRequired: Boolean,
    val specVersion: String,
    val image: ByteArray? = null,
    val rateAmount: String = "",
)

data class SampleRevision(
    val id: String,
    val orderId: String,
    val revision: Int,
    val status: String,
    val feedback: String?,
    val evidence: String?,
)

data class OrderDraft(
    val reference: String,
    val orderedOn: String,
    val dueOn: String,
    val product: String,
    val quantity: String,
    val unit: String,
    val rateBasis: String,
    val sampleRequired: Boolean,
    val specVersion: String,
    val image: ByteArray? = null,
    val rateAmount: String = "",
    val kind: String = OrderKind.JOB_WORK,
    val allowedVariance: String = "",
)

data class StaffMember(val id: String, val name: String, val role: String)

data class WeavingJob(
    val id: String,
    val factoryId: String,
    val orderId: String,
    val loomId: String,
    val workerId: String,
    val masterUserId: String?,
    val inspectorUserId: String?,
    val startsOn: String,
    val endsOn: String,
    val rateAmount: String,
    val rateBasis: String,
    val endReason: String? = null,
)

data class WorkerRateCard(
    val id: String,
    val factoryId: String,
    val workerId: String,
    val effectiveOn: String,
    val amount: String,
    val currency: String,
    val rateBasis: String,
)

object WorkerRateBasis {
    const val PER_METER = "per meter"
    const val PER_PIECE = "per piece"
}

object OrderKind {
    const val PURCHASE = "PURCHASE"
    const val JOB_WORK = "JOB_WORK"
}

object OrderUnit {
    const val METERS = "m"
    const val FEET = "ft"
    const val PIECES = "piece"
}

object OrderRateBasis {
    const val PER_SQUARE_METER = "per square meter"
    const val PER_FOOT = "per foot"
    const val PER_SQUARE_FOOT = "per square foot"

    fun options(unit: String): List<String> = when (unit) {
        OrderUnit.METERS -> listOf(WorkerRateBasis.PER_METER, PER_SQUARE_METER)
        OrderUnit.FEET -> listOf(PER_FOOT, PER_SQUARE_FOOT)
        OrderUnit.PIECES -> listOf(WorkerRateBasis.PER_PIECE)
        else -> emptyList()
    }

    fun canonical(unit: String, raw: String): String? {
        val basis = raw.trim().lowercase()
        val normalized = if (basis == "per metre") WorkerRateBasis.PER_METER else basis
        return normalized.takeIf { it in options(unit) }
    }
}

data class DailyProduction(
    val id: String,
    val factoryId: String,
    val orderId: String,
    val jobId: String,
    val workerId: String,
    val loomId: String,
    val workedOn: String,
    val quantity: String,
    val unit: String,
    val disposition: String,
    val rateAmount: String,
    val rateBasis: String,
    val recordedBy: String,
    val image: ByteArray? = null,
    val weight: String? = null,
    val gramsPerUnit: String? = null,
    val comment: String? = null,
)

object ProductionUnit {
    const val METERS = "m"
    const val PIECES = "piece"
}

object ProductionResult {
    const val GOOD = "good"
    const val REJECTED = "rejected"
    const val REWORK = "rework"
}

data class OutputEntry(
    val id: String,
    val orderId: String,
    val good: String,
    val rejected: String,
    val rework: String,
    val unit: String,
)

data class InspectionEntry(
    val id: String,
    val orderId: String,
    val inspected: String,
    val accepted: String,
    val held: String,
    val rejected: String,
    val rework: String,
    val released: String,
    val unit: String,
)

enum class OrderStep {
    CONFIRM,
    SUBMIT_SAMPLE,
    APPROVE_SAMPLE,
    ASSIGN_JOB,
    SET_RATE,
    ASSIGN_MASTER,
    ASSIGN_INSPECTOR,
    START_PREPARATION,
    FINISH_PREPARATION,
    FINISH_SETUP,
    COMPLETE,
    RECORD_OUTPUT,
    INSPECT,
    SHIP,
    CLOSE,
    PAY,
}

interface OrderStore {
    fun findOrderByReference(factoryId: String, reference: String): CustomerOrder?
    fun findOrder(id: String): CustomerOrder?
    fun listOrders(factoryId: String): List<CustomerOrder>
    fun insertOrder(order: CustomerOrder)
    fun updateOrderStatus(id: String, status: String)
    fun lineFor(orderId: String): OrderLine?
    fun insertLine(line: OrderLine)
    fun updateLineRate(orderId: String, rateAmount: String)
    fun samplesFor(orderId: String): List<SampleRevision>
    fun insertSample(sample: SampleRevision)
    fun updateSample(sample: SampleRevision)
    fun listStaff(factoryId: String): List<StaffMember>
    fun jobsFor(orderId: String): List<WeavingJob>
    fun insertJob(job: WeavingJob)
    fun updateJob(job: WeavingJob)
    fun endJob(id: String, endsOn: String, reason: String)
    fun countJobOverlap(loomId: String, startsOn: String, endsOn: String): Long
    fun ratesFor(factoryId: String, workerId: String): List<WorkerRateCard>
    fun insertRate(rate: WorkerRateCard)
    fun jobById(id: String): WeavingJob?
    fun insertProduction(entry: DailyProduction)
    fun listProduction(factoryId: String): List<DailyProduction>
    fun outputFor(orderId: String): OutputEntry?
    fun insertOutput(entry: OutputEntry)
    fun inspectionFor(orderId: String): InspectionEntry?
    fun insertInspection(entry: InspectionEntry)
    fun shipped(orderId: String): List<String>
    fun shipmentLines(orderId: String): List<Pair<String, String>>
    fun shipmentRecords(orderId: String): List<ShipmentRecord>
    fun insertShipment(id: String, orderId: String, quantity: String, weight: String = "", dispatchId: String = "")
    fun yarnReturns(orderId: String): List<YarnReturn>
    fun insertYarnReturn(entry: YarnReturn)
    fun listDispatches(factoryId: String): List<DispatchRecord>
    fun insertDispatch(record: DispatchRecord)
    fun updateDispatch(record: DispatchRecord)
    fun listDeliveryMarks(): List<DeliveryMark>
    fun insertDeliveryMark(mark: DeliveryMark)
    fun findInvoice(orderId: String): OrderInvoice?
    fun insertInvoice(invoice: OrderInvoice)
    fun insertHold(hold: OrderHold)
    fun noteResume(holdId: String, note: String)
    fun holdsFor(orderId: String): List<OrderHold>
    fun holdReasons(factoryId: String): List<String>
}

data class OrderHold(
    val id: String,
    val orderId: String,
    val reason: String,
    val comment: String,
    val previousStatus: String,
    val heldBy: String,
    val heldOn: String,
    val resumeNote: String = "",
)

data class OrderCompletion(
    val ordered: String,
    val produced: String,
    val delivered: String,
    val unit: String,
    val remarkRequired: Boolean,
)

data class DeliveryDraft(
    val orderId: String,
    val kind: String,
    val quantity: String,
    val weight: String = "",
    val lot: String = "",
)

data class ShipmentRecord(val id: String, val quantity: String, val weight: String, val dispatchId: String = "")

data class DispatchRecord(
    val id: String,
    val factoryId: String,
    val partyId: String,
    val reference: String,
    val status: String,
    val receiverName: String = "",
    val comment: String = "",
    val evidence: ByteArray? = null,
)

data class DispatchItem(
    val orderId: String,
    val orderReference: String,
    val kind: String,
    val quantity: String,
    val weight: String,
)

data class DispatchNote(
    val id: String,
    val partyId: String,
    val reference: String,
    val status: String,
    val receiverName: String = "",
    val comment: String = "",
    val evidence: ByteArray? = null,
    val lines: List<DispatchItem> = emptyList(),
)

data class DeliveryMark(
    val lineId: String,
    val status: String,
    val comment: String,
    val evidence: ByteArray? = null,
)

object DeliveryStatus {
    const val IN_PROCESS = "IN_PROCESS"
    const val DONE = "DONE"
    const val PARTIAL = "PARTIAL"
    const val RETURNED = "RETURNED"
}

data class YarnReturn(
    val id: String,
    val orderId: String,
    val returnedOn: String,
    val quantity: String,
    val lot: String,
    val dispatchId: String = "",
)

object DeliveryKind {
    const val PRODUCT = "PRODUCT"
    const val YARN = "YARN"
}

data class JobWorkVariance(
    val received: String,
    val returned: String,
    val deliveredWeight: String,
    val difference: String,
    val allowedPercent: String,
    val excess: String,
    val deduction: String?,
)

data class InvoiceTotals(
    val yarnTotal: String,
    val yarnUnit: String,
    val deliveredTotal: String,
    val deliveredUnit: String,
)

data class OrderInvoice(
    val id: String,
    val factoryId: String,
    val orderId: String,
    val yarnTotal: String,
    val yarnUnit: String,
    val deliveredTotal: String,
    val deliveredUnit: String,
    val allowancePercent: String,
    val variance: String,
    val issuedOn: String,
    val issuedBy: String,
)

object OrderMessages {
    const val PARTY = "This party cannot be used on a new order."
    const val REFERENCE_REQUIRED = "Order reference is required."
    const val REFERENCE_EXISTS = "An order with this reference already exists."
    const val DATE_INVALID = "Use a date as YYYY-MM-DD."
    const val DATE_ORDER = "Due date must be on or after the order date."
    const val PRODUCT_REQUIRED = "Product is required."
    const val QUANTITY_REQUIRED = "Quantity is required."
    const val UNIT_REQUIRED = "Unit is required."
    const val RATE_BASIS_REQUIRED = "Rate basis is required."
    const val KIND_REQUIRED = "Choose purchase order or job work."
    const val VARIANCE_REQUIRED = "Enter the allowed variance."
    const val VARIANCE_INVALID = "Allowed variance must be a number."
    const val SPEC_REQUIRED = "Specification is required."
    const val CANNOT_CREATE = "You cannot add an order."
    const val CANNOT_HOLD = "You cannot hold this order."
    const val CANNOT_RESUME = "You cannot resume this order."
    const val RESUME_NOTE_REQUIRED = "Enter a justification."
    const val HOLD_REASON_REQUIRED = "Choose a reason."
    const val HOLD_COMMENT_REQUIRED = "Enter a comment."
    const val CANNOT_CONFIRM = "You cannot confirm this order."
    const val CANNOT_SAMPLE = "You cannot submit this sample."
    const val SAMPLE_REQUIRED = "Sample approval required."
    const val EVIDENCE_REQUIRED = "Customer approval needs evidence."
    const val FEEDBACK_REQUIRED = "Feedback is required."
    const val NOT_READY = "No order is ready to weave."
    const val DRAFT_LOOM = "A draft order cannot be placed on a loom."
    const val NOT_RELEASED = "Quantity exceeds released cloth."
    const val RECONCILIATION = "Reconciliation still open."
    const val ORDER_NOT_COMPLETE = "The order is not complete."
    const val ALLOWANCE_REQUIRED = "Define the allowed variance."
    const val ALLOWANCE_RANGE = "Allowed variance is from 5% to 10%."
    const val RATE = "Rate, rounding, or tolerance is not configured."
    const val RATE_AMOUNT = "Rate amount is required."
    const val MASTER_REQUIRED = "Choose the weaving master."
    const val INSPECTOR_REQUIRED = "Choose the quality inspector."
    const val OUTPUT_REQUIRED = "Good quantity is required."
    const val CANNOT_RECORD = "You cannot record production."
    const val DISPOSITION_REQUIRED = "Choose good, rejected, or rework."
    const val WEIGHT_INVALID = "Weight must be a number."
    const val PRODUCTION_DATE = "The work date is outside this loom assignment."
    const val HELD = "Held cloth cannot ship."
    const val REASON_REQUIRED = "A reason is required."
    const val REMARK_REQUIRED = "Production or delivery does not match the ordered quantity. A remark is required."
    const val DELIVERY_REMAINING = "The order is complete when the ordered quantity has been delivered."
    const val ORDER_RATE = "Order rate must be a number."
    const val CANNOT_DELIVER = "You cannot record this delivery."
    const val YARN_RETURN_OVER = "Returned yarn cannot be more than the yarn on hand."
    const val NOTHING_TO_DELIVER = "Nothing on this order can be delivered."
    const val COMMENT_REQUIRED = "Enter a comment."
    const val NAME_REQUIRED = "Enter the name of the person who receives it."
    const val ALREADY_COMPLETE = "This delivery is already complete."
}

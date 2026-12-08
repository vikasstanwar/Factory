package factory.ops.domain.catalog

data class Actor(
    val userId: String,
    val factoryId: String,
    val roles: Set<String>,
)

data class PartyDetails(
    val phone: String? = null,
    val address: String? = null,
    val city: String? = null,
    val region: String? = null,
    val postalCode: String? = null,
    val gstin: String? = null,
    val contactName: String? = null,
    val email: String? = null,
)

data class PartyContact(
    val id: String,
    val partyId: String,
    val name: String,
    val phone: String,
)

data class PartyRecord(
    val id: String,
    val factoryId: String,
    val kind: String,
    val name: String,
    val phone: String?,
    val address: String?,
    val city: String?,
    val region: String?,
    val postalCode: String?,
    val gstin: String?,
    val contactName: String?,
    val email: String?,
    val status: String,
)

data class LoomRecord(
    val id: String,
    val factoryId: String,
    val code: String,
    val loomType: String,
    val status: String,
)

data class WorkerLoomAssignment(
    val id: String,
    val factoryId: String,
    val workerId: String,
    val loomId: String,
    val startsOn: String,
    val endsOn: String,
    val endReason: String? = null,
)

data class WorkerPayment(
    val id: String,
    val factoryId: String,
    val workerId: String,
    val paidOn: String,
    val reference: String,
    val amount: String,
    val currency: String,
    val idempotencyKey: String? = null,
)

sealed interface Outcome<out T> {
    data class Saved<T>(val value: T) : Outcome<T>
    data class Refused(val reason: String) : Outcome<Nothing>
}

interface FloorStore {
    fun hasFactoryAccess(userId: String, factoryId: String): Boolean
    fun userCount(): Long
    fun findPartyByName(factoryId: String, kind: String, name: String): PartyRecord?
    fun findParty(id: String): PartyRecord?
    fun listParties(factoryId: String, kind: String): List<PartyRecord>
    fun insertParty(party: PartyRecord, createdAt: String, createdBy: String)
    fun updatePartyStatus(id: String, status: String)
    fun updateParty(party: PartyRecord)
    fun listContacts(partyId: String): List<PartyContact>
    fun replaceContacts(partyId: String, contacts: List<PartyContact>)
    fun findLoomByCode(factoryId: String, code: String): LoomRecord?
    fun findLoom(id: String): LoomRecord?
    fun listLooms(factoryId: String): List<LoomRecord>
    fun insertLoom(loom: LoomRecord, createdAt: String, createdBy: String)
    fun updateLoomStatus(id: String, status: String)
    fun insertAllocation(id: String, loomId: String, endsAt: String?)
    fun hasOpenAllocation(loomId: String, now: String): Boolean
    fun insertWorkerLoom(assignment: WorkerLoomAssignment)
    fun updateWorkerLoomEnd(id: String, endsOn: String, reason: String)
    fun listWorkerLooms(factoryId: String): List<WorkerLoomAssignment>
    fun listWorkerPayments(factoryId: String): List<WorkerPayment>
    fun findWorkerPayment(factoryId: String, key: String): WorkerPayment?
    fun insertWorkerPayment(payment: WorkerPayment)
    fun countLoomOverlap(loomId: String, startsOn: String, endsOn: String): Long
    fun audit(id: String, entity: String, action: String, before: String?, after: String?, actorId: String, at: String)
    fun auditCount(): Long
}

object FloorMessages {
    const val NAME_REQUIRED = "Name is required."
    const val GST_INVALID = "GST number must be 15 letters or digits."
    const val EMAIL_INVALID = "Email must include @."
    const val PHONE_REQUIRED = "Phone is required."
    const val PARTY_EXISTS = "A party with this name already exists."
    const val PARTY_UNUSABLE = "This party cannot be used on a new order."
    const val LOOM_NUMBER_REQUIRED = "Loom number is required."
    const val LOOM_TYPE_REQUIRED = "Loom type is required."
    const val LOOM_EXISTS = "Loom number already exists."
    const val LOOM_UNASSIGNABLE = "This loom cannot be assigned."
    const val LOOM_OPEN = "This loom has an open assignment."
    const val START_REQUIRED = "Start date is required."
    const val END_REQUIRED = "End date is required."
    const val DATE_INVALID = "Use a date as YYYY-MM-DD."
    const val DATE_ORDER = "End date must be on or after the start date."
    const val LOOM_DATE_OVERLAP = "This loom is already assigned for those dates."
    const val MAPPING_ENDED = "This mapping has already ended."
    const val REASON_REQUIRED = "A reason is required."
    const val WORKER_UNASSIGNABLE = "This worker cannot be assigned."
    const val NO_FACTORY = "No access to this factory."
    const val CANNOT_ADD_PARTY = "You cannot add a requesting party."
    const val CANNOT_ADD_LOOM = "You cannot add a loom."
    const val CANNOT_ASSIGN = "You cannot assign a loom."
    const val CANNOT_ADD_WORKER = "You cannot add a worker."
}

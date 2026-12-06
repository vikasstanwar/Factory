package factory.ops.domain.yarn

data class YarnReceipt(
    val id: String,
    val factoryId: String,
    val partyId: String,
    val lot: String,
    val quantity: String,
    val unit: String,
    val ownership: String,
    val receivedOn: String,
    val receivedBy: String,
    val idempotencyKey: String,
    val yarnType: String? = null,
    val quality: String? = null,
    val color: String? = null,
    val count: String? = null,
    val form: String? = null,
    val image: ByteArray? = null,
    val vehicleNumber: String? = null,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val orderId: String? = null,
    val priceAmount: String = "",
)

interface YarnStore {
    fun findByKey(factoryId: String, key: String): YarnReceipt?
    fun insert(receipt: YarnReceipt, movementId: String)
    fun list(factoryId: String): List<YarnReceipt>
}

object YarnMessages {
    const val CANNOT_RECEIVE = "You cannot receive yarn."
    const val LOT_REQUIRED = "Lot is required."
    const val QUANTITY_REQUIRED = "Quantity is required."
    const val ORDER_REQUIRED = "Choose an order for this party."
    const val PRICE_REQUIRED = "Enter the yarn rate."
    const val PRICE_INVALID = "Yarn rate must be a number."
}

const val PARTY_YARN = "CUSTOMER"
const val YARN_UNIT = "kg"
const val RECEIPT = "RECEIPT"

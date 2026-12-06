package factory.ops.data.yarn

import factory.ops.db.FactoryDatabase
import factory.ops.domain.yarn.RECEIPT
import factory.ops.domain.yarn.YarnReceipt
import factory.ops.domain.yarn.YarnStore

class SqlYarnStore(private val database: FactoryDatabase) : YarnStore {
    private val queries = database.yarnQueries

    override fun findByKey(factoryId: String, key: String): YarnReceipt? =
        queries.findYarnReceiptByKey(factoryId, key, ::toReceipt).executeAsOneOrNull()

    override fun insert(receipt: YarnReceipt, movementId: String) {
        queries.insertYarnReceipt(
            receipt.id, receipt.factoryId, receipt.partyId, receipt.lot, receipt.quantity, receipt.unit,
            receipt.ownership, receipt.receivedOn, receipt.receivedBy, receipt.idempotencyKey,
            receipt.yarnType, receipt.quality, receipt.color, receipt.count, receipt.form, receipt.image,
            receipt.vehicleNumber, receipt.driverName, receipt.driverPhone, receipt.orderId, receipt.priceAmount,
        )
        queries.insertStockMovement(
            movementId, receipt.factoryId, receipt.id, receipt.lot, receipt.partyId, RECEIPT,
            receipt.quantity, receipt.unit, receipt.ownership, receipt.receivedOn, receipt.receivedBy,
        )
    }

    override fun list(factoryId: String): List<YarnReceipt> =
        queries.listYarnReceipts(factoryId, ::toReceipt).executeAsList()

    private fun toReceipt(
        id: String,
        factoryId: String,
        partyId: String,
        lot: String,
        quantity: String,
        unit: String,
        ownership: String,
        receivedOn: String,
        receivedBy: String,
        idempotencyKey: String,
        yarnType: String?,
        quality: String?,
        color: String?,
        count: String?,
        form: String?,
        image: ByteArray?,
        vehicleNumber: String?,
        driverName: String?,
        driverPhone: String?,
        orderId: String?,
        priceAmount: String,
    ) = YarnReceipt(
        id, factoryId, partyId, lot, quantity, unit, ownership, receivedOn, receivedBy, idempotencyKey,
        yarnType, quality, color, count, form, image, vehicleNumber, driverName, driverPhone, orderId, priceAmount,
    )
}

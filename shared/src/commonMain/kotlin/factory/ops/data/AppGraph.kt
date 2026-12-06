package factory.ops.data

import app.cash.sqldelight.db.SqlDriver
import factory.ops.data.auth.LocalAuth
import factory.ops.data.catalog.SqlFloorStore
import factory.ops.db.FactoryDatabase
import factory.ops.data.orders.SqlOrderStore
import factory.ops.data.yarn.SqlYarnStore
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.PayService
import factory.ops.domain.production.LoomService
import factory.ops.domain.yarn.YarnService

class AppGraph(private val driver: SqlDriver) {
    private val database = FactoryDatabase(driver)
    private var remoteApplied = false
    private var databaseListener: (() -> Unit)? = null
    private val floor = SqlFloorStore(database)
    val localAuth = LocalAuth(database)
    val parties = PartyService(floor)
    val looms = LoomService(floor) { currentTimestamp() }
    private val orderStore = SqlOrderStore(database)
    private val yarnStore = SqlYarnStore(database)
    val orders = OrderService(orderStore, floor, { factoryId, orderId ->
        yarnStore.list(factoryId).filter { it.orderId == orderId }
    }) { currentTimestamp() }
    val yarn = YarnService(yarnStore, floor, orderStore::findOrder) { currentTimestamp() }
    val pay = PayService(orders, floor) { currentTimestamp() }

    fun bootstrap() {
        localAuth.seedPilotData()
    }

    fun setDatabaseListener(listener: (() -> Unit)?) {
        databaseListener = listener
        if (remoteApplied) listener?.invoke()
    }

    fun noteRemoteApplied() {
        remoteApplied = true
        databaseListener?.invoke()
    }
}

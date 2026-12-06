package factory.ops.data

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.cash.sqldelight.db.SqlDriver
import factory.ops.db.FactoryDatabase

class DriverFactory(private val context: Context) {
    fun createDriver(): SqlDriver = AndroidSqliteDriver(
        schema = FactoryDatabase.Schema,
        context = context,
        name = "factory-operations.db",
    )
}

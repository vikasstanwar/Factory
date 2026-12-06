package factory.ops.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import factory.ops.db.FactoryDatabase

class DriverFactory {
    fun createDriver(): SqlDriver = NativeSqliteDriver(
        schema = FactoryDatabase.Schema,
        name = "factory-operations.db",
    )
}

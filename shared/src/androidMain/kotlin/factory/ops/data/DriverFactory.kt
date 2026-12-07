package factory.ops.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import factory.ops.db.FactoryDatabase
import factory.ops.shared.BuildConfig

class DriverFactory(private val context: android.content.Context) {
    private var sync: RemoteSync? = null

    fun createDriver(): SqlDriver {
        val sqlite = AndroidSqliteDriver(FactoryDatabase.Schema, context, "factory-operations.db")
        sqlite.executeQuery(null, "PRAGMA journal_mode=WAL", { cursor ->
            cursor.next()
            QueryResult.Value(Unit)
        }, 0, null)
        sqlite.execute(null, OUTBOX, 0, null)
        val remote = RemoteSync(
            sqlite = sqlite,
            url = BuildConfig.FACTORY_DB_URL,
            user = BuildConfig.FACTORY_DB_USER,
            password = BuildConfig.FACTORY_DB_PASSWORD,
        )
        sync = remote
        val recording = RecordingSqlDriver(sqlite) { remote.nudge() }
        remote.start()
        return recording
    }

    fun whenRemoteApplied(listener: () -> Unit) {
        sync?.whenApplied(listener)
    }

    fun nudge() {
        sync?.nudge()
    }

    private companion object {
        const val OUTBOX = """
            CREATE TABLE IF NOT EXISTS sync_outbox (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                statement TEXT NOT NULL,
                args BLOB NOT NULL
            )
        """
    }
}

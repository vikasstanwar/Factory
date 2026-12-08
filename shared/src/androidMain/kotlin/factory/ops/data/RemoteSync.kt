package factory.ops.data

import android.util.Log
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import factory.ops.db.FactoryDatabase
import java.sql.SQLException

/**
 * The screen reads SQLite. This thread sends queued changes to Aiven, then
 * copies the shared tables back so the phone shows the same rows.
 */
class RemoteSync(
    private val sqlite: SqlDriver,
    private val url: String,
    private val user: String,
    private val password: String,
) {
    private val database = FactoryDatabase(sqlite)
    private val monitor = Object()
    private var dirty = true
    private var applied = false
    @Volatile var onApplied: (() -> Unit)? = null

    fun nudge() {
        synchronized(monitor) {
            dirty = true
            monitor.notifyAll()
        }
    }

    fun whenApplied(listener: () -> Unit) {
        onApplied = listener
        if (applied) listener()
    }

    fun start() {
        Thread({
            var remote: PostgresSqlDriver? = null
            while (true) {
                try {
                    if (remote == null) remote = PostgresSqlDriver(url, user, password)
                    do {
                        synchronized(monitor) { dirty = false }
                        push(remote)
                        if (outboxPending(sqlite) == 0L && copyRemote(remote)) deliver()
                    } while (synchronized(monitor) { dirty })
                    synchronized(monitor) {
                        if (!dirty) monitor.wait()
                    }
                } catch (error: Exception) {
                    Log.w(TAG, "sync failed", error)
                    remote?.close()
                    remote = null
                    synchronized(monitor) {
                        if (!dirty) monitor.wait(RETRY_MS)
                    }
                }
            }
        }, "factory-sync").apply { isDaemon = true }.start()
    }

    private fun deliver() {
        applied = true
        onApplied?.invoke()
    }

    private fun push(remote: PostgresSqlDriver) {
        while (true) {
            val pending = nextChange() ?: return
            try {
                remote.execute(null, pending.statement, pending.parameters) {
                    RecordingSqlDriver.decode(pending.args, this)
                }
            } catch (error: SQLException) {
                if (error.sqlState != DUPLICATE) throw error
            }
            sqlite.execute(null, "DELETE FROM sync_outbox WHERE id = ?", 1) {
                bindLong(0, pending.id)
            }
        }
    }

    private fun nextChange(): Change? {
        return sqlite.executeQuery(
            null,
            "SELECT id, statement, args FROM sync_outbox ORDER BY id LIMIT 1",
            { cursor ->
                val row = if (cursor.next().value) {
                    Change(
                        id = cursor.getLong(0) ?: 0L,
                        statement = cursor.getString(1).orEmpty(),
                        args = cursor.getBytes(2) ?: ByteArray(0),
                    )
                } else {
                    null
                }
                QueryResult.Value(row)
            },
            0,
            null,
        ).value
    }

    private fun copyRemote(remote: PostgresSqlDriver): Boolean {
        if (outboxPending(sqlite) != 0L) return false
        val loaded = MIRRORS.map { mirror -> mirror to fetchTable(remote, mirror) }
        var copied = false
        database.transaction {
            if (outboxPending(sqlite) != 0L) rollback()
            MIRRORS.asReversed().forEach { mirror ->
                sqlite.execute(null, "DELETE FROM ${mirror.table}", 0, null)
            }
            loaded.forEach { (mirror, rows) -> insertRows(mirror, rows) }
            copied = true
        }
        if (copied) Log.i(TAG, "shared tables copied to the phone")
        return copied
    }

    private fun fetchTable(remote: PostgresSqlDriver, mirror: Mirror): List<List<Any?>> {
        val names = mirror.columns.joinToString { it.name }
        return remote.executeQuery(
            null,
            "SELECT $names FROM ${mirror.table}",
            { cursor ->
                val loaded = mutableListOf<List<Any?>>()
                while (cursor.next().value) {
                    loaded += mirror.columns.mapIndexed { index, column ->
                        when (column.kind) {
                            Kind.TEXT -> cursor.getString(index)
                            Kind.LONG -> cursor.getLong(index)
                            Kind.BYTES -> cursor.getBytes(index)
                        }
                    }
                }
                QueryResult.Value(loaded)
            },
            0,
            null,
        ).value
    }

    private fun insertRows(mirror: Mirror, rows: List<List<Any?>>) {
        val names = mirror.columns.joinToString { it.name }
        val marks = mirror.columns.joinToString { "?" }
        val insert = "INSERT INTO ${mirror.table} ($names) VALUES ($marks)"
        rows.forEach { row ->
            sqlite.execute(null, insert, row.size) {
                row.forEachIndexed { index, value ->
                    when (mirror.columns[index].kind) {
                        Kind.TEXT -> bindString(index, value as String?)
                        Kind.LONG -> bindLong(index, value as Long?)
                        Kind.BYTES -> bindBytes(index, value as ByteArray?)
                    }
                }
            }
        }
    }

    private class Change(val id: Long, val statement: String, val args: ByteArray) {
        val parameters: Int
            get() = if (args.isEmpty()) 0 else java.io.DataInputStream(java.io.ByteArrayInputStream(args)).readInt()
    }

    private enum class Kind { TEXT, LONG, BYTES }

    private class Mirror(val table: String, val columns: List<Column>)

    private class Column(val name: String, val kind: Kind)

    companion object {
        private const val TAG = "FactorySync"
        private const val RETRY_MS = 5_000L
        private const val DUPLICATE = "23505"

        fun outboxPending(sqlite: SqlDriver): Long {
            return sqlite.executeQuery(
                null,
                "SELECT COUNT(*) FROM sync_outbox",
                { cursor ->
                    cursor.next()
                    QueryResult.Value(cursor.getLong(0) ?: 0L)
                },
                0,
                null,
            ).value
        }

        private fun text(name: String) = Column(name, Kind.TEXT)
        private fun long(name: String) = Column(name, Kind.LONG)
        private fun bytes(name: String) = Column(name, Kind.BYTES)
        private fun mirror(table: String, vararg columns: Column) = Mirror(table, columns.toList())

        private val MIRRORS = listOf(
            mirror("factory", text("id"), text("code"), text("name"), text("status"), text("created_at")),
            mirror("role", text("code"), text("name")),
            mirror("app_user", text("id"), text("login_name"), text("display_name"), text("password_hash"), text("status"), text("created_at")),
            mirror("user_factory_access", text("user_id"), text("factory_id"), text("role_code"), text("created_at")),
            mirror("party", text("id"), text("factory_id"), text("kind"), text("name"), text("phone"), text("address"), text("city"), text("region"), text("postal_code"), text("gstin"), text("contact_name"), text("email"), text("status"), text("created_at"), text("created_by")),
            mirror("party_contact", text("id"), text("party_id"), text("name"), text("phone")),
            mirror("loom", text("id"), text("factory_id"), text("code"), text("loom_type"), text("status"), text("created_at"), text("created_by")),
            mirror("loom_allocation", text("id"), text("loom_id"), text("ends_at")),
            mirror("worker_loom_assignment", text("id"), text("factory_id"), text("worker_id"), text("loom_id"), text("starts_on"), text("ends_on"), text("end_reason")),
            mirror("customer_order", text("id"), text("factory_id"), text("party_id"), text("reference"), text("ordered_on"), text("due_on"), text("status"), text("kind"), text("allowed_variance")),
            mirror("order_hold", text("id"), text("order_id"), text("reason"), text("comment"), text("previous_status"), text("held_by"), text("held_on"), text("resume_note")),
            mirror("order_line", text("id"), text("order_id"), text("product"), text("quantity"), text("unit"), text("rate_basis"), long("sample_required"), text("spec_version"), bytes("image"), text("rate_amount")),
            mirror("sample_revision", text("id"), text("order_id"), long("revision"), text("status"), text("feedback"), text("evidence")),
            mirror("weaving_job", text("id"), text("factory_id"), text("order_id"), text("loom_id"), text("worker_id"), text("master_user_id"), text("inspector_user_id"), text("starts_on"), text("ends_on"), text("rate_amount"), text("rate_basis"), text("end_reason")),
            mirror("worker_rate", text("id"), text("factory_id"), text("worker_id"), text("effective_on"), text("amount"), text("currency"), text("rate_basis")),
            mirror("output_entry", text("id"), text("order_id"), text("good_qty"), text("rejected_qty"), text("rework_qty"), text("unit")),
            mirror("inspection_entry", text("id"), text("order_id"), text("inspected_qty"), text("accepted_qty"), text("held_qty"), text("rejected_qty"), text("rework_qty"), text("released_qty"), text("unit")),
            mirror("yarn_receipt", text("id"), text("factory_id"), text("party_id"), text("lot"), text("quantity"), text("unit"), text("ownership"), text("received_on"), text("received_by"), text("idempotency_key"), text("yarn_type"), text("quality"), text("color"), text("yarn_count"), text("form"), bytes("image"), text("vehicle_number"), text("driver_name"), text("driver_phone"), text("order_id"), text("price_amount")),
            mirror("stock_movement", text("id"), text("factory_id"), text("receipt_id"), text("lot"), text("party_id"), text("kind"), text("quantity"), text("unit"), text("ownership"), text("occurred_on"), text("actor_id")),
            mirror("daily_production", text("id"), text("factory_id"), text("order_id"), text("job_id"), text("worker_id"), text("loom_id"), text("worked_on"), text("quantity"), text("unit"), text("disposition"), text("rate_amount"), text("rate_basis"), text("recorded_by"), bytes("image"), text("weight"), text("grams_per_unit"), text("comment")),
            mirror("dispatch_order", text("id"), text("factory_id"), text("party_id"), text("reference"), text("status"), text("receiver_name"), text("comment"), bytes("evidence")),
            mirror("order_shipment", text("id"), text("order_id"), text("quantity"), text("weight"), text("dispatch_id")),
            mirror("yarn_return", text("id"), text("order_id"), text("returned_on"), text("quantity"), text("lot"), text("dispatch_id")),
            mirror("delivery_mark", text("line_id"), text("status"), text("comment"), bytes("evidence")),
            mirror("order_invoice", text("id"), text("factory_id"), text("order_id"), text("yarn_total"), text("yarn_unit"), text("delivered_total"), text("delivered_unit"), text("allowance_percent"), text("variance"), text("issued_on"), text("issued_by")),
            mirror("worker_payment", text("id"), text("factory_id"), text("worker_id"), text("paid_on"), text("reference"), text("amount"), text("currency"), text("idempotency_key")),
            mirror("audit_event", text("id"), text("entity"), text("action"), text("before_text"), text("after_text"), text("reason"), text("actor_id"), text("at")),
        )
    }
}

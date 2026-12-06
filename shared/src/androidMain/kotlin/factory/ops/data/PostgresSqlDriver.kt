package factory.ops.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

class PostgresSqlDriver(
    url: String,
    user: String,
    password: String,
) : SqlDriver {
    private val connection: Connection
    private val transactions = ArrayDeque<PgTransaction>()
    private val listeners = mutableMapOf<String, MutableSet<Query.Listener>>()

    init {
        Class.forName("org.postgresql.Driver")
        connection = DriverManager.getConnection(url, user, password)
        connection.createStatement().use { statement ->
            statement.execute("SET search_path TO factory")
        }
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> = synchronized(connection) {
        connection.prepareStatement(translate(sql)).use { statement ->
            binders?.invoke(Binder(statement))
            QueryResult.Value(statement.executeUpdate().toLong())
        }
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> = synchronized(connection) {
        connection.prepareStatement(translate(sql)).use { statement ->
            binders?.invoke(Binder(statement))
            statement.executeQuery().use { rows -> mapper(Cursor(rows)) }
        }
    }

    override fun newTransaction(): QueryResult<Transacter.Transaction> = synchronized(connection) {
        val enclosing = transactions.lastOrNull()
        if (enclosing == null) connection.autoCommit = false
        val transaction = PgTransaction(enclosing)
        transactions.add(transaction)
        QueryResult.Value(transaction)
    }

    override fun currentTransaction(): Transacter.Transaction? = transactions.lastOrNull()

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
        queryKeys.forEach { key -> listeners.getOrPut(key) { mutableSetOf() }.add(listener) }
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
        queryKeys.forEach { key -> listeners[key]?.remove(listener) }
    }

    override fun notifyListeners(vararg queryKeys: String) {
        queryKeys.flatMap { listeners[it].orEmpty() }.toSet().forEach { it.queryResultsChanged() }
    }

    override fun close() {
        connection.close()
    }

    private inner class PgTransaction(
        override val enclosingTransaction: Transacter.Transaction?,
    ) : Transacter.Transaction() {
        override fun endTransaction(successful: Boolean): QueryResult<Unit> = synchronized(connection) {
            transactions.remove(this)
            if (enclosingTransaction == null) {
                if (successful) connection.commit() else connection.rollback()
                connection.autoCommit = true
            }
            QueryResult.Value(Unit)
        }
    }

    private class Binder(private val statement: PreparedStatement) : SqlPreparedStatement {
        override fun bindBytes(index: Int, bytes: ByteArray?) = bind(index) {
            if (bytes == null) statement.setNull(it, Types.BINARY) else statement.setBytes(it, bytes)
        }

        override fun bindLong(index: Int, long: Long?) = bind(index) {
            if (long == null) statement.setNull(it, Types.BIGINT) else statement.setLong(it, long)
        }

        override fun bindDouble(index: Int, double: Double?) = bind(index) {
            if (double == null) statement.setNull(it, Types.DOUBLE) else statement.setDouble(it, double)
        }

        override fun bindString(index: Int, string: String?) = bind(index) {
            if (string == null) statement.setNull(it, Types.VARCHAR) else statement.setString(it, string)
        }

        override fun bindBoolean(index: Int, boolean: Boolean?) = bindLong(index, boolean?.let { if (it) 1L else 0L })

        private fun bind(index: Int, write: (Int) -> Unit) = write(index + 1)
    }

    private class Cursor(private val rows: ResultSet) : SqlCursor {
        override fun next(): QueryResult<Boolean> = QueryResult.Value(rows.next())

        override fun getString(index: Int): String? = rows.getString(index + 1)

        override fun getLong(index: Int): Long? {
            val value = rows.getLong(index + 1)
            return if (rows.wasNull()) null else value
        }

        override fun getBytes(index: Int): ByteArray? = rows.getBytes(index + 1)

        override fun getDouble(index: Int): Double? {
            val value = rows.getDouble(index + 1)
            return if (rows.wasNull()) null else value
        }

        override fun getBoolean(index: Int): Boolean? = getLong(index)?.let { it != 0L }
    }

    private fun translate(sql: String): String {
        val ignored = Regex("(?i)INSERT\\s+OR\\s+IGNORE\\s+INTO")
        if (!ignored.containsMatchIn(sql)) return sql
        return ignored.replace(sql, "INSERT INTO").trimEnd() + " ON CONFLICT DO NOTHING"
    }
}

package factory.ops.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * Writes land in SQLite immediately. Each change is also queued so a background
 * sync can send the same statement to Aiven without blocking the screen.
 */
class RecordingSqlDriver(
    private val sqlite: SqlDriver,
    private val onWrite: () -> Unit,
) : SqlDriver {
    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        val captured = CapturedStatement(parameters).also { binders?.invoke(it) }
        val result = sqlite.execute(identifier, sql, parameters, binders)
        if (records(sql)) {
            sqlite.execute(null, INSERT_OUTBOX, 2) {
                bindString(0, sql)
                bindBytes(1, captured.encode())
            }
            onWrite()
        }
        return result
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> = sqlite.executeQuery(identifier, sql, mapper, parameters, binders)

    override fun newTransaction(): QueryResult<Transacter.Transaction> = sqlite.newTransaction()

    override fun currentTransaction(): Transacter.Transaction? = sqlite.currentTransaction()

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
        sqlite.addListener(*queryKeys, listener = listener)
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
        sqlite.removeListener(*queryKeys, listener = listener)
    }

    override fun notifyListeners(vararg queryKeys: String) {
        sqlite.notifyListeners(*queryKeys)
    }

    override fun close() {
        sqlite.close()
    }

    private fun records(sql: String): Boolean {
        val verb = sql.trimStart().take(12).lowercase()
        return verb.startsWith("insert") || verb.startsWith("update") || verb.startsWith("delete")
    }

    private class CapturedStatement(parameters: Int) : SqlPreparedStatement {
        private val values = arrayOfNulls<Arg>(parameters)

        override fun bindBytes(index: Int, bytes: ByteArray?) {
            values[index] = Arg.Bytes(bytes)
        }

        override fun bindLong(index: Int, long: Long?) {
            values[index] = Arg.LongValue(long)
        }

        override fun bindDouble(index: Int, double: Double?) {
            values[index] = Arg.DoubleValue(double)
        }

        override fun bindString(index: Int, string: String?) {
            values[index] = Arg.Text(string)
        }

        override fun bindBoolean(index: Int, boolean: Boolean?) {
            values[index] = Arg.Bool(boolean)
        }

        fun encode(): ByteArray {
            val buffer = ByteArrayOutputStream()
            val out = DataOutputStream(buffer)
            out.writeInt(values.size)
            values.forEach { value ->
                when (value) {
                    null -> out.writeByte(NULL)
                    is Arg.Text -> out.writeText(TEXT, value.value)
                    is Arg.LongValue -> {
                        out.writeByte(LONG)
                        out.writeBoolean(value.value != null)
                        if (value.value != null) out.writeLong(value.value)
                    }
                    is Arg.DoubleValue -> {
                        out.writeByte(DOUBLE)
                        out.writeBoolean(value.value != null)
                        if (value.value != null) out.writeDouble(value.value)
                    }
                    is Arg.Bytes -> out.writeBytes(BYTES, value.value)
                    is Arg.Bool -> {
                        out.writeByte(BOOL)
                        out.writeBoolean(value.value != null)
                        if (value.value != null) out.writeBoolean(value.value)
                    }
                }
            }
            return buffer.toByteArray()
        }
    }

    private sealed interface Arg {
        class Text(val value: String?) : Arg
        class LongValue(val value: Long?) : Arg
        class DoubleValue(val value: Double?) : Arg
        class Bytes(val value: ByteArray?) : Arg
        class Bool(val value: Boolean?) : Arg
    }

    companion object {
        const val INSERT_OUTBOX = "INSERT INTO sync_outbox(statement, args) VALUES (?, ?)"
        private const val NULL = 0
        private const val TEXT = 1
        private const val LONG = 2
        private const val DOUBLE = 3
        private const val BYTES = 4
        private const val BOOL = 5

        fun decode(encoded: ByteArray, statement: SqlPreparedStatement) {
            val input = DataInputStream(ByteArrayInputStream(encoded))
            val count = input.readInt()
            repeat(count) { index ->
                when (input.readByte().toInt()) {
                    NULL -> statement.bindString(index, null)
                    TEXT -> statement.bindString(index, input.readText())
                    LONG -> statement.bindLong(index, if (input.readBoolean()) input.readLong() else null)
                    DOUBLE -> statement.bindDouble(index, if (input.readBoolean()) input.readDouble() else null)
                    BYTES -> statement.bindBytes(index, input.readPayload())
                    BOOL -> statement.bindBoolean(index, if (input.readBoolean()) input.readBoolean() else null)
                }
            }
        }

        private fun DataOutputStream.writeText(kind: Int, value: String?) {
            writeByte(kind)
            writeBoolean(value != null)
            if (value != null) {
                val bytes = value.encodeToByteArray()
                writeInt(bytes.size)
                write(bytes)
            }
        }

        private fun DataOutputStream.writeBytes(kind: Int, value: ByteArray?) {
            writeByte(kind)
            writeInt(value?.size ?: -1)
            if (value != null) write(value)
        }

        private fun DataInputStream.readText(): String? {
            if (!readBoolean()) return null
            return readPayload()?.decodeToString()
        }

        private fun DataInputStream.readPayload(): ByteArray? {
            val size = readInt()
            if (size < 0) return null
            val bytes = ByteArray(size)
            readFully(bytes)
            return bytes
        }
    }
}

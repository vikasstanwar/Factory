package factory.ops.domain.orders

import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.FloorMessages
import factory.ops.domain.catalog.FloorStore
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.WorkerPayment
import factory.ops.domain.catalog.newId

data class WorkerWeekPay(
    val workerId: String,
    val payable: String,
    val paid: String,
    val remaining: String,
    val production: List<DailyProduction>,
    val payments: List<WorkerPayment>,
)

class PayService(
    private val orders: OrderService,
    private val floor: FloorStore,
    private val clock: () -> String = { "2026-12-04T00:00:00Z" },
) {
    fun week(actor: Actor, weekStart: String): List<WorkerWeekPay> {
        if (!canViewPay(actor) || !floor.hasFactoryAccess(actor.userId, actor.factoryId)) return emptyList()
        if (PayWeek.endOf(weekStart) == null) return emptyList()
        val produced = orders.production(actor).filter { PayWeek.contains(weekStart, it.workedOn) }
        val payments = floor.listWorkerPayments(actor.factoryId).filter { PayWeek.contains(weekStart, it.paidOn) }
        val workerIds = (produced.map { it.workerId } + payments.map { it.workerId }).distinct()
        return workerIds.mapNotNull { workerId ->
            val rows = produced.filter { it.workerId == workerId && orders.payable(it) != null }
            val paidRows = payments.filter { it.workerId == workerId }
            if (rows.isEmpty() && paidRows.isEmpty()) null
            else {
                val payable = orders.payableTotal(rows)
                val paid = orders.amountTotal(paidRows.map { it.amount })
                WorkerWeekPay(
                    workerId,
                    payable,
                    paid,
                    orders.amountDifference(payable, paid),
                    rows.sortedBy { it.workedOn },
                    paidRows,
                )
            }
        }
    }

    fun pay(actor: Actor, workerId: String, weekStart: String, paidOn: String, amount: String, key: String): Outcome<WorkerPayment> {
        if (!canPay(actor)) return Outcome.Refused(PayMessages.CANNOT_PAY)
        if (!floor.hasFactoryAccess(actor.userId, actor.factoryId)) return Outcome.Refused(FloorMessages.NO_FACTORY)
        floor.findWorkerPayment(actor.factoryId, key)?.let { return Outcome.Saved(it) }
        val worker = floor.findParty(workerId)
        if (worker == null || worker.factoryId != actor.factoryId || worker.kind != "WORKER" || worker.status != "ACTIVE") {
            return Outcome.Refused(PayMessages.WORKER)
        }
        if (PayWeek.endOf(weekStart) == null || !PayWeek.contains(weekStart, paidOn)) {
            return Outcome.Refused(PayMessages.OUTSIDE_WEEK)
        }
        val value = positiveAmount(amount) ?: return Outcome.Refused(PayMessages.AMOUNT_REQUIRED)
        val saved = WorkerPayment(
            newId(), actor.factoryId, worker.id, paidOn.trim(), weekStart, value, "", key,
        )
        floor.insertWorkerPayment(saved)
        floor.audit(newId(), "PAYMENT", "PAY", null, "$value $weekStart", actor.userId, clock())
        return Outcome.Saved(saved)
    }

    private fun canPay(actor: Actor): Boolean =
        actor.roles.any { it == "OWNER" || it == "ACCOUNTS_PAYROLL" }

    private fun canViewPay(actor: Actor): Boolean =
        canPay(actor) || actor.roles.contains("PRODUCTION_SUPERVISOR")

    private fun positiveAmount(raw: String): String? {
        val value = raw.trim()
        if (!value.matches(Regex("""^\d+(?:\.\d{1,3})?$"""))) return null
        if (value.none { it.isDigit() && it != '0' }) return null
        return value
    }
}

object PayMessages {
    const val CANNOT_PAY = "You cannot record a payment."
    const val WORKER = "This worker cannot be paid."
    const val OUTSIDE_WEEK = "The payment date is outside this week."
    const val AMOUNT_REQUIRED = "Payment amount is required."
}

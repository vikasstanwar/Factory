package factory.ops.ui.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import factory.ops.ui.components.pageScroll
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.PayService
import factory.ops.domain.orders.PayWeek
import factory.ops.domain.orders.WorkerWeekPay
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.raisedCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Canvas
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import kotlin.uuid.Uuid
import org.jetbrains.compose.resources.stringResource

@Composable
fun PayScreen(
    orders: OrderService,
    parties: PartyService,
    pay: PayService,
    actor: Actor,
    modifier: Modifier = Modifier,
    canRecord: Boolean = true,
) {
    val today = orders.today(actor)
    var weekStart by remember { mutableStateOf(PayWeek.startOf(today).orEmpty()) }
    var workerId by remember { mutableStateOf<String?>(null) }
    var amount by remember { mutableStateOf("") }
    var paidOn by remember(weekStart) { mutableStateOf(if (PayWeek.contains(weekStart, today)) today else weekStart) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableStateOf(0) }
    var key by remember { mutableStateOf(Uuid.random().toString()) }
    val weekEnd = PayWeek.endOf(weekStart).orEmpty()
    val rows = pay.week(actor, weekStart).let { if (revision < 0) emptyList() else it }
        .sortedBy { row -> parties.list(actor, "WORKER").firstOrNull { it.id == row.workerId }?.name.orEmpty() }
    val workers = parties.list(actor, "WORKER")
    val ordersInFactory = orders.list(actor)
    val payableLabel = stringResource(Res.string.field_payable)
    val paidLabel = stringResource(Res.string.field_paid)
    val remainingLabel = stringResource(Res.string.field_remaining)
    AppBackHandler(enabled = workerId != null) {
        workerId = null
        error = null
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).pageScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PageText(
                    stringResource(Res.string.action_earlier_week),
                    style = FactoryType.meta.copy(color = Action),
                    modifier = Modifier.clickable {
                        weekStart = PayWeek.shift(weekStart, -1) ?: weekStart
                        workerId = null
                        error = null
                    }.heightIn(min = 48.dp),
                )
                PageText(
                    stringResource(Res.string.action_later_week),
                    style = FactoryType.meta.copy(color = Action),
                    modifier = Modifier.clickable {
                        weekStart = PayWeek.shift(weekStart, 1) ?: weekStart
                        workerId = null
                        error = null
                    }.heightIn(min = 48.dp),
                )
            }
            PageText("$weekStart – $weekEnd", style = FactoryType.meta)
            PageText(stringResource(Res.string.week_payable), style = FactoryType.meta)
            PageText(orders.amountTotal(rows.map { it.payable }), style = FactoryType.screenTitle)
            if (rows.isEmpty()) {
                PageText(stringResource(Res.string.empty_week_pay), style = FactoryType.body)
            } else {
                OnSurface {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .raisedCard(),
                ) {
                    TableRow(
                        stringResource(Res.string.role_worker),
                        payableLabel,
                        paidLabel,
                        remainingLabel,
                        header = true,
                    )
                    rows.forEach { row ->
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                        val name = workers.firstOrNull { it.id == row.workerId }?.name.orEmpty()
                        val open = workerId == row.workerId
                        TableRow(
                            name,
                            row.payable,
                            row.paid,
                            row.remaining,
                            onClick = {
                                workerId = if (open) null else row.workerId
                                amount = ""
                                error = null
                            },
                        )
                        if (open) WorkerWeekDetail(orders, ordersInFactory, row)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    TableRow(
                        stringResource(Res.string.label_total),
                        orders.amountTotal(rows.map { it.payable }),
                        orders.amountTotal(rows.map { it.paid }),
                        orders.amountDifference(orders.amountTotal(rows.map { it.payable }), orders.amountTotal(rows.map { it.paid })),
                    )
                    if (canRecord && rows.any { it.workerId == workerId }) {
                        Box(Modifier.fillMaxWidth().height(16.dp).background(Canvas))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(Modifier.weight(1f)) {
                                LabeledField(stringResource(Res.string.field_payment_date), paidOn, { paidOn = it; error = null }, placeholder = stringResource(Res.string.date_hint))
                            }
                            Box(Modifier.weight(1f)) {
                                LabeledField(stringResource(Res.string.field_payment_amount), amount, { amount = it; error = null }, keyboard = KeyboardType.Decimal)
                            }
                        }
                    }
                }
                }
            }
            if (error != null) PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
        }
        if (canRecord && rows.any { it.workerId == workerId }) {
            RegisterAction(stringResource(Res.string.action_pay), enabled = amount.isNotBlank()) {
                val selected = rows.first { it.workerId == workerId }
                when (val result = pay.pay(actor, selected.workerId, weekStart, paidOn, amount, key)) {
                    is Outcome.Saved -> {
                        amount = ""
                        error = null
                        key = Uuid.random().toString()
                        revision += 1
                    }
                    is Outcome.Refused -> error = result.reason
                }
            }
        }
    }
}

@Composable
private fun WorkerWeekDetail(
    orders: OrderService,
    orderRows: List<CustomerOrder>,
    row: WorkerWeekPay,
) {
    row.production.forEach { entry ->
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        val reference = orderRows.firstOrNull { it.id == entry.orderId }?.reference.orEmpty()
        val made = listOf(shortDate(entry.workedOn), "${entry.quantity} ${entry.unit}").filter { it.isNotBlank() }.joinToString(" · ")
        TableRow(listOf(reference, made).filter { it.isNotBlank() }.joinToString("\n"), orders.payable(entry).orEmpty(), "", "", detail = true)
    }
    row.payments.sortedBy { it.paidOn }.forEach { payment ->
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        TableRow(shortDate(payment.paidOn), "", payment.amount, "", detail = true)
    }
}

private fun shortDate(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val year = parts[0].toIntOrNull() ?: return iso
    val month = parts[1].toIntOrNull() ?: return iso
    val day = parts[2].toIntOrNull() ?: return iso
    return "$day/$month/${year % 100}"
}

@Composable
private fun TableRow(
    name: String,
    payable: String,
    paid: String,
    remaining: String,
    header: Boolean = false,
    detail: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val style = when {
        header -> FactoryType.caption
        detail -> FactoryType.meta
        else -> FactoryType.body
    }
    val number = when {
        header -> FactoryType.caption
        detail -> FactoryType.body
        else -> FactoryType.section
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageText(name, style = style, modifier = Modifier.weight(1.4f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        PageText(payable, style = number, modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        PageText(paid, style = number, modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        PageText(remaining, style = number, modifier = Modifier.weight(1.15f), textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
}

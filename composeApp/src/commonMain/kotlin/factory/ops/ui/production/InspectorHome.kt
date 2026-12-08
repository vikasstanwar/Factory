package factory.ops.ui.production

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.DailyProduction
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.ProductionResult
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.production.LoomService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.MetricTile
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.StatusTone
import factory.ops.ui.components.pageScroll
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.InkMuted
import org.jetbrains.compose.resources.stringResource

@Composable
fun InspectorHome(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
) {
    SideEffect { onForm(false) }
    val today = orders.today(actor)
    val listed = orders.list(actor)
    fun stageOf(order: CustomerOrder) = orders.stage(order, orders.jobs(actor, order.id))
    val production = listed.filter { stageOf(it) == "PRODUCTION" }
    val collect = production.filter { order ->
        orders.jobs(actor, order.id).any { it.startsOn <= today && today <= it.endsOn }
    }
    val collectedToday = orders.production(actor).filter { it.workedOn == today }
    val held = listed.filter { stageOf(it) == "ON_HOLD" }
    val ordersUnit = stringResource(Res.string.unit_orders)
    val entriesUnit = stringResource(Res.string.unit_entries)
    val customers = parties.list(actor, "CUSTOMER")
    Column(
        modifier.pageScroll(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            listOf(
                Triple(stringResource(Res.string.orders_in_production), production.size.toString(), ordersUnit),
                Triple(stringResource(Res.string.metric_collected_today), collectedToday.size.toString(), entriesUnit),
            ),
            listOf(
                Triple(stringResource(Res.string.metric_to_collect), collect.size.toString(), ordersUnit),
                Triple(stringResource(Res.string.hold_orders), held.size.toString(), ordersUnit),
            ),
        ).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (title, quantity, unit) ->
                    MetricTile(title, quantity, unit, Modifier.weight(1f), titleColor = InkMuted)
                }
            }
        }
        PageText(stringResource(Res.string.section_collect_today), style = FactoryType.section)
        if (collect.isEmpty()) {
            PageText(stringResource(Res.string.empty_collect_today), style = FactoryType.body)
        }
        collect.sortedBy { it.dueOn }.forEach { order ->
            val recorded = collectedToday.any { it.orderId == order.id }
            OrderLine(
                order,
                if (recorded) stringResource(Res.string.activity_collected) else stringResource(Res.string.activity_collect),
                if (recorded) StatusTone.Good else StatusTone.Hold,
                orders,
                actor,
                customers,
            )
        }
        ProductionToday(orders, parties, looms, actor)
    }
}

@Composable
fun InspectorProduction(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
) {
    var orderId by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val open = recording || orderId != null
    SideEffect { onForm(open) }
    AppBackHandler(enabled = open) {
        orderId = null
        recording = false
    }
    if (open) {
        ProductionEntry(orders, parties, looms, actor, modifier, orderId) {
            orderId = null
            recording = false
            revision += 1
        }
        return
    }
    val listed = orders.list(actor).let { if (revision < 0) emptyList() else it }
    val production = listed.filter { orders.stage(it, orders.jobs(actor, it.id)) == "PRODUCTION" }
    val collected = orders.production(actor).filter { entry -> production.any { it.id == entry.orderId } }
    val customers = parties.list(actor, "CUSTOMER")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).pageScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PageText(stringResource(Res.string.orders_in_production), style = FactoryType.section)
            CountLine(production.size.toString(), stringResource(Res.string.unit_orders))
            if (production.isEmpty()) {
                PageText(stringResource(Res.string.empty_in_production), style = FactoryType.body)
            }
            production.sortedBy { it.dueOn }.forEach { order ->
                OrderLine(
                    order,
                    stringResource(Res.string.status_production),
                    StatusTone.Muted,
                    orders,
                    actor,
                    customers,
                    onOpen = { orderId = it },
                )
            }
            PageText(stringResource(Res.string.section_collection), style = FactoryType.section)
            if (collected.isEmpty()) {
                PageText(stringResource(Res.string.empty_production_recorded), style = FactoryType.body)
            }
            collected.forEach { entry -> CollectionLine(orders, parties, looms, actor, entry) }
        }
        RegisterAction(stringResource(Res.string.action_report_production), enabled = production.isNotEmpty()) {
            recording = true
        }
    }
}

@Composable
fun InspectorHold(
    orders: OrderService,
    parties: PartyService,
    actor: Actor,
    modifier: Modifier = Modifier,
) {
    val listed = orders.list(actor)
    val held = listed.filter { orders.stage(it, orders.jobs(actor, it.id)) == "ON_HOLD" }
    val customers = parties.list(actor, "CUSTOMER")
    Column(
        modifier.pageScroll(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageText(stringResource(Res.string.hold_orders), style = FactoryType.section)
        CountLine(held.size.toString(), stringResource(Res.string.unit_orders))
        if (held.isEmpty()) {
            PageText(stringResource(Res.string.empty_on_hold), style = FactoryType.body)
            return
        }
        held.sortedBy { it.dueOn }.forEach { order ->
            val hold = orders.holdFor(actor, order.id)
            val party = customers.firstOrNull { it.id == order.partyId }?.name.orEmpty()
            val comment = hold?.comment.orEmpty()
            RecordCard(
                reference = order.reference,
                status = stringResource(Res.string.status_on_hold),
                tone = StatusTone.Hold,
                party = listOf(party, comment).filter { it.isNotBlank() }.joinToString(" · "),
                quantity = "",
                unit = "",
                tag = hold?.reason.orEmpty(),
                tagTone = StatusTone.Hold,
                onClick = {},
            )
        }
    }
}

@Composable
fun CollectionHome(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
) {
    var orderId by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    SideEffect { onForm(orderId != null) }
    AppBackHandler(enabled = orderId != null) { orderId = null }
    if (orderId != null) {
        ProductionEntry(orders, parties, looms, actor, modifier, orderId) {
            orderId = null
            revision += 1
        }
        return
    }
    val today = orders.today(actor)
    val listed = orders.list(actor).let { if (revision < 0) emptyList() else it }
    val customers = parties.list(actor, "CUSTOMER")
    fun stageOf(order: CustomerOrder) = orders.stage(order, orders.jobs(actor, order.id))
    val production = listed.filter { stageOf(it) == "PRODUCTION" }
    val collect = production.filter { order ->
        orders.jobs(actor, order.id).any { it.startsOn <= today && today <= it.endsOn }
    }
    val later = production.filter { order -> collect.none { it.id == order.id } }
    val completed = listed.filter { stageOf(it) == "COMPLETED" }
    Column(
        modifier.pageScroll(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val productionLabel = stringResource(Res.string.status_production)
        val completedLabel = stringResource(Res.string.status_completed)
        OrderGroup(stringResource(Res.string.section_collect_today), collect, stringResource(Res.string.empty_collect_today), productionLabel, orders, actor, customers) { orderId = it }
        OrderGroup(productionLabel, later, stringResource(Res.string.empty_in_production), productionLabel, orders, actor, customers) { orderId = it }
        OrderGroup(completedLabel, completed, stringResource(Res.string.empty_completed), completedLabel, orders, actor, customers) { _ -> }
    }
}

@Composable
private fun CountLine(quantity: String, unit: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        PageText(quantity, style = FactoryType.quantity)
        PageText(unit, style = FactoryType.body)
    }
}

@Composable
private fun OrderLine(
    order: CustomerOrder,
    status: String,
    tone: StatusTone,
    service: OrderService,
    actor: Actor,
    customers: List<factory.ops.domain.catalog.PartyRecord>,
    onOpen: (String) -> Unit = {},
) {
    val line = service.line(actor, order.id)
    RecordCard(
        reference = order.reference,
        status = status,
        tone = tone,
        party = customers.firstOrNull { it.id == order.partyId }?.name.orEmpty(),
        quantity = line?.quantity.orEmpty(),
        unit = line?.unit.orEmpty(),
        onClick = { onOpen(order.id) },
    )
}

@Composable
private fun CollectionLine(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    entry: DailyProduction,
) {
    val order = orders.list(actor).firstOrNull { it.id == entry.orderId }
    val loom = looms.list(actor).firstOrNull { it.id == entry.loomId }
    val worker = parties.list(actor, "WORKER").firstOrNull { it.id == entry.workerId }
    val good = stringResource(Res.string.field_good)
    val rejected = stringResource(Res.string.field_rejected)
    val rework = stringResource(Res.string.field_rework)
    val tone = when (entry.disposition) {
        ProductionResult.REJECTED -> StatusTone.Bad
        ProductionResult.REWORK -> StatusTone.Hold
        else -> StatusTone.Good
    }
    RecordCard(
        reference = "${order?.reference.orEmpty()} · ${loom?.code.orEmpty()}",
        status = when (entry.disposition) {
            ProductionResult.GOOD -> good
            ProductionResult.REJECTED -> rejected
            ProductionResult.REWORK -> rework
            else -> ""
        },
        tone = tone,
        party = "${worker?.name.orEmpty()} · ${entry.workedOn}",
        quantity = entry.quantity,
        unit = when (entry.unit) {
            ProductionUnit.METERS -> stringResource(Res.string.unit_meters)
            ProductionUnit.PIECES -> stringResource(Res.string.unit_pieces)
            else -> ""
        },
        onClick = {},
    )
    entry.comment?.takeIf { it.isNotBlank() }?.let { note -> PageText(note, style = FactoryType.body) }
}

@Composable
private fun OrderGroup(
    title: String,
    orders: List<CustomerOrder>,
    empty: String,
    status: String,
    service: OrderService,
    actor: Actor,
    customers: List<factory.ops.domain.catalog.PartyRecord>,
    onOpen: (String) -> Unit,
) {
    PageText(title, style = FactoryType.section)
    if (orders.isEmpty()) {
        PageText(empty, style = FactoryType.body)
        return
    }
    orders.sortedBy { it.dueOn }.forEach { order ->
        OrderLine(order, status, if (status == stringResource(Res.string.status_completed)) StatusTone.Good else StatusTone.Muted, service, actor, customers, onOpen)
    }
}

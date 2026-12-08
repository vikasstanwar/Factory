package factory.ops.ui.yarn

import factory.ops.ui.components.raisedCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import factory.ops.ui.components.pageScroll
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import factory.ops.ui.AppBackHandler
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.DailyProduction
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.ProductionResult
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.orders.WorkerRateBasis
import factory.ops.domain.orders.YarnReturn
import factory.ops.domain.production.LoomService
import factory.ops.domain.yarn.YarnReceipt
import factory.ops.domain.yarn.YarnService
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.ActionButton
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.SectionCard
import factory.ops.ui.production.AttachedImage
import factory.ops.ui.production.ProductionImageField
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Chip
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.uuid.Uuid
import org.jetbrains.compose.resources.stringResource

@Composable
fun YarnScreen(
    yarn: YarnService,
    parties: PartyService,
    orders: OrderService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var partyId by remember { mutableStateOf("") }
    var orderId by remember { mutableStateOf("") }
    var lot by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var yarnPrice by remember { mutableStateOf("") }
    var yarnType by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf("") }
    var form by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<ByteArray?>(null) }
    var vehicle by remember { mutableStateOf("") }
    var driver by remember { mutableStateOf("") }
    var driverPhone by remember { mutableStateOf("") }
    var key by remember { mutableStateOf(Uuid.random().toString()) }
    var receiving by remember { mutableStateOf(false) }
    SideEffect { onForm(receiving) }
    var openEntry by remember { mutableStateOf<String?>(null) }
    var expandedOrder by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableStateOf(0) }
    val customers = parties.list(actor, "CUSTOMER").filter { it.status == "ACTIVE" }
    AppBackHandler(enabled = receiving || openEntry != null || expandedOrder != null) {
        error = null
        when {
            openEntry != null -> openEntry = null
            expandedOrder != null -> expandedOrder = null
            else -> receiving = false
        }
    }
    var actionBarPx by remember { mutableIntStateOf(0) }
    val actionBar = with(LocalDensity.current) { actionBarPx.toDp() }
    Box(modifier) {
        Column(
            Modifier.fillMaxSize().pageScroll().padding(bottom = actionBar),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!receiving) {
                val receipts = yarn.receipts(actor).let { if (revision < 0) emptyList() else it }
                val balances = orders.yarnByOrder(actor, receipts.mapNotNull { receipt ->
                    receipt.orderId?.let { it to receipt.quantity }
                })
                val used = orders.production(actor).filter { !it.weight.isNullOrBlank() }
                val kg = stringResource(Res.string.unit_kg)
                val knownOrders = orders.list(actor)
                val workers = parties.list(actor, "WORKER")
                val needle = query.trim()
                val openReceipt = receipts.firstOrNull { it.id == openEntry }
                val openProduction = used.firstOrNull { it.id == openEntry }
                if (openReceipt != null) {
                    YarnReceiptDetail(
                        knownOrders,
                        parties,
                        actor,
                        openReceipt,
                        kg,
                        orders.price(openReceipt.quantity, openReceipt.priceAmount).orEmpty(),
                    )
                } else if (openProduction != null) {
                    YarnUseDetail(orders, looms, workers, actor, openProduction, kg)
                } else {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    val shown = balances.filter { balance ->
                        val order = knownOrders.firstOrNull { it.id == balance.orderId }
                        val party = parties.list(actor, "CUSTOMER").firstOrNull { it.id == order?.partyId }?.name.orEmpty()
                        val lots = receipts.filter { it.orderId == balance.orderId }
                        needle.isEmpty() || order?.reference.orEmpty().contains(needle, ignoreCase = true) ||
                            party.contains(needle, ignoreCase = true) || lots.any { it.lot.contains(needle, ignoreCase = true) }
                    }.sortedBy { balance -> knownOrders.firstOrNull { it.id == balance.orderId }?.reference.orEmpty() }
                    if (shown.isEmpty()) {
                        PageText(stringResource(Res.string.empty_yarn_received), style = FactoryType.body)
                    }
                    val partyOf = parties.list(actor, "CUSTOMER")
                    shown.groupBy { balance -> knownOrders.firstOrNull { it.id == balance.orderId }?.partyId.orEmpty() }
                        .entries
                        .sortedBy { (partyId, _) -> partyOf.firstOrNull { it.id == partyId }?.name.orEmpty() }
                        .forEach { (partyId, partyBalances) ->
                        val partyName = partyOf.firstOrNull { it.id == partyId }?.name.orEmpty().ifBlank { partyId }
                        OnSurface {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .raisedCard(),
                        ) {
                            PageText(
                                partyName,
                                Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                style = FactoryType.section,
                            )
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                            YarnTotalsRow(
                                stringResource(Res.string.field_order),
                                stringResource(Res.string.yarn_received),
                                stringResource(Res.string.yarn_used),
                                stringResource(Res.string.yarn_remaining),
                                header = true,
                            )
                            partyBalances.sortedBy { balance ->
                                knownOrders.firstOrNull { it.id == balance.orderId }?.reference.orEmpty()
                            }.forEach { balance ->
                                val order = knownOrders.firstOrNull { it.id == balance.orderId }
                                val lines = yarnLines(receipts, used, orders.yarnReturns(actor, balance.orderId), balance.orderId)
                                val expanded = expandedOrder == balance.orderId
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                                YarnTotalsRow(
                                    order?.reference ?: balance.orderId,
                                    "${balance.received} $kg",
                                    "${balance.used} $kg",
                                    "${balance.remaining} $kg",
                                    onClick = { expandedOrder = if (expanded) null else balance.orderId },
                                )
                                if (expanded) {
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                                    YarnEntryRow(
                                        stringResource(Res.string.yarn_entry),
                                        stringResource(Res.string.field_date),
                                        kg,
                                        stringResource(Res.string.field_thread),
                                        header = true,
                                    )
                                    lines.forEach { line ->
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                                        when (line) {
                                            is YarnLine.Got -> YarnEntryRow(
                                                stringResource(Res.string.yarn_received_mark),
                                                shortDate(line.receipt.receivedOn),
                                                line.receipt.quantity,
                                                threadOf(line.receipt),
                                            ) { openEntry = line.receipt.id }
                                            is YarnLine.Spent -> YarnEntryRow(
                                                stringResource(Res.string.yarn_consumed_mark),
                                                shortDate(line.production.workedOn),
                                                line.production.weight.orEmpty(),
                                                "",
                                            ) { openEntry = line.production.id }
                                            is YarnLine.Returned -> YarnEntryRow(
                                                stringResource(Res.string.yarn_returned_mark),
                                                shortDate(line.entry.returnedOn),
                                                "-${line.entry.quantity}",
                                                stringResource(Res.string.invoice_yarn_returned),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
            if (receiving) SectionCard(stringResource(Res.string.section_yarn)) {
                PartyList(customers, partyId) {
                    if (it != partyId) orderId = ""
                    partyId = it
                    error = null
                }
                if (partyId.isNotBlank()) {
                    val partyOrders = orders.list(actor).filter {
                        it.partyId == partyId && it.status != "CANCELLED" && it.status != "CLOSED" && it.status != "COMPLETED"
                    }
                    OrderList(partyOrders, orderId) { orderId = it; error = null }
                }
                FieldPair(
                    { LabeledField(stringResource(Res.string.field_lot), lot, { lot = it; error = null }) },
                    {
                        LabeledField(
                            "${stringResource(Res.string.field_quantity)} (${stringResource(Res.string.unit_kg)})",
                            quantity,
                            { quantity = it; error = null },
                            keyboard = KeyboardType.Decimal,
                        )
                    },
                )
                FieldPair(
                    {
                        LabeledField(
                            stringResource(Res.string.field_yarn_price),
                            yarnPrice,
                            { yarnPrice = it; error = null },
                            keyboard = KeyboardType.Decimal,
                        )
                    },
                    {
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            PageText(stringResource(Res.string.field_yarn_value), style = FactoryType.meta)
                            PageText(orders.price(quantity, yarnPrice).orEmpty(), style = FactoryType.body)
                        }
                    },
                )
                FieldPair(
                    { LabeledField(stringResource(Res.string.field_yarn_type), yarnType, { yarnType = it; error = null }) },
                    { LabeledField(stringResource(Res.string.field_yarn_count), count, { count = it; error = null }) },
                )
                FieldPair(
                    { YarnColorField(color) { color = it; error = null } },
                    { LabeledField(stringResource(Res.string.field_yarn_quality), quality, { quality = it; error = null }) },
                )
                FieldPair(
                    { LabeledField(stringResource(Res.string.field_yarn_form), form, { form = it; error = null }) },
                )
                ProductionImageField(image) { image = it; error = null }
            }
            if (receiving) SectionCard(stringResource(Res.string.section_delivery)) {
                FieldPair(
                    { LabeledField(stringResource(Res.string.field_vehicle), vehicle, { vehicle = it; error = null }) },
                    { LabeledField(stringResource(Res.string.field_driver), driver, { driver = it; error = null }) },
                )
                FieldPair(
                    { LabeledField(stringResource(Res.string.field_driver_phone), driverPhone, { driverPhone = it; error = null }, keyboard = KeyboardType.Phone) },
                )
            }
            if (receiving && error != null) PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).onGloballyPositioned { actionBarPx = it.size.height },
        ) {
        if (openEntry == null) {
            if (!receiving) {
                ActionButton(stringResource(Res.string.action_receive_yarn), Action) {
                    receiving = true
                    error = null
                }
            } else ActionButton(
            stringResource(Res.string.action_receive),
            Action,
            enabled = partyId.isNotBlank() && orderId.isNotBlank() && lot.isNotBlank() && quantity.isNotBlank() && yarnPrice.isNotBlank(),
        ) {
            when (val result = yarn.receive(actor, partyId, orderId, lot, quantity, key, yarnType, quality, color, count, form, image, vehicle, driver, driverPhone, yarnPrice)) {
                is Outcome.Saved -> {
                    receiving = false
                    lot = ""
                    quantity = ""
                    yarnPrice = ""
                    yarnType = ""
                    count = ""
                    color = ""
                    quality = ""
                    form = ""
                    image = null
                    vehicle = ""
                    driver = ""
                    driverPhone = ""
                    key = Uuid.random().toString()
                    error = null
                    revision += 1
                }
                is Outcome.Refused -> error = result.reason
            }
        }
        }
        }
    }
}

private sealed class YarnLine {
    data class Got(val receipt: YarnReceipt) : YarnLine()
    data class Spent(val production: DailyProduction) : YarnLine()
    data class Returned(val entry: YarnReturn) : YarnLine()
}

private fun yarnLines(
    receipts: List<YarnReceipt>,
    used: List<DailyProduction>,
    returns: List<YarnReturn>,
    orderId: String,
): List<YarnLine> {
    val got = receipts.filter { it.orderId == orderId }.map { YarnLine.Got(it) to it.receivedOn }
    val spent = used.filter { it.orderId == orderId }.map { YarnLine.Spent(it) to it.workedOn }
    val sent = returns.map { YarnLine.Returned(it) to it.returnedOn }
    return (got + spent + sent).sortedByDescending { it.second }.map { it.first }
}

private fun shortDate(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val year = parts[0].toIntOrNull() ?: return iso
    val month = parts[1].toIntOrNull() ?: return iso
    val day = parts[2].toIntOrNull() ?: return iso
    return "$day/$month/${year % 100}"
}

private fun threadOf(receipt: YarnReceipt): String =
    listOfNotNull(receipt.yarnType, receipt.count, receipt.color, receipt.quality, receipt.form)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { receipt.lot }

@Composable
private fun YarnTotalsRow(
    party: String,
    received: String,
    used: String,
    remaining: String,
    header: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val style = if (header) FactoryType.caption else FactoryType.body
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageText(party, Modifier.weight(1.35f), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
        listOf(received, used, remaining).forEach { cell ->
            PageText(cell, Modifier.weight(1f), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun YarnEntryRow(entry: String, date: String, amount: String, thread: String, header: Boolean = false, onOpen: (() -> Unit)? = null) {
    val label = if (header) FactoryType.caption else FactoryType.meta
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onOpen == null) Modifier else Modifier.clickable(onClick = onOpen))
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageText(entry, Modifier.width(32.dp), style = FactoryType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(date, Modifier.width(56.dp), style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(amount, Modifier.width(36.dp), style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(thread, Modifier.weight(1f), style = label, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun YarnFieldTable(rows: List<Pair<String, String>>) {
    OnSurface {
    Column(
        Modifier.fillMaxWidth().raisedCard(),
    ) {
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PageText(label, Modifier.weight(1f), style = FactoryType.meta, maxLines = 2, overflow = TextOverflow.Ellipsis)
                PageText(value, Modifier.weight(1.4f), style = FactoryType.body, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    }
}

@Composable
private fun YarnReceiptDetail(
    orders: List<CustomerOrder>,
    parties: PartyService,
    actor: Actor,
    receipt: YarnReceipt,
    kg: String,
    value: String,
) {
    val order = orders.firstOrNull { it.id == receipt.orderId }
    val party = parties.list(actor, "CUSTOMER").firstOrNull { it.id == receipt.partyId }
    PageText(receipt.lot, style = FactoryType.screenTitle)
    PageText(stringResource(Res.string.section_yarn), style = FactoryType.section)
    val priceLabel = stringResource(Res.string.field_yarn_price)
    val valueLabel = stringResource(Res.string.field_yarn_value)
    YarnFieldTable(
        listOf(
            stringResource(Res.string.field_lot) to receipt.lot,
            stringResource(Res.string.field_order) to (order?.reference ?: receipt.orderId.orEmpty()),
            stringResource(Res.string.field_party) to party?.name.orEmpty(),
            stringResource(Res.string.field_date) to receipt.receivedOn,
            stringResource(Res.string.yarn_received) to "${receipt.quantity} $kg",
            priceLabel to receipt.priceAmount,
            valueLabel to value,
            stringResource(Res.string.field_yarn_type) to receipt.yarnType.orEmpty(),
            stringResource(Res.string.field_yarn_count) to receipt.count.orEmpty(),
            stringResource(Res.string.field_yarn_color) to receipt.color.orEmpty(),
            stringResource(Res.string.field_yarn_quality) to receipt.quality.orEmpty(),
            stringResource(Res.string.field_yarn_form) to receipt.form.orEmpty(),
        ).filter { (label, text) -> (label != priceLabel && label != valueLabel) || text.isNotBlank() },
    )
    PageText(stringResource(Res.string.section_delivery), style = FactoryType.section)
    YarnFieldTable(
        listOf(
            stringResource(Res.string.field_vehicle) to receipt.vehicleNumber.orEmpty(),
            stringResource(Res.string.field_driver) to receipt.driverName.orEmpty(),
            stringResource(Res.string.field_driver_phone) to receipt.driverPhone.orEmpty(),
        ),
    )
    receipt.image?.takeIf { it.isNotEmpty() }?.let { AttachedImage(it) }
}

@Composable
private fun YarnUseDetail(
    orders: OrderService,
    looms: LoomService,
    workers: List<PartyRecord>,
    actor: Actor,
    entry: DailyProduction,
    kg: String,
) {
    val order = orders.list(actor).firstOrNull { it.id == entry.orderId }
    val worker = workers.firstOrNull { it.id == entry.workerId }?.name.orEmpty()
    val loom = looms.list(actor).firstOrNull { it.id == entry.loomId }
    val unit = when (entry.unit) {
        ProductionUnit.METERS -> stringResource(Res.string.unit_meters)
        ProductionUnit.PIECES -> stringResource(Res.string.unit_pieces)
        else -> entry.unit
    }
    val result = when (entry.disposition) {
        ProductionResult.GOOD -> stringResource(Res.string.field_good)
        ProductionResult.REJECTED -> stringResource(Res.string.field_rejected)
        ProductionResult.REWORK -> stringResource(Res.string.field_rework)
        else -> entry.disposition
    }
    val basis = when (entry.rateBasis) {
        WorkerRateBasis.PER_METER -> stringResource(Res.string.basis_per_meter)
        WorkerRateBasis.PER_PIECE -> stringResource(Res.string.basis_per_piece)
        else -> entry.rateBasis
    }
    val grams = if (entry.unit == ProductionUnit.PIECES) {
        stringResource(Res.string.grams_per_piece)
    } else {
        stringResource(Res.string.grams_per_meter)
    }
    PageText(stringResource(Res.string.yarn_used), style = FactoryType.screenTitle)
    YarnFieldTable(
        listOf(
            stringResource(Res.string.field_date) to entry.workedOn,
            stringResource(Res.string.field_order) to (order?.reference ?: entry.orderId),
            stringResource(Res.string.role_worker) to worker,
            stringResource(Res.string.field_loom_number) to loom?.code.orEmpty(),
            stringResource(Res.string.field_quantity) to "${entry.quantity} $unit",
            stringResource(Res.string.field_result) to result,
            stringResource(Res.string.yarn_used) to "${entry.weight.orEmpty()} $kg",
            grams to entry.gramsPerUnit.orEmpty(),
            stringResource(Res.string.field_rate_amount) to listOf(entry.rateAmount, basis).filter { it.isNotBlank() }.joinToString(" "),
            stringResource(Res.string.field_payable) to orders.payable(entry).orEmpty(),
        ) + listOfNotNull(entry.comment?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.field_comment) to it }),
    )
    entry.image?.takeIf { it.isNotEmpty() }?.let { AttachedImage(it) }
}

@Composable
internal fun PartyList(parties: List<PartyRecord>, selectedId: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = parties.firstOrNull { it.id == selectedId }
    PageText(stringResource(Res.string.link_parties), style = FactoryType.meta)
    if (parties.isEmpty()) {
        PageText(stringResource(Res.string.empty_parties), style = FactoryType.body)
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .clickable { open = !open }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageText(
            selected?.name ?: stringResource(Res.string.choose_party),
            style = FactoryType.body.copy(color = if (selected == null) InkMuted else Ink),
        )
    }
    if (open) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Line, RoundedCornerShape(8.dp)),
        ) {
            parties.forEach { party ->
                val chosen = party.id == selectedId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(if (chosen) Chip else SurfaceWhite)
                        .clickable {
                            onSelect(party.id)
                            open = false
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageText(party.name, style = FactoryType.body.copy(color = if (chosen) Action else Ink))
                    if (!party.phone.isNullOrBlank()) PageText(party.phone.orEmpty(), style = FactoryType.meta)
                }
            }
        }
    }
}

@Composable
private fun OrderList(orders: List<CustomerOrder>, selectedId: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = orders.firstOrNull { it.id == selectedId }
    PageText(stringResource(Res.string.field_order), style = FactoryType.meta)
    if (orders.isEmpty()) {
        PageText(stringResource(Res.string.empty_party_orders), style = FactoryType.body)
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .clickable { open = !open }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageText(
            selected?.reference ?: stringResource(Res.string.choose_order),
            style = FactoryType.body.copy(color = if (selected == null) InkMuted else Ink),
        )
        if (selected != null) PageText(selected.dueOn, style = FactoryType.meta)
    }
    if (open) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Line, RoundedCornerShape(8.dp)),
        ) {
            orders.forEach { order ->
                val chosen = order.id == selectedId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(if (chosen) Chip else SurfaceWhite)
                        .clickable {
                            onSelect(order.id)
                            open = false
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageText(order.reference, style = FactoryType.body.copy(color = if (chosen) Action else Ink))
                    PageText(order.dueOn, style = FactoryType.meta)
                }
            }
        }
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun YarnColorField(value: String, onValueChange: (String) -> Unit) {
    var colors by remember { mutableStateOf<List<YarnColor>>(emptyList()) }
    LaunchedEffect(Unit) {
        colors = parseYarnColors(Res.readBytes("files/yarn-colors.yaml").decodeToString())
    }
    val needle = value.trim()
    val matches = if (needle.isEmpty()) {
        emptyList()
    } else {
        colors.filter { color ->
            !color.label.equals(needle, ignoreCase = true) &&
                (color.label.contains(needle, ignoreCase = true) ||
                    color.primary.contains(needle, ignoreCase = true) ||
                    color.name.contains(needle, ignoreCase = true))
        }
    }
    val suggestions = remember { BringIntoViewRequester() }
    LaunchedEffect(matches) {
        if (matches.isNotEmpty()) suggestions.bringIntoView()
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LabeledField(stringResource(Res.string.field_yarn_color), value, onValueChange)
        if (matches.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 192.dp)
                    .bringIntoViewRequester(suggestions)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Line, RoundedCornerShape(8.dp)),
            ) {
                matches.forEach { color ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(SurfaceWhite)
                            .clickable { onValueChange(color.label) }
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(swatch(color.hex))
                                .border(1.dp, Line, RoundedCornerShape(4.dp)),
                        )
                        PageText(color.label, style = FactoryType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun swatch(hex: String): Color {
    val rgb = hex.removePrefix("#").toLongOrNull(16) ?: return Color.Transparent
    return Color(0xFF000000 or rgb)
}

@Composable
private fun FieldPair(left: @Composable () -> Unit, right: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.weight(1f)) { right() }
    }
}

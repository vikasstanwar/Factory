package factory.ops.ui.dispatch

import factory.ops.ui.components.raisedCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import factory.ops.ui.components.pageScroll
import androidx.compose.material3.AlertDialog
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.DeliveryKind
import factory.ops.domain.orders.DeliveryStatus
import factory.ops.domain.orders.DispatchItem
import factory.ops.domain.orders.DispatchNote
import factory.ops.domain.orders.OrderService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.FilterChips
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.PillButton
import factory.ops.ui.components.ActionButton
import factory.ops.ui.components.SearchField
import factory.ops.ui.production.ProductionImageField
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Good
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

private data class DeliveryItem(
    val key: Int,
    val orderId: String = "",
    val kind: String = "",
    val quantity: String = "",
    val weight: String = "",
)

@Composable
fun DispatchScreen(
    orders: OrderService,
    parties: PartyService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
) {
    var creating by remember { mutableStateOf(false) }
    SideEffect { onForm(creating) }
    var revision by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var partyId by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(listOf(DeliveryItem(0))) }
    var nextKey by remember { mutableIntStateOf(1) }
    var pendingRemove by remember { mutableStateOf<Int?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }
    var closeStatus by remember { mutableStateOf("") }
    var closeName by remember { mutableStateOf("") }
    var closeComment by remember { mutableStateOf("") }
    var closeImage by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    AppBackHandler(enabled = creating || openId != null) {
        if (creating) creating = false else openId = null
        error = null
    }
    val customers = parties.list(actor, "CUSTOMER").filter { it.status == "ACTIVE" }
    val known = orders.list(actor).let { if (revision < 0) emptyList() else it }
    var actionBarPx by remember { mutableIntStateOf(0) }
    val actionBar = with(LocalDensity.current) { actionBarPx.toDp() }
    Box(modifier) {
        Column(
            Modifier.fillMaxSize().pageScroll().padding(bottom = actionBar),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (creating) {
                ChoiceMenu(
                    label = stringResource(Res.string.yarn_party),
                    placeholder = stringResource(Res.string.choose_party),
                    open = false,
                    onOpen = {},
                    options = customers.map { it.id to it.name },
                    selectedId = partyId,
                    onSelect = {
                        if (it != partyId) {
                            items = listOf(DeliveryItem(nextKey))
                            nextKey += 1
                        }
                        partyId = it
                        error = null
                    },
                    holdOpen = true,
                )
                val partyOrders = known.filter { it.partyId == partyId && it.status != "CANCELLED" }
                val productLabel = stringResource(Res.string.delivery_product)
                val yarnLabel = stringResource(Res.string.delivery_yarn)
                val kg = stringResource(Res.string.unit_kg)
                if (partyId.isNotBlank()) {
                    items.forEachIndexed { index, item ->
                        key(item.key) {
                            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                            DeliveryItemFields(
                                orders = orders,
                                actor = actor,
                                partyOrders = partyOrders,
                                item = item,
                                productLabel = productLabel,
                                yarnLabel = yarnLabel,
                                kg = kg,
                                onChange = { updated ->
                                    items = items.map { if (it.key == item.key) updated else it }
                                    error = null
                                },
                            )
                            Row(
                                Modifier.fillMaxWidth().padding(top = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (items.size > 1) {
                                    PillButton(stringResource(Res.string.action_remove_item), Bad) { pendingRemove = item.key }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                PillButton(stringResource(Res.string.action_add_item), Action) {
                                    val at = items.indexOfFirst { it.key == item.key }
                                    items = items.toMutableList().apply { add(at + 1, DeliveryItem(nextKey)) }
                                    nextKey += 1
                                }
                            }
                        }
                    }
                }
                if (error != null) PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
                pendingRemove?.let { key ->
                    AlertDialog(
                        onDismissRequest = { pendingRemove = null },
                        containerColor = SurfaceWhite,
                        title = { PageText(stringResource(Res.string.confirm_remove_item), style = FactoryType.section) },
                        confirmButton = {
                            PillButton(stringResource(Res.string.action_remove_mapping), Bad) {
                                items = items.filter { it.key != key }
                                pendingRemove = null
                            }
                        },
                        dismissButton = {
                            PillButton(stringResource(Res.string.action_no), InkMuted) { pendingRemove = null }
                        },
                    )
                }
            } else {
                SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                val notes = orders.dispatchNotes(actor).let { if (revision < 0) emptyList() else it }
                val needle = query.trim()
                val shown = notes.filter { note ->
                    val party = customers.firstOrNull { it.id == note.partyId }?.name.orEmpty()
                    needle.isEmpty() ||
                        note.reference.contains(needle, ignoreCase = true) ||
                        party.contains(needle, ignoreCase = true) ||
                        note.lines.any { it.orderReference.contains(needle, ignoreCase = true) }
                }
                if (shown.isEmpty()) {
                    PageText(stringResource(Res.string.empty_shipments), style = FactoryType.body)
                }
                val units = known.associate { order -> order.id to orders.line(actor, order.id)?.unit.orEmpty() }
                val kg = stringResource(Res.string.unit_kg)
                val inProcess = stringResource(Res.string.status_in_process)
                val statuses = listOf(
                    DeliveryStatus.DONE to stringResource(Res.string.status_done),
                    DeliveryStatus.PARTIAL to stringResource(Res.string.status_partial),
                    DeliveryStatus.RETURNED to stringResource(Res.string.status_returned),
                )
                shown.groupBy { it.partyId }
                    .entries
                    .sortedBy { (id, _) -> customers.firstOrNull { it.id == id }?.name.orEmpty() }
                    .forEach { (id, rows) ->
                        PartyDeliveries(
                            customers.firstOrNull { it.id == id }?.name.orEmpty().ifBlank { id },
                            rows.sortedBy { it.reference.removePrefix("D-").toIntOrNull() ?: Int.MAX_VALUE },
                            product = stringResource(Res.string.delivery_product),
                            yarn = stringResource(Res.string.delivery_yarn),
                            amount = { item -> amountOf(item, units[item.orderId].orEmpty(), kg) },
                            statusLabel = { statusText(it, statuses, inProcess) },
                            openId = openId,
                            statuses = statuses,
                            selectedStatus = closeStatus,
                            name = closeName,
                            comment = closeComment,
                            image = closeImage,
                            onName = { closeName = it; error = null },
                            onComment = { closeComment = it; error = null },
                            onImage = { closeImage = it; error = null },
                            onStatus = { closeStatus = it; error = null },
                            onOpen = { note ->
                                if (openId == note.id) {
                                    openId = null
                                } else {
                                    openId = note.id
                                    closeStatus = if (note.status == DeliveryStatus.IN_PROCESS) "" else note.status
                                    closeName = note.receiverName
                                    closeComment = note.comment
                                    closeImage = note.evidence
                                }
                                error = null
                            },
                            onSave = { note ->
                                when (val result = orders.updateDispatch(actor, note.id, closeStatus, closeName, closeComment, closeImage)) {
                                    is Outcome.Saved -> {
                                        openId = null
                                        error = null
                                        revision += 1
                                    }
                                    is Outcome.Refused -> error = result.reason
                                }
                            },
                        )
                    }
                if (error != null && !creating) PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        Box(
            Modifier
                .align(if (creating) Alignment.BottomCenter else Alignment.BottomEnd)
                .fillMaxWidth()
                .onGloballyPositioned { actionBarPx = it.size.height },
            contentAlignment = if (creating) Alignment.Center else Alignment.CenterEnd,
        ) {
        if (creating) {
            val drafts = deliveryDrafts(orders, actor, known.filter { it.partyId == partyId && it.status != "CANCELLED" }, items)
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                PillButton(stringResource(Res.string.action_save), Action, enabled = drafts != null) {
                    when (val result = orders.recordDeliveries(actor, drafts.orEmpty())) {
                        is Outcome.Saved -> {
                            creating = false
                            items = listOf(DeliveryItem(nextKey))
                            nextKey += 1
                            error = null
                            revision += 1
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                }
            }
        } else {
            ActionButton(stringResource(Res.string.action_deliver), Action) {
                creating = true
                openId = null
                error = null
            }
        }
        }
    }
}

private fun statusText(status: String, choices: List<Pair<String, String>>, inProcess: String): String =
    choices.firstOrNull { it.first == status }?.second ?: inProcess

private fun statusColor(status: String) = when (status) {
    DeliveryStatus.DONE -> Good
    DeliveryStatus.PARTIAL, DeliveryStatus.IN_PROCESS -> Hold
    else -> InkMuted
}

private fun amountOf(line: DispatchItem, unit: String, kg: String): String = when (line.kind) {
    DeliveryKind.YARN -> "${line.quantity} $kg"
    else -> listOf("${line.quantity} $unit".trim(), line.weight.takeIf { it.isNotBlank() }?.let { "$it $kg" }).filterNotNull().joinToString(" · ")
}

@Composable
private fun PartyDeliveries(
    party: String,
    rows: List<DispatchNote>,
    product: String,
    yarn: String,
    amount: (DispatchItem) -> String,
    statusLabel: (String) -> String,
    openId: String?,
    statuses: List<Pair<String, String>>,
    selectedStatus: String,
    name: String,
    comment: String,
    image: ByteArray?,
    onName: (String) -> Unit,
    onComment: (String) -> Unit,
    onImage: (ByteArray?) -> Unit,
    onStatus: (String) -> Unit,
    onOpen: (DispatchNote) -> Unit,
    onSave: (DispatchNote) -> Unit,
) {
    OnSurface {
    Column(
        Modifier.fillMaxWidth().raisedCard(),
    ) {
        PageText(party, Modifier.padding(horizontal = 12.dp, vertical = 12.dp), style = FactoryType.section)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        DispatchItemRow(
            stringResource(Res.string.column_dispatch),
            stringResource(Res.string.field_order),
            stringResource(Res.string.action_deliver),
            stringResource(Res.string.column_qty),
            header = true,
        )
        rows.forEach { note ->
            val lines = note.lines.ifEmpty { listOf(DispatchItem("", "", "", "", "")) }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            lines.forEachIndexed { lineIndex, item ->
                DispatchItemRow(
                    id = if (lineIndex == 0) note.reference else "",
                    order = item.orderReference,
                    what = if (item.kind == DeliveryKind.YARN) yarn else if (item.kind == DeliveryKind.PRODUCT) product else "",
                    quantity = if (item.orderId.isBlank()) "" else amount(item),
                    status = if (lineIndex == 0) statusLabel(note.status) else "",
                    statusColor = statusColor(note.status),
                    receiver = if (lineIndex == 0) note.receiverName else "",
                    onClick = { onOpen(note) },
                )
            }
            if (openId == note.id) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChips(
                        statuses.map { it.second },
                        statuses.firstOrNull { it.first == selectedStatus }?.second.orEmpty(),
                    ) { label ->
                        onStatus(statuses.first { it.second == label }.first)
                    }
                    LabeledField(stringResource(Res.string.field_received_by), name, onName)
                    LabeledField(stringResource(Res.string.field_comment), comment, onComment)
                    ProductionImageField(image, onImage)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        PillButton(stringResource(Res.string.action_save), Action, enabled = name.isNotBlank() && selectedStatus.isNotBlank()) {
                            onSave(note)
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun DispatchItemRow(
    id: String,
    order: String,
    what: String,
    quantity: String,
    header: Boolean = false,
    status: String = "",
    statusColor: androidx.compose.ui.graphics.Color = InkMuted,
    receiver: String = "",
    onClick: (() -> Unit)? = null,
) {
    val label = if (header) FactoryType.caption else FactoryType.body
    val detail = if (header) FactoryType.caption else FactoryType.meta
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(0.9f)) {
            PageText(id, style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            if (!header && receiver.isNotBlank()) {
                PageText(receiver, style = FactoryType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
            if (!header && status.isNotBlank()) {
                PageText(status, style = FactoryType.caption.copy(color = statusColor), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        PageText(order, Modifier.weight(0.8f), style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(what, Modifier.weight(1.1f), style = detail, maxLines = 2, overflow = TextOverflow.Ellipsis)
        PageText(quantity, Modifier.weight(1.1f), style = detail, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DeliveryItemFields(
    orders: OrderService,
    actor: Actor,
    partyOrders: List<CustomerOrder>,
    item: DeliveryItem,
    productLabel: String,
    yarnLabel: String,
    kg: String,
    onChange: (DeliveryItem) -> Unit,
) {
    OrderMenu(partyOrders, item.orderId) { picked ->
        onChange(if (picked == item.orderId) item else item.copy(orderId = picked, kind = "", quantity = "", weight = ""))
    }
    val selected = partyOrders.firstOrNull { it.id == item.orderId } ?: return
    val onHand = orders.yarnOnHand(actor, selected.id).orEmpty()
    val yarnReady = onHand.isNotBlank() && onHand != "0" && !onHand.startsWith("-")
    val options = listOfNotNull(
        DeliveryKind.PRODUCT to productLabel,
        if (yarnReady) DeliveryKind.YARN to yarnLabel else null,
    )
    val chosen = if (options.size == 1) options.first().first else item.kind
    if (options.isEmpty()) {
        PageText(stringResource(Res.string.nothing_to_deliver), style = FactoryType.body)
    } else if (options.size > 1) {
        ChoiceMenu(
            label = stringResource(Res.string.action_deliver),
            placeholder = stringResource(Res.string.choose_delivery),
            open = false,
            onOpen = {},
            options = options,
            selectedId = item.kind,
            onSelect = { onChange(item.copy(kind = it)) },
            holdOpen = true,
        )
    }
    if (yarnReady) {
        PageText("${stringResource(Res.string.yarn_on_hand)} $onHand $kg", style = FactoryType.meta)
    }
    if (chosen == DeliveryKind.PRODUCT) {
        val remaining = orders.completion(actor, selected.id)?.let { check ->
            val left = orders.amountDifference(check.ordered, check.delivered)
            if (left.startsWith("-") || left == "0") null else "$left ${check.unit}"
        }
        if (remaining != null) PageText("${stringResource(Res.string.still_to_deliver)} $remaining", style = FactoryType.meta)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) {
                LabeledField(stringResource(Res.string.field_quantity), item.quantity, { onChange(item.copy(quantity = it)) }, keyboard = KeyboardType.Decimal)
            }
            Box(Modifier.weight(1f)) {
                LabeledField(stringResource(Res.string.field_weight), item.weight, { onChange(item.copy(weight = it)) }, keyboard = KeyboardType.Decimal)
            }
        }
    } else if (chosen == DeliveryKind.YARN) {
        LabeledField(
            "${stringResource(Res.string.field_quantity)} ($kg)",
            item.quantity,
            { onChange(item.copy(quantity = it)) },
            keyboard = KeyboardType.Decimal,
        )
    }
}

private fun deliveryDrafts(
    orders: OrderService,
    actor: Actor,
    partyOrders: List<CustomerOrder>,
    items: List<DeliveryItem>,
): List<factory.ops.domain.orders.DeliveryDraft>? {
    if (items.isEmpty()) return null
    return items.map { item ->
        val order = partyOrders.firstOrNull { it.id == item.orderId } ?: return null
        val onHand = orders.yarnOnHand(actor, order.id).orEmpty()
        val yarnReady = onHand.isNotBlank() && onHand != "0" && !onHand.startsWith("-")
        val options = listOfNotNull(
            DeliveryKind.PRODUCT,
            if (yarnReady) DeliveryKind.YARN else null,
        )
        val chosen = if (options.size == 1) options.first() else item.kind
        if (chosen.isBlank() || chosen !in options || item.quantity.isBlank()) return null
        if (chosen == DeliveryKind.PRODUCT && item.weight.isBlank()) return null
        factory.ops.domain.orders.DeliveryDraft(
            order.id,
            chosen,
            item.quantity,
            if (chosen == DeliveryKind.PRODUCT) item.weight else "",
        )
    }
}

@Composable
private fun OrderMenu(orders: List<CustomerOrder>, selectedId: String, onSelect: (String) -> Unit) {
    ChoiceMenu(
        label = stringResource(Res.string.field_order),
        placeholder = if (orders.isEmpty()) stringResource(Res.string.empty_party_orders) else stringResource(Res.string.choose_order),
        open = false,
        onOpen = {},
        options = orders.map { it.id to it.reference },
        selectedId = selectedId,
        onSelect = onSelect,
        holdOpen = true,
    )
}

@Composable
private fun ChoiceMenu(
    label: String,
    placeholder: String,
    open: Boolean,
    onOpen: () -> Unit,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    holdOpen: Boolean = false,
) {
    var shown by remember(label, selectedId) { mutableStateOf(open) }
    val expanded = if (holdOpen) shown else open
    val selected = options.firstOrNull { it.first == selectedId }?.second
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PageText(label, style = FactoryType.meta)
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceWhite)
                .border(1.dp, Line, RoundedCornerShape(8.dp))
                .clickable {
                    if (options.isEmpty()) return@clickable
                    if (holdOpen) shown = !shown else onOpen()
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageText(selected ?: placeholder, style = FactoryType.body.copy(color = if (selected == null) InkMuted else Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (expanded) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, Line, RoundedCornerShape(8.dp)),
            ) {
                options.forEach { (id, name) ->
                    PageText(
                        name,
                        style = FactoryType.body.copy(color = if (id == selectedId) Action else Ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                onSelect(id)
                                if (holdOpen) shown = false
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

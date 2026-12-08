package factory.ops.ui.orders

import factory.ops.ui.components.raisedCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import factory.ops.ui.components.pageScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.PartyRecord
import factory.ops.domain.orders.CustomerOrder
import factory.ops.domain.orders.DeliveryKind
import factory.ops.domain.orders.OrderCompletion
import factory.ops.domain.orders.OrderDraft
import factory.ops.domain.orders.OrderKind
import factory.ops.domain.orders.OrderRateBasis
import factory.ops.domain.orders.OrderUnit
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.OrderStep
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.orders.StaffMember
import factory.ops.domain.orders.WeavingJob
import factory.ops.domain.orders.WorkerRateBasis
import factory.ops.domain.production.LoomService
import factory.ops.domain.yarn.YarnService
import factory.ops.ui.yarn.PartyList
import factory.ops.ui.AppBackHandler
import factory.ops.ui.production.AttachedImage
import factory.ops.ui.production.ProductionImageField
import factory.ops.ui.admin.ChoiceCard
import factory.ops.ui.admin.DateRangeFields
import factory.ops.ui.components.DropdownField
import factory.ops.ui.components.OptionMenu
import factory.ops.ui.components.FilterChips
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.ActionButton
import factory.ops.ui.components.PillButton
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.Chip
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Good
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

enum class OrderMode { Operate, Sample }

@Composable
fun OrdersScreen(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    yarn: YarnService,
    actor: Actor,
    mode: OrderMode,
    modifier: Modifier = Modifier,
    onForm: (Boolean) -> Unit = {},
    showRates: Boolean = true,
    showWorkerPay: Boolean = false,
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var partyId by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var orderedOn by remember { mutableStateOf("") }
    var dueOn by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var productImage by remember { mutableStateOf<ByteArray?>(null) }
    var quantity by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var rateBasis by remember { mutableStateOf("") }
    var orderRate by remember { mutableStateOf("") }
    var orderKind by remember { mutableStateOf("") }
    var allowedVariance by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<String?>(null) }
    var specVersion by remember { mutableStateOf("") }
    var sampleRequired by remember { mutableStateOf(false) }
    var evidence by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    val today = orders.today(actor)
    var pairs by remember { mutableStateOf(listOf(freshMapping(today))) }
    var rateAmount by remember { mutableStateOf("") }
    var rateBasisCard by remember { mutableStateOf("") }
    var effectiveOn by remember { mutableStateOf("") }
    var masterId by remember { mutableStateOf("") }
    var inspectorId by remember { mutableStateOf("") }
    var good by remember { mutableStateOf("") }
    var rejected by remember { mutableStateOf("") }
    var rework by remember { mutableStateOf("") }
    var outputUnit by remember { mutableStateOf("") }
    var inspected by remember { mutableStateOf("") }
    var accepted by remember { mutableStateOf("") }
    var held by remember { mutableStateOf("") }
    var inspectionRejected by remember { mutableStateOf("") }
    var inspectionRework by remember { mutableStateOf("") }
    var released by remember { mutableStateOf("") }
    var shipQuantity by remember { mutableStateOf("") }
    var closeReason by remember { mutableStateOf("") }
    var completeRemark by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableStateOf(0) }
    var addingLoom by remember { mutableStateOf(false) }
    SideEffect { onForm(editing || addingLoom) }
    var invoicing by remember { mutableStateOf(false) }
    var deliverOpen by remember(selectedId) { mutableStateOf(false) }
    var holding by remember(selectedId) { mutableStateOf(false) }
    var resuming by remember(selectedId) { mutableStateOf(false) }
    val sampleLabel = stringResource(Res.string.order_sample_required)
    val reuseLabel = stringResource(Res.string.order_reuse_spec)
    AppBackHandler(enabled = editing || selectedId != null) {
        error = null
        when {
            invoicing -> invoicing = false
            resuming -> resuming = false
            holding -> holding = false
            deliverOpen -> deliverOpen = false
            addingLoom -> addingLoom = false
            editing -> editing = false
            else -> selectedId = null
        }
    }
    val customers = parties.list(actor, "CUSTOMER").filter { it.status == "ACTIVE" }
    val all = orders.list(actor).filter { mode == OrderMode.Operate || it.status == "SAMPLE_PENDING" }
        .let { if (revision < 0) emptyList() else it }
    val needle = query.trim()
    val knownParties = parties.list(actor, "CUSTOMER")
    val rows = all.filter { order ->
        val party = knownParties.firstOrNull { it.id == order.partyId }?.name.orEmpty()
        val productName = orders.line(actor, order.id)?.product.orEmpty()
        needle.isEmpty() || order.reference.contains(needle, ignoreCase = true) ||
            party.contains(needle, ignoreCase = true) || productName.contains(needle, ignoreCase = true)
    }
    val selected = all.firstOrNull { it.id == selectedId }
    if (invoicing && selected != null) {
        InvoiceScreen(orders, yarn, parties, actor, selected.id, modifier)
        return
    }
    var actionBarPx by remember { mutableIntStateOf(0) }
    val actionBar = with(LocalDensity.current) { actionBarPx.toDp() }
    Box(modifier) {
        Column(
            Modifier.fillMaxSize().pageScroll().padding(bottom = actionBar),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                editing -> {
                    PartyList(customers, partyId) { partyId = it; error = null }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.weight(1f)) {
                            DropdownField(
                                label = stringResource(Res.string.field_order_type),
                                open = menu == "kind",
                                onOpen = { menu = if (menu == "kind") null else "kind" },
                                placeholder = stringResource(Res.string.choose_order_type),
                                empty = stringResource(Res.string.choose_order_type),
                                options = listOf(
                                    OrderKind.PURCHASE to stringResource(Res.string.order_purchase),
                                    OrderKind.JOB_WORK to stringResource(Res.string.order_job_work),
                                ),
                                selectedId = orderKind,
                                onSelect = { orderKind = it; error = null },
                            )
                        }
                        if (orderKind == OrderKind.JOB_WORK) {
                            Box(Modifier.weight(1f)) {
                                LabeledField(
                                    stringResource(Res.string.field_allowance),
                                    allowedVariance,
                                    { allowedVariance = it; error = null },
                                    keyboard = KeyboardType.Decimal,
                                )
                            }
                        }
                    }
                    LabeledField(stringResource(Res.string.field_reference), reference, { reference = it; error = null })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            LabeledField(stringResource(Res.string.field_order_date), orderedOn, { orderedOn = it; error = null }, placeholder = stringResource(Res.string.date_hint))
                        }
                        Box(Modifier.weight(1f)) {
                            LabeledField(stringResource(Res.string.field_due_date), dueOn, { dueOn = it; error = null }, placeholder = stringResource(Res.string.date_hint))
                        }
                    }
                    LabeledField(stringResource(Res.string.field_product), product, { product = it; error = null })
                    ProductionImageField(productImage) { productImage = it; error = null }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.weight(1f)) {
                            LabeledField(stringResource(Res.string.field_quantity), quantity, { quantity = it; error = null }, keyboard = KeyboardType.Decimal)
                        }
                        Box(Modifier.weight(1f)) {
                            DropdownField(
                                label = stringResource(Res.string.field_unit),
                                open = menu == "unit",
                                onOpen = { menu = if (menu == "unit") null else "unit" },
                                placeholder = stringResource(Res.string.choose_unit),
                                empty = stringResource(Res.string.choose_unit),
                                options = listOf(
                                    OrderUnit.METERS to stringResource(Res.string.unit_meters),
                                    OrderUnit.FEET to stringResource(Res.string.unit_feet),
                                    OrderUnit.PIECES to stringResource(Res.string.unit_piece),
                                ),
                                selectedId = unit,
                                onSelect = { chosen ->
                                    unit = chosen
                                    rateBasis = when {
                                        chosen == OrderUnit.PIECES -> WorkerRateBasis.PER_PIECE
                                        OrderRateBasis.options(chosen).contains(rateBasis) -> rateBasis
                                        else -> ""
                                    }
                                    error = null
                                },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.weight(1f)) {
                            LabeledField(stringResource(Res.string.field_order_rate), orderRate, { orderRate = it; error = null }, keyboard = KeyboardType.Decimal)
                        }
                        Box(Modifier.weight(1f)) {
                            val basisOptions = when (unit) {
                                OrderUnit.METERS -> listOf(
                                    WorkerRateBasis.PER_METER to stringResource(Res.string.basis_per_meter),
                                    OrderRateBasis.PER_SQUARE_METER to stringResource(Res.string.basis_per_square_meter),
                                )
                                OrderUnit.FEET -> listOf(
                                    OrderRateBasis.PER_FOOT to stringResource(Res.string.basis_per_foot),
                                    OrderRateBasis.PER_SQUARE_FOOT to stringResource(Res.string.basis_per_square_foot),
                                )
                                OrderUnit.PIECES -> listOf(WorkerRateBasis.PER_PIECE to stringResource(Res.string.basis_per_piece))
                                else -> emptyList()
                            }
                            DropdownField(
                                label = stringResource(Res.string.field_rate_basis),
                                open = menu == "basis",
                                onOpen = { menu = if (menu == "basis") null else "basis" },
                                placeholder = stringResource(Res.string.choose_rate_basis),
                                empty = stringResource(Res.string.empty_rate_basis),
                                options = basisOptions,
                                selectedId = rateBasis,
                                onSelect = { rateBasis = it; error = null },
                            )
                        }
                    }
                    LabeledField(stringResource(Res.string.field_spec), specVersion, { specVersion = it; error = null })
                    FilterChips(
                        labels = listOf(reuseLabel, sampleLabel),
                        selected = if (sampleRequired) sampleLabel else reuseLabel,
                        onSelect = { sampleRequired = it == sampleLabel; error = null },
                    )
                }
                selected != null -> {
                    val storedStep = orders.nextStep(actor, selected.id).let { if (revision < 0) null else it }
                    val step = if (addingLoom) OrderStep.ASSIGN_JOB else storedStep
                    val orderStage = orders.stage(selected, orders.jobs(actor, selected.id))
                    val canAddLoom = canMapLooms(actor) && mappingOpen(orderStage)
                    OrderDetail(
                        orders = orders,
                        parties = parties,
                        looms = looms,
                        actor = actor,
                        orderId = selected.id,
                        mode = mode,
                        evidence = evidence,
                        feedback = feedback,
                        revision = revision,
                        onEvidence = { evidence = it; error = null },
                        onFeedback = { feedback = it; error = null },
                        onChanged = { revision += 1 },
                        onError = { error = it },
                        showAddLoom = canAddLoom && !addingLoom,
                        onAddLoom = { addingLoom = true; pairs = listOf(freshMapping(today)); error = null },
                        showRates = showRates,
                        showWorkerPay = showWorkerPay,
                    )
                    NextFields(
                        step = step,
                        looms = looms.list(actor).filter { it.status == "AVAILABLE" },
                        taken = orders.assignments(actor),
                        workers = parties.list(actor, "WORKER").filter { it.status == "ACTIVE" },
                        masters = orders.staff(actor, "WEAVING_MASTER"),
                        inspectors = orders.staff(actor, "QUALITY_INSPECTOR"),
                        pairs = pairs,
                        rateAmount = rateAmount,
                        rateBasis = rateBasisCard,
                        effectiveOn = effectiveOn,
                        masterId = masterId,
                        inspectorId = inspectorId,
                        good = good,
                        rejected = rejected,
                        rework = rework,
                        outputUnit = outputUnit,
                        inspected = inspected,
                        accepted = accepted,
                        held = held,
                        inspectionRejected = inspectionRejected,
                        inspectionRework = inspectionRework,
                        released = released,
                        shipQuantity = shipQuantity,
                        closeReason = closeReason,
                        completion = orders.completion(actor, selected.id),
                        completeRemark = completeRemark,
                        onPair = { index, mapping ->
                            pairs = pairs.mapIndexed { at, pair -> if (at == index) mapping else pair }
                            error = null
                        },
                        onAddPair = { pairs = pairs + freshMapping(today); error = null },
                        onRemovePair = { index ->
                            pairs = pairs.filterIndexed { at, _ -> at != index }.ifEmpty { listOf(freshMapping(today)) }
                            error = null
                        },
                        onRate = { rateAmount = it; error = null },
                        onBasis = { rateBasisCard = it; error = null },
                        onEffective = { effectiveOn = it; error = null },
                        onMaster = { masterId = it; error = null },
                        onInspector = { inspectorId = it; error = null },
                        onGood = { good = it; error = null },
                        onRejected = { rejected = it; error = null },
                        onRework = { rework = it; error = null },
                        onOutputUnit = { outputUnit = it; error = null },
                        onInspected = { inspected = it; error = null },
                        onAccepted = { accepted = it; error = null },
                        onHeld = { held = it; error = null },
                        onInspectionRejected = { inspectionRejected = it; error = null },
                        onInspectionRework = { inspectionRework = it; error = null },
                        onReleased = { released = it; error = null },
                        onShip = { shipQuantity = it; error = null },
                        onReason = { closeReason = it; error = null },
                        onRemark = { completeRemark = it; error = null },
                        showRates = showRates,
                    )
                }
                else -> {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    val openOrder = { id: String ->
                        selectedId = id
                        addingLoom = false
                        invoicing = false
                        error = null
                    }
                    if (mode == OrderMode.Sample) {
                        if (rows.isEmpty()) PageText(stringResource(Res.string.empty_orders), style = FactoryType.body)
                        PartyOrders(rows, orders, parties, actor, openOrder)
                    } else {
                        val open = rows.filter { orders.stage(it, orders.jobs(actor, it.id)) != "COMPLETED" && it.status != "CANCELLED" }
                        val closed = rows.filter { orders.stage(it, orders.jobs(actor, it.id)) == "COMPLETED" }
                        PageText(stringResource(Res.string.open_orders), style = FactoryType.section.copy(color = Action))
                        if (open.isEmpty()) PageText(stringResource(Res.string.empty_open_orders), style = FactoryType.body)
                        PartyOrders(open, orders, parties, actor, openOrder)
                        PageText(stringResource(Res.string.closed_orders), style = FactoryType.section)
                        if (closed.isEmpty()) PageText(stringResource(Res.string.empty_closed_orders), style = FactoryType.body)
                        PartyOrders(closed, orders, parties, actor, openOrder)
                    }
                }
            }
            if (error != null) {
                PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onGloballyPositioned { actionBarPx = it.size.height },
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        val canSave = partyId.isNotBlank() && orderKind.isNotBlank() && reference.isNotBlank() && product.isNotBlank() &&
            quantity.isNotBlank() && unit.isNotBlank() && rateBasis.isNotBlank() &&
            (orderKind != OrderKind.JOB_WORK || allowedVariance.isNotBlank())
        val step = selected?.let { orders.nextStep(actor, it.id) }.let { if (addingLoom) OrderStep.ASSIGN_JOB else it }
        val primary = when {
            editing -> stringResource(Res.string.action_save)
            selected == null && mode == OrderMode.Operate && showRates -> stringResource(Res.string.action_add)
            step == OrderStep.CONFIRM -> stringResource(Res.string.action_confirm)
            step == OrderStep.SUBMIT_SAMPLE && mode == OrderMode.Sample -> stringResource(Res.string.action_submit_sample)
            step == OrderStep.APPROVE_SAMPLE && mode == OrderMode.Operate -> stringResource(Res.string.action_approve_sample)
            step == OrderStep.ASSIGN_JOB -> stringResource(Res.string.action_assign_loom)
            step == OrderStep.SET_RATE -> stringResource(Res.string.action_set_rate)
            step == OrderStep.ASSIGN_MASTER -> stringResource(Res.string.action_assign_master)
            step == OrderStep.START_PREPARATION -> stringResource(Res.string.action_start_preparation)
            step == OrderStep.FINISH_PREPARATION -> stringResource(Res.string.action_finish_preparation)
            step == OrderStep.FINISH_SETUP -> stringResource(Res.string.action_finish_setup)
            step == OrderStep.COMPLETE -> stringResource(Res.string.action_complete_order)
            step == OrderStep.ASSIGN_INSPECTOR -> stringResource(Res.string.action_assign_inspector)
            step == OrderStep.RECORD_OUTPUT -> stringResource(Res.string.action_confirm)
            step == OrderStep.INSPECT -> stringResource(Res.string.action_record_inspection)
            step == OrderStep.SHIP -> stringResource(Res.string.action_ship)
            step == OrderStep.CLOSE -> stringResource(Res.string.action_close_order)
            step == OrderStep.PAY -> stringResource(Res.string.action_calculate)
            else -> null
        }
        val opened = selected
        val deliveryStage = opened?.let { orders.stage(it, orders.jobs(actor, it.id)) }
        val showInvoice = showRates && opened != null && deliveryStage != "OPEN" &&
            deliveryStage != "CANCELLED" && deliveryStage != "SAMPLE_PENDING" && deliveryStage != "ON_HOLD"
        val showDeliver = showRates && deliveryStage == "PRODUCTION"
        val canHold = opened != null && opened.status != "ON_HOLD" && opened.status != "CANCELLED" &&
            opened.status != "COMPLETED" && opened.status != "CLOSED"
        val canResume = opened != null && opened.status == "ON_HOLD"
        if (canResume && opened != null) {
            ActionButton(stringResource(Res.string.action_resume), Action) { resuming = true }
        }
        if (resuming && opened != null) {
            val held = orders.holdFor(actor, opened.id)
            ResumePrompt(
                reason = held?.reason.orEmpty(),
                error = error,
                onDismiss = { resuming = false },
                onResume = { justification ->
                    when (val result = orders.resume(actor, opened.id, justification)) {
                        is Outcome.Saved -> {
                            resuming = false
                            revision += 1
                            error = null
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                },
            )
        }
        if (canHold && opened != null) {
            ActionButton(stringResource(Res.string.action_hold), Action) { holding = true }
        }
        if (holding && opened != null) {
            HoldPrompt(
                reasons = orders.holdReasons(actor),
                error = error,
                onDismiss = { holding = false },
                onHold = { reason, comment ->
                    when (val result = orders.hold(actor, opened.id, reason, comment)) {
                        is Outcome.Saved -> {
                            holding = false
                            revision += 1
                            error = null
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                },
            )
        }
        if ((showDeliver || showInvoice) && opened != null) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showDeliver && deliverOpen) {
                    Column(Modifier.fillMaxWidth()) {
                        DeliveryForm(orders, actor, opened, { revision += 1 }, { error = it })
                    }
                }
                if (showDeliver) {
                    ActionButton(stringResource(Res.string.action_deliver), Action) { deliverOpen = !deliverOpen }
                }
                if (showInvoice) ActionButton(stringResource(Res.string.action_generate_invoice), Action) {
                    invoicing = true
                    error = null
                }
            }
        }
        if (primary != null) {
            val enabled = when {
                editing -> canSave
                step == OrderStep.APPROVE_SAMPLE -> evidence.isNotBlank()
                step == OrderStep.ASSIGN_JOB -> pairs.isNotEmpty() && pairs.all { it.complete() } &&
                    (!showRates || (rateAmount.isNotBlank() && rateBasisCard.isNotBlank()))
                step == OrderStep.SET_RATE -> rateAmount.isNotBlank() && rateBasisCard.isNotBlank() && effectiveOn.isNotBlank()
                step == OrderStep.ASSIGN_MASTER -> masterId.isNotBlank()
                step == OrderStep.ASSIGN_INSPECTOR -> inspectorId.isNotBlank()
                step == OrderStep.RECORD_OUTPUT -> good.isNotBlank() && outputUnit.isNotBlank()
                step == OrderStep.INSPECT -> inspected.isNotBlank() && released.isNotBlank() && outputUnit.isNotBlank()
                step == OrderStep.SHIP -> shipQuantity.isNotBlank()
                step == OrderStep.CLOSE -> closeReason.isNotBlank()
                step == OrderStep.COMPLETE -> selected?.let { orders.completion(actor, it.id) }?.remarkRequired != true
                step == OrderStep.PAY -> false
                else -> true
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                ActionButton(primary, Action, enabled) {
                error = null
                val orderId = selected?.id
                fun saved() { revision += 1 }
                when {
                    editing -> when (
                        val result = orders.create(
                            actor,
                            partyId,
                            OrderDraft(
                                reference, orderedOn, dueOn, product, quantity, unit, rateBasis, sampleRequired, specVersion,
                                productImage, orderRate, orderKind, allowedVariance,
                            ),
                        )
                    ) {
                        is Outcome.Saved -> {
                            editing = false
                            productImage = null
                            selectedId = result.value.id
                            saved()
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.CONFIRM -> when (val result = orders.confirm(actor, orderId)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.SUBMIT_SAMPLE -> when (val result = orders.submitSample(actor, orderId)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.APPROVE_SAMPLE -> when (val result = orders.approveSample(actor, orderId, evidence)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.ASSIGN_JOB -> {
                        var failed: String? = null
                        val pending = pairs.toMutableList()
                        val cursor = pending.listIterator()
                        while (cursor.hasNext()) {
                            val mapping = cursor.next()
                            when (
                                val result = orders.assignJob(
                                    actor, orderId, mapping.loomId, mapping.workerId, mapping.startsOn, mapping.endsOn,
                                    if (showRates) rateAmount else "", if (showRates) rateBasisCard else "",
                                )
                            ) {
                                is Outcome.Saved -> cursor.remove()
                                is Outcome.Refused -> {
                                    failed = result.reason
                                    break
                                }
                            }
                        }
                        if (pending.isEmpty()) {
                            addingLoom = false
                            pairs = listOf(freshMapping(today))
                            rateAmount = ""
                            rateBasisCard = ""
                        } else {
                            pairs = pending.toList()
                        }
                        saved()
                        error = failed
                    }
                    orderId != null && step == OrderStep.SET_RATE -> when (val result = orders.setRate(actor, orderId, rateAmount, rateBasisCard, effectiveOn)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.ASSIGN_MASTER -> when (val result = orders.assignMaster(actor, orderId, masterId)) {
                        is Outcome.Saved -> {
                            masterId = ""
                            saved()
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && (step == OrderStep.START_PREPARATION || step == OrderStep.FINISH_PREPARATION ||
                        step == OrderStep.FINISH_SETUP || step == OrderStep.COMPLETE) -> when (
                        val result = orders.advance(actor, orderId, if (step == OrderStep.COMPLETE) completeRemark else "")
                    ) {
                        is Outcome.Saved -> {
                            completeRemark = ""
                            saved()
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.ASSIGN_INSPECTOR -> when (val result = orders.assignInspector(actor, orderId, inspectorId)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.RECORD_OUTPUT -> when (val result = orders.recordOutput(actor, orderId, good, rejected, rework, outputUnit)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.INSPECT -> when (
                        val result = orders.inspect(actor, orderId, inspected, accepted, held, inspectionRejected, inspectionRework, released, outputUnit)
                    ) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.SHIP -> when (val result = orders.shipQuantity(actor, orderId, shipQuantity)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    orderId != null && step == OrderStep.CLOSE -> when (val result = orders.closeOrder(actor, orderId, closeReason)) {
                        is Outcome.Saved -> saved()
                        is Outcome.Refused -> error = result.reason
                    }
                    else -> editing = true
                }
                }
            }
        }
        }
    }
}

@Composable
private fun PartyOrders(
    rows: List<CustomerOrder>,
    orders: OrderService,
    parties: PartyService,
    actor: Actor,
    onOpen: (String) -> Unit,
) {
    val customers = parties.list(actor, "CUSTOMER")
    rows.groupBy { it.partyId }
        .entries
        .sortedBy { (partyId, _) -> customers.firstOrNull { it.id == partyId }?.name.orEmpty() }
        .forEach { (partyId, partyOrders) ->
            val partyName = customers.firstOrNull { it.id == partyId }?.name.orEmpty().ifBlank { partyId }
            OnSurface {
            Column(
                Modifier
                    .fillMaxWidth()
                    .raisedCard(),
            ) {
                PageText(partyName, Modifier.padding(horizontal = 12.dp, vertical = 12.dp), style = FactoryType.section)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                OrderRow(
                    stringResource(Res.string.field_order),
                    stringResource(Res.string.field_product),
                    stringResource(Res.string.column_due),
                    stringResource(Res.string.column_qty),
                    stringResource(Res.string.column_delivered),
                    header = true,
                )
                partyOrders.sortedBy { it.reference }.forEach { order ->
                    val line = orders.line(actor, order.id)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    val stage = orders.stage(order, orders.jobs(actor, order.id))
                    OrderRow(
                        order.reference,
                        line?.product.orEmpty(),
                        shortOrderDate(order.dueOn),
                        listOf(line?.quantity, line?.unit).filter { !it.isNullOrBlank() }.joinToString(" "),
                        deliveredOf(orders, actor, order.id, line?.unit.orEmpty()),
                        status = orderStatus(stage),
                        tone = orderTone(stage),
                        onClick = { onOpen(order.id) },
                    )
                }
            }
            }
        }
}

@Composable
private fun OrderRow(
    reference: String,
    product: String,
    due: String,
    quantity: String,
    delivered: String,
    status: String = "",
    tone: StatusTone = StatusTone.Muted,
    header: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val label = if (header) FactoryType.caption else FactoryType.body
    val detail = if (header) FactoryType.caption else FactoryType.meta
    val statusColor = when {
        !header && status == stringResource(Res.string.status_open) -> Action
        tone == StatusTone.Good -> Good
        tone == StatusTone.Hold -> Hold
        tone == StatusTone.Bad -> Bad
        else -> InkMuted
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
        Column(Modifier.weight(1.05f)) {
            PageText(reference, style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            if (!header && status.isNotBlank()) {
                PageText(status, style = FactoryType.caption.copy(color = statusColor), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        }
        PageText(product, Modifier.weight(1.15f), style = detail, maxLines = 2, overflow = TextOverflow.Ellipsis)
        PageText(due, Modifier.width(56.dp), style = detail, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(quantity, Modifier.width(48.dp), style = label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        PageText(delivered, Modifier.width(64.dp), style = if (header) FactoryType.caption else FactoryType.meta, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun deliveredOf(orders: OrderService, actor: Actor, orderId: String, unit: String): String =
    listOf(orders.amountTotal(orders.shipments(actor, orderId)), unit).filter { it.isNotBlank() }.joinToString(" ")

private fun shortOrderDate(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val year = parts[0].toIntOrNull() ?: return iso
    val month = parts[1].toIntOrNull() ?: return iso
    val day = parts[2].toIntOrNull() ?: return iso
    return "$day/$month/${year % 100}"
}

private const val NewHoldReason = "\u0000new"

@Composable
private fun HoldPrompt(
    reasons: List<String>,
    error: String?,
    onDismiss: () -> Unit,
    onHold: (String, String) -> Unit,
) {
    val builtin = listOf(
        stringResource(Res.string.hold_reason_yarn_available),
        stringResource(Res.string.hold_reason_waiting),
        stringResource(Res.string.hold_reason_yarn_problem),
        stringResource(Res.string.hold_reason_payment),
        stringResource(Res.string.hold_reason_other),
    )
    val choices = builtin + reasons.filter { it !in builtin }
    var selected by remember { mutableStateOf(choices.first()) }
    var custom by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    val reason = if (selected == NewHoldReason) custom.trim() else selected
    val ready = reason.isNotBlank() && comment.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { PageText(stringResource(Res.string.hold_prompt), style = FactoryType.section) },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                choices.forEach { choice ->
                    PageText(
                        choice,
                        style = FactoryType.body.copy(color = if (selected == choice) Action else Ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selected = choice },
                    )
                }
                PageText(
                    stringResource(Res.string.hold_reason_add),
                    style = FactoryType.body.copy(color = if (selected == NewHoldReason) Action else Ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selected = NewHoldReason },
                )
                if (selected == NewHoldReason) {
                    LabeledField(stringResource(Res.string.field_new_reason), custom, { custom = it })
                }
                LabeledField(stringResource(Res.string.field_hold_comment), comment, { comment = it })
                if (!error.isNullOrBlank()) PageText(error, style = FactoryType.meta.copy(color = Bad))
            }
        },
        confirmButton = {
            PillButton(stringResource(Res.string.action_hold), Action, enabled = ready) {
                if (ready) onHold(reason, comment.trim())
            }
        },
        dismissButton = {
            PillButton(stringResource(Res.string.action_no), InkMuted, onClick = onDismiss)
        },
    )
}

@Composable
private fun ResumePrompt(
    reason: String,
    error: String?,
    onDismiss: () -> Unit,
    onResume: (String) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    val ready = note.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { PageText(stringResource(Res.string.resume_prompt), style = FactoryType.section) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PageText(stringResource(Res.string.field_hold_reason), style = FactoryType.meta)
                PageText(reason, style = FactoryType.body)
                LabeledField(stringResource(Res.string.field_resume_note), note, { note = it })
                if (!error.isNullOrBlank()) PageText(error, style = FactoryType.meta.copy(color = Bad))
            }
        },
        confirmButton = {
            PillButton(stringResource(Res.string.action_resume), Action, enabled = ready) {
                if (ready) onResume(note.trim())
            }
        },
        dismissButton = {
            PillButton(stringResource(Res.string.action_no), InkMuted, onClick = onDismiss)
        },
    )
}

@Composable
private fun OrderDetail(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    orderId: String,
    mode: OrderMode,
    evidence: String,
    feedback: String,
    revision: Int,
    onEvidence: (String) -> Unit,
    onFeedback: (String) -> Unit,
    onChanged: () -> Unit,
    onError: (String) -> Unit,
    showAddLoom: Boolean,
    onAddLoom: () -> Unit,
    showRates: Boolean,
    showWorkerPay: Boolean,
) {
    val order = orders.list(actor).first { it.id == orderId }
    val line = orders.line(actor, orderId)
    val party = parties.list(actor, "CUSTOMER").firstOrNull { it.id == order.partyId }
    val stage = orders.stage(order, orders.jobs(actor, orderId))
    val statusColor = when {
        stage == "OPEN" -> Action
        orderTone(stage) == StatusTone.Good -> Good
        orderTone(stage) == StatusTone.Hold -> Hold
        orderTone(stage) == StatusTone.Bad -> Bad
        else -> InkMuted
    }
    DetailCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            PageText(order.reference, style = FactoryType.section)
            PageText(orderStatus(stage), style = FactoryType.meta.copy(color = statusColor))
        }
        PageText(party?.name.orEmpty(), style = FactoryType.body)
        orders.holdFor(actor, orderId)?.let { hold ->
            Fact(stringResource(Res.string.field_hold_reason), hold.reason)
            Fact(stringResource(Res.string.field_hold_comment), hold.comment)
            if (hold.resumeNote.isNotBlank()) {
                Fact(stringResource(Res.string.field_resume_note), hold.resumeNote)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Fact(stringResource(Res.string.field_order_type), orderKindLabel(order.kind), Modifier.weight(1f))
            if (order.kind == OrderKind.JOB_WORK) {
                Fact(stringResource(Res.string.field_allowance), order.allowedVariance, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Fact(stringResource(Res.string.field_order_date), order.orderedOn, Modifier.weight(1f))
            Fact(stringResource(Res.string.field_due_date), order.dueOn, Modifier.weight(1f))
        }
    }
    if (line != null) {
        DetailCard {
            PageText(line.product, style = FactoryType.section)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PageText(stringResource(Res.string.field_quantity), style = FactoryType.meta)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                        PageText(line.quantity, style = FactoryType.quantity)
                        PageText(unitLabel(line.unit), style = FactoryType.body)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PageText(stringResource(Res.string.column_delivered), style = FactoryType.meta)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                        PageText(orders.amountTotal(orders.shipments(actor, orderId)), style = FactoryType.quantity)
                        PageText(unitLabel(line.unit), style = FactoryType.body)
                    }
                }
            }
            Fact(stringResource(Res.string.field_spec), line.specVersion)
            if (showRates) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    Fact(stringResource(Res.string.field_rate_basis), rateBasisLabel(line.rateBasis), Modifier.weight(1f))
                    Column(Modifier.weight(1f)) {
                        var typedRate by remember(line.rateAmount) { mutableStateOf(line.rateAmount) }
                        LabeledField(stringResource(Res.string.field_order_rate), typedRate, { typedRate = it }, keyboard = KeyboardType.Decimal)
                        if (typedRate.trim() != line.rateAmount) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            PillButton(stringResource(Res.string.action_save), Action) {
                                when (val result = orders.setOrderRate(actor, orderId, typedRate)) {
                                    is Outcome.Saved -> onChanged()
                                    is Outcome.Refused -> onError(result.reason)
                                }
                            }
                            }
                        }
                    }
                }
            }
            line.image?.let { AttachedImage(it) }
        }
    }
    val samples = orders.samples(actor, orderId).let { if (revision >= 0) it else it }
    if (samples.isNotEmpty()) {
        PageText(stringResource(Res.string.section_samples), style = FactoryType.section)
        samples.forEach { sample ->
            DetailCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PageText("${sample.revision}", style = FactoryType.section)
                    PageText(sampleStatus(sample.status), style = FactoryType.meta)
                }
                Fact(stringResource(Res.string.field_feedback), sample.feedback.orEmpty())
                Fact(stringResource(Res.string.field_evidence), sample.evidence.orEmpty())
            }
        }
    }
    val assigned = orders.jobs(actor, orderId).let { if (revision >= 0) it else it }
    val today = orders.today(actor)
    val canEndMapping = canMapLooms(actor) && mappingOpen(orders.stage(order, assigned))
    var endingId by remember { mutableStateOf<String?>(null) }
    var endReason by remember { mutableStateOf("") }
    if (assigned.isNotEmpty()) {
        PageText(stringResource(Res.string.tab_looms), style = FactoryType.section)
        assigned.forEachIndexed { index, job ->
            val loom = looms.list(actor).firstOrNull { it.id == job.loomId }
            val worker = parties.list(actor, "WORKER").firstOrNull { it.id == job.workerId }
            val master = orders.staff(actor, "WEAVING_MASTER").firstOrNull { it.id == job.masterUserId }
            val inspector = orders.staff(actor, "QUALITY_INSPECTOR").firstOrNull { it.id == job.inspectorUserId }
            DetailCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PageText(loom?.code.orEmpty(), style = FactoryType.section)
                    PageText(worker?.name.orEmpty(), style = FactoryType.body)
                }
                PageText("${job.startsOn} – ${job.endsOn}", style = FactoryType.meta)
                job.endReason?.takeIf { it.isNotBlank() }?.let { note ->
                    PageText(note, style = FactoryType.body)
                }
                if ((showRates || showWorkerPay) && job.rateAmount.isNotBlank()) {
                    Fact(stringResource(Res.string.field_rate_amount), "${job.rateAmount} ${rateBasisLabel(job.rateBasis)}")
                }
                if (master != null || inspector != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (master != null) Fact(stringResource(Res.string.field_master), master.name, Modifier.weight(1f))
                        if (inspector != null) Fact(stringResource(Res.string.field_inspector), inspector.name, Modifier.weight(1f))
                    }
                }
                val showEnd = canEndMapping && job.endsOn >= today
                val showAdd = showAddLoom && index == assigned.lastIndex
                if (showEnd || showAdd) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showEnd) {
                            PillButton(stringResource(Res.string.action_end_assignment), Bad) {
                                endingId = job.id
                                endReason = ""
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (showAdd) {
                            PillButton(stringResource(Res.string.action_assign_another), Action, onClick = onAddLoom)
                        }
                    }
                }
            }
        }
    }
    endingId?.let { jobId ->
        AlertDialog(
            onDismissRequest = { endingId = null },
            containerColor = SurfaceWhite,
            title = { PageText(stringResource(Res.string.prompt_end_assignment), style = FactoryType.section) },
            text = {
                LabeledField(stringResource(Res.string.field_reason), endReason, { endReason = it })
            },
            confirmButton = {
                PillButton(stringResource(Res.string.action_end_assignment), Bad, enabled = endReason.isNotBlank()) {
                    when (val result = orders.endMapping(actor, jobId, endReason)) {
                        is Outcome.Saved -> {
                            endingId = null
                            onChanged()
                        }
                        is Outcome.Refused -> onError(result.reason)
                    }
                }
            },
            dismissButton = {
                PillButton(stringResource(Res.string.action_no), InkMuted) { endingId = null }
            },
        )
    }
    val produced = orders.productionForOrder(actor, orderId).let { if (revision >= 0) it else it }
    if (produced.isNotEmpty()) {
        PageText(stringResource(Res.string.section_production), style = FactoryType.section)
        produced.forEach { entry ->
            val maker = parties.list(actor, "WORKER").firstOrNull { it.id == entry.workerId }
            val gramsLabel = if (entry.unit == ProductionUnit.PIECES) {
                stringResource(Res.string.grams_per_piece)
            } else {
                stringResource(Res.string.grams_per_meter)
            }
            DetailCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PageText(maker?.name.orEmpty(), style = FactoryType.section)
                    PageText(entry.workedOn, style = FactoryType.meta)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    PageText(entry.quantity, style = FactoryType.quantity)
                    PageText(productionUnitLabel(entry.unit), style = FactoryType.body)
                }
                if (!entry.weight.isNullOrBlank() || !entry.gramsPerUnit.isNullOrBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (!entry.weight.isNullOrBlank()) {
                            Fact(stringResource(Res.string.field_weight), entry.weight.orEmpty(), Modifier.weight(1f))
                        }
                        if (!entry.gramsPerUnit.isNullOrBlank()) {
                            Fact(gramsLabel, entry.gramsPerUnit.orEmpty(), Modifier.weight(1f))
                        }
                    }
                }
                val payable = orders.payable(entry)
                if ((showRates || showWorkerPay) && payable != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PageText(stringResource(Res.string.field_payable), style = FactoryType.meta)
                        PageText(payable, style = FactoryType.section)
                    }
                }
            }
        }
    }
    if (order.status == "SAMPLE_PENDING" && mode == OrderMode.Operate) {
        LabeledField(stringResource(Res.string.field_evidence), evidence, onEvidence)
        LabeledField(stringResource(Res.string.field_feedback), feedback, onFeedback)
        PageText(
            stringResource(Res.string.action_request_revision),
            style = FactoryType.section.copy(color = Action),
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().clickable {
                when (val result = orders.requestRevision(actor, orderId, feedback)) {
                    is Outcome.Saved -> onChanged()
                    is Outcome.Refused -> onError(result.reason)
                }
            },
        )
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    if (value.isBlank()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PageText(label, style = FactoryType.meta)
        PageText(value, style = FactoryType.body)
    }
}

private data class LoomMapping(
    val loomId: String,
    val workerId: String,
    val startsOn: String,
    val endsOn: String,
) {
    fun complete(): Boolean = loomId.isNotBlank() && workerId.isNotBlank() && startsOn.isNotBlank() && endsOn.isNotBlank()
}

private fun canMapLooms(actor: Actor): Boolean =
    actor.roles.any { it == "OWNER" || it == "ORDER_COORDINATOR" || it == "WEAVING_MASTER" || it == "PRODUCTION_SUPERVISOR" }

private fun mappingOpen(stage: String): Boolean =
    stage == "OPEN" || stage == "SCHEDULED" || stage == "YARN_PREPARATION" || stage == "LOOM_SETUP" || stage == "PRODUCTION"

private fun freshMapping(today: String) = LoomMapping("", "", today, "")

private fun clashes(left: LoomMapping, right: LoomMapping): Boolean {
    if (left.loomId.isBlank() || left.loomId != right.loomId) return false
    if (left.endsOn.isBlank() || right.endsOn.isBlank()) return true
    return left.startsOn <= right.endsOn && right.startsOn <= left.endsOn
}

private fun covers(jobStart: String, jobEnd: String, start: String, end: String): Boolean {
    if (start.isBlank()) return false
    if (end.isBlank()) return jobStart <= start && start <= jobEnd
    return jobStart <= end && start <= jobEnd
}

@Composable
private fun LoomWorkerRows(
    looms: List<LoomRecord>,
    workers: List<PartyRecord>,
    taken: List<WeavingJob>,
    pairs: List<LoomMapping>,
    onPair: (Int, LoomMapping) -> Unit,
    onAddPair: () -> Unit,
    onRemovePair: (Int) -> Unit,
) {
    var openKey by remember { mutableStateOf<String?>(null) }
    var pendingRemove by remember { mutableStateOf<Int?>(null) }
    pairs.forEachIndexed { index, mapping ->
        val blocked = pairs.filterIndexed { at, _ -> at != index }.filter { clashes(mapping, it) }.map { it.loomId }.toSet() +
            taken.filter { covers(it.startsOn, it.endsOn, mapping.startsOn, mapping.endsOn) }.map { it.loomId }
        val loomChoices = looms.filter { it.id == mapping.loomId || it.id !in blocked }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageText(stringResource(Res.string.field_loom_number), Modifier.weight(1f), style = FactoryType.meta)
            PageText(stringResource(Res.string.role_worker), Modifier.weight(1f), style = FactoryType.meta)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                OptionMenu(
                    open = openKey == "loom-$index",
                    onOpen = { openKey = if (openKey == "loom-$index") null else "loom-$index" },
                    placeholder = stringResource(Res.string.choose_loom),
                    empty = stringResource(Res.string.empty_unassigned_looms),
                    options = loomChoices.map { it.id to it.code },
                    selectedId = mapping.loomId,
                    onSelect = { onPair(index, mapping.copy(loomId = it)) },
                )
            }
            Column(Modifier.weight(1f)) {
                OptionMenu(
                    open = openKey == "worker-$index",
                    onOpen = { openKey = if (openKey == "worker-$index") null else "worker-$index" },
                    placeholder = stringResource(Res.string.choose_worker),
                    empty = stringResource(Res.string.empty_available_workers),
                    options = workers.map { it.id to it.name },
                    selectedId = mapping.workerId,
                    onSelect = { onPair(index, mapping.copy(workerId = it)) },
                )
            }
        }
        DateRangeFields(
            mapping.startsOn,
            mapping.endsOn,
            { onPair(index, mapping.copy(startsOn = it)) },
            { onPair(index, mapping.copy(endsOn = it)) },
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pairs.size > 1) {
                PillButton(stringResource(Res.string.action_remove_mapping), Bad) { pendingRemove = index }
            } else if (index == pairs.lastIndex) {
                Spacer(Modifier.weight(1f))
            }
            if (index == pairs.lastIndex) {
                PillButton(stringResource(Res.string.action_add_mapping), Action, onClick = onAddPair)
            }
        }
    }
    pendingRemove?.let { index ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = SurfaceWhite,
            title = { PageText(stringResource(Res.string.confirm_remove_mapping), style = FactoryType.section) },
            confirmButton = {
                PillButton(stringResource(Res.string.action_remove_mapping), Bad) {
                    onRemovePair(index)
                    pendingRemove = null
                }
            },
            dismissButton = {
                PillButton(stringResource(Res.string.action_no), InkMuted) { pendingRemove = null }
            },
        )
    }
}

@Composable
private fun NextFields(
    step: OrderStep?,
    looms: List<LoomRecord>,
    taken: List<WeavingJob>,
    workers: List<PartyRecord>,
    masters: List<StaffMember>,
    inspectors: List<StaffMember>,
    pairs: List<LoomMapping>,
    rateAmount: String,
    rateBasis: String,
    effectiveOn: String,
    masterId: String,
    inspectorId: String,
    good: String,
    rejected: String,
    rework: String,
    outputUnit: String,
    inspected: String,
    accepted: String,
    held: String,
    inspectionRejected: String,
    inspectionRework: String,
    released: String,
    shipQuantity: String,
    closeReason: String,
    completion: OrderCompletion?,
    completeRemark: String,
    onPair: (Int, LoomMapping) -> Unit,
    onAddPair: () -> Unit,
    onRemovePair: (Int) -> Unit,
    onRate: (String) -> Unit,
    onBasis: (String) -> Unit,
    onEffective: (String) -> Unit,
    onMaster: (String) -> Unit,
    onInspector: (String) -> Unit,
    onGood: (String) -> Unit,
    onRejected: (String) -> Unit,
    onRework: (String) -> Unit,
    onOutputUnit: (String) -> Unit,
    onInspected: (String) -> Unit,
    onAccepted: (String) -> Unit,
    onHeld: (String) -> Unit,
    onInspectionRejected: (String) -> Unit,
    onInspectionRework: (String) -> Unit,
    onReleased: (String) -> Unit,
    onShip: (String) -> Unit,
    onReason: (String) -> Unit,
    onRemark: (String) -> Unit,
    showRates: Boolean,
) {
    when (step) {
        OrderStep.START_PREPARATION -> PageText(stringResource(Res.string.stage_scheduled), style = FactoryType.body)
        OrderStep.FINISH_PREPARATION -> PageText(stringResource(Res.string.stage_yarn_preparation), style = FactoryType.body)
        OrderStep.FINISH_SETUP -> PageText(stringResource(Res.string.stage_loom_setup), style = FactoryType.body)
        OrderStep.COMPLETE -> {
            PageText(stringResource(Res.string.stage_production), style = FactoryType.body)
            completion?.let { check ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    CompletionFigure(stringResource(Res.string.complete_ordered), check.ordered, check.unit)
                    CompletionFigure(stringResource(Res.string.complete_produced), check.produced, check.unit)
                    CompletionFigure(stringResource(Res.string.column_delivered), check.delivered, check.unit)
                }
                if (check.remarkRequired) {
                    PageText(stringResource(Res.string.complete_when_delivered), style = FactoryType.meta)
                }
            }
        }
        OrderStep.ASSIGN_JOB -> {
            LoomWorkerRows(looms, workers, taken, pairs, onPair, onAddPair, onRemovePair)
            if (showRates) {
                LabeledField(stringResource(Res.string.field_rate_amount), rateAmount, onRate, keyboard = KeyboardType.Decimal)
                RateBasisChips(rateBasis, onBasis)
            }
        }
        OrderStep.SET_RATE -> {
            LabeledField(stringResource(Res.string.field_rate_amount), rateAmount, onRate, keyboard = KeyboardType.Decimal)
            RateBasisChips(rateBasis, onBasis)
            LabeledField(stringResource(Res.string.field_effective), effectiveOn, onEffective, placeholder = stringResource(Res.string.date_hint))
        }
        OrderStep.ASSIGN_MASTER -> {
            PageText(stringResource(Res.string.field_master), style = FactoryType.meta)
            masters.forEach { person ->
                ChoiceCard(person.name, "", person.id == masterId) { onMaster(person.id) }
            }
        }
        OrderStep.ASSIGN_INSPECTOR -> {
            PageText(stringResource(Res.string.field_inspector), style = FactoryType.meta)
            inspectors.forEach { person ->
                ChoiceCard(person.name, "", person.id == inspectorId) { onInspector(person.id) }
            }
        }
        OrderStep.RECORD_OUTPUT -> {
            LabeledField(stringResource(Res.string.field_good), good, onGood, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_rejected), rejected, onRejected, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_rework), rework, onRework, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_unit), outputUnit, onOutputUnit)
        }
        OrderStep.INSPECT -> {
            LabeledField(stringResource(Res.string.field_inspected), inspected, onInspected, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_accepted), accepted, onAccepted, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_held), held, onHeld, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_rejected), inspectionRejected, onInspectionRejected, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_rework), inspectionRework, onInspectionRework, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_released), released, onReleased, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_unit), outputUnit, onOutputUnit)
        }
        OrderStep.SHIP -> LabeledField(stringResource(Res.string.field_quantity), shipQuantity, onShip, keyboard = KeyboardType.Decimal)
        OrderStep.CLOSE -> LabeledField(stringResource(Res.string.field_reason), closeReason, onReason)
        OrderStep.PAY -> PageText(stringResource(Res.string.pay_waiting), style = FactoryType.meta)
        else -> Unit
    }
}

@Composable
private fun CompletionFigure(label: String, quantity: String, unit: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PageText(label, style = FactoryType.meta)
        PageText(listOf(quantity, unit).filter { it.isNotBlank() }.joinToString(" "), style = FactoryType.body)
    }
}

@Composable
private fun orderStatus(status: String): String = stringResource(
    when (status) {
        "OPEN", "DRAFT", "CONFIRMED", "READY" -> Res.string.status_open
        "SAMPLE_PENDING" -> Res.string.status_sample_pending
        "SCHEDULED" -> Res.string.status_scheduled
        "YARN_PREPARATION" -> Res.string.status_yarn_preparation
        "LOOM_SETUP" -> Res.string.status_loom_setup
        "PRODUCTION", "IN_PRODUCTION" -> Res.string.status_production
        "QUALITY_FINISHING" -> Res.string.status_quality
        "PARTIALLY_DISPATCHED" -> Res.string.status_partially_dispatched
        "DISPATCHED" -> Res.string.status_dispatched
        "RECONCILIATION_PENDING" -> Res.string.status_reconciliation
        "ON_HOLD" -> Res.string.status_on_hold
        "CANCELLED" -> Res.string.status_cancelled
        "COMPLETED", "CLOSED" -> Res.string.status_completed
        else -> Res.string.status_draft
    },
)

@Composable
private fun sampleStatus(status: String): String = stringResource(
    when (status) {
        "SUBMITTED" -> Res.string.sample_submitted
        "REVISION_REQUIRED" -> Res.string.sample_revision
        "RESUBMITTED" -> Res.string.sample_resubmitted
        "APPROVED" -> Res.string.sample_approved
        "REJECTED" -> Res.string.sample_rejected
        else -> Res.string.status_draft
    },
)

@Composable
private fun RateBasisChips(selected: String, onSelect: (String) -> Unit) {
    val meter = stringResource(Res.string.basis_per_meter)
    val piece = stringResource(Res.string.basis_per_piece)
    val selectedLabel = when (selected) {
        WorkerRateBasis.PER_METER -> meter
        WorkerRateBasis.PER_PIECE -> piece
        else -> ""
    }
    PageText(stringResource(Res.string.field_rate_basis), style = FactoryType.meta)
    FilterChips(listOf(meter, piece), selectedLabel) { label ->
        onSelect(if (label == meter) WorkerRateBasis.PER_METER else WorkerRateBasis.PER_PIECE)
    }
}

@Composable
private fun rateBasisLabel(basis: String): String = when (basis) {
    WorkerRateBasis.PER_METER, "per metre" -> stringResource(Res.string.basis_per_meter)
    OrderRateBasis.PER_SQUARE_METER -> stringResource(Res.string.basis_per_square_meter)
    OrderRateBasis.PER_FOOT -> stringResource(Res.string.basis_per_foot)
    OrderRateBasis.PER_SQUARE_FOOT -> stringResource(Res.string.basis_per_square_foot)
    WorkerRateBasis.PER_PIECE -> stringResource(Res.string.basis_per_piece)
    else -> basis
}

@Composable
private fun unitLabel(unit: String): String = when (unit) {
    OrderUnit.METERS -> stringResource(Res.string.unit_meters)
    OrderUnit.FEET -> stringResource(Res.string.unit_feet)
    OrderUnit.PIECES -> stringResource(Res.string.unit_piece)
    else -> unit
}

@Composable
private fun orderKindLabel(kind: String): String = when (kind) {
    OrderKind.PURCHASE -> stringResource(Res.string.order_purchase)
    OrderKind.JOB_WORK -> stringResource(Res.string.order_job_work)
    else -> kind
}

@Composable
private fun productionUnitLabel(unit: String): String = when (unit) {
    ProductionUnit.METERS -> stringResource(Res.string.unit_meters)
    ProductionUnit.PIECES -> stringResource(Res.string.unit_pieces)
    else -> unit
}

private fun orderTone(status: String): StatusTone = when (status) {
    "PRODUCTION", "COMPLETED" -> StatusTone.Good
    "SAMPLE_PENDING", "ON_HOLD" -> StatusTone.Hold
    "CANCELLED" -> StatusTone.Bad
    else -> StatusTone.Muted
}

@Composable
private fun DeliveryForm(
    orders: OrderService,
    actor: Actor,
    order: CustomerOrder,
    onChanged: () -> Unit,
    onError: (String) -> Unit,
) {
    var kind by remember(order.id) { mutableStateOf("") }
    var quantity by remember(order.id) { mutableStateOf("") }
    var weight by remember(order.id) { mutableStateOf("") }
    var menu by remember(order.id) { mutableStateOf(false) }
    val onHand = orders.yarnOnHand(actor, order.id).orEmpty()
    val yarnReady = onHand.isNotBlank() && onHand != "0" && !onHand.startsWith("-")
    val options = listOfNotNull(
        DeliveryKind.PRODUCT to stringResource(Res.string.delivery_product),
        if (yarnReady) DeliveryKind.YARN to stringResource(Res.string.delivery_yarn) else null,
    )
    val chosen = if (options.size == 1) options.first().first else kind
    if (options.size > 1) {
        DropdownField(
            label = stringResource(Res.string.action_deliver),
            open = menu,
            onOpen = { menu = !menu },
            placeholder = stringResource(Res.string.choose_delivery),
            empty = stringResource(Res.string.choose_delivery),
            options = options,
            selectedId = kind,
            onSelect = { kind = it },
        )
    }
    if (chosen == DeliveryKind.PRODUCT) {
        val remaining = orders.completion(actor, order.id)?.let { check ->
            val left = orders.amountDifference(check.ordered, check.delivered)
            if (left.startsWith("-") || left == "0") null else "$left ${check.unit}"
        }
        if (remaining != null) PageText("${stringResource(Res.string.still_to_deliver)} $remaining", style = FactoryType.meta)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) {
                LabeledField(
                    stringResource(Res.string.field_quantity),
                    quantity,
                    { quantity = it },
                    keyboard = KeyboardType.Decimal,
                )
            }
            Box(Modifier.weight(1f)) {
                LabeledField(
                    stringResource(Res.string.field_weight),
                    weight,
                    { weight = it },
                    keyboard = KeyboardType.Decimal,
                )
            }
        }
    } else if (chosen == DeliveryKind.YARN) {
        LabeledField(
            "${stringResource(Res.string.field_quantity)} (${stringResource(Res.string.unit_kg)})",
            quantity,
            { quantity = it },
            keyboard = KeyboardType.Decimal,
        )
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
    PillButton(
        stringResource(Res.string.action_save),
        Action,
        enabled = chosen.isNotBlank() && quantity.isNotBlank() && (chosen != DeliveryKind.PRODUCT || weight.isNotBlank()),
    ) {
        when (val result = orders.recordDelivery(actor, order.id, chosen, quantity, if (chosen == DeliveryKind.PRODUCT) weight else "")) {
            is Outcome.Saved -> {
                kind = ""
                quantity = ""
                weight = ""
                onChanged()
            }
            is Outcome.Refused -> onError(result.reason)
        }
    }
    }
}

@Composable
private fun InvoiceScreen(
    orders: OrderService,
    yarn: YarnService,
    parties: PartyService,
    actor: Actor,
    orderId: String,
    modifier: Modifier,
) {
    val order = orders.list(actor).first { it.id == orderId }
    val line = orders.line(actor, orderId)
    val party = parties.list(actor, "CUSTOMER").firstOrNull { it.id == order.partyId }
    val yarns = yarn.receipts(actor).filter { it.orderId == orderId }
    val deliveries = orders.deliveryLines(actor, orderId)
    val deliveryUnit = bracketUnit(line?.unit.orEmpty())
    val purchase = order.kind == OrderKind.PURCHASE
    val rate = line?.rateAmount.orEmpty()
    val total = orders.billTotal(actor, orderId)
    val yarnBill = orders.yarnCost(actor, orderId)
    val bill = orders.invoiceTotal(actor, orderId)
    val yarnHeaders = if (purchase) {
        listOf(
            stringResource(Res.string.field_date),
            stringResource(Res.string.field_lot),
            stringResource(Res.string.column_qty),
            stringResource(Res.string.column_price),
            stringResource(Res.string.column_amount),
        )
    } else {
        listOf(
            stringResource(Res.string.field_date),
            stringResource(Res.string.field_lot),
            stringResource(Res.string.column_qty),
            stringResource(Res.string.column_description),
        )
    }
    val returns = orders.yarnReturns(actor, orderId)
    val returnedQuantity = orders.amountTotal(returns.map { it.quantity })
    val yarnRows = yarns.map { receipt ->
        val description = listOfNotNull(receipt.yarnType, receipt.count, receipt.color, receipt.quality, receipt.form)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (purchase) {
            val amount = if (receipt.priceAmount.isBlank()) "" else orders.price(receipt.quantity, receipt.priceAmount).orEmpty()
            listOf(receipt.receivedOn, listOf(receipt.lot, description).filter { it.isNotBlank() }.joinToString("\n"), measured(receipt.quantity, "kg"), receipt.priceAmount, amount)
        } else {
            listOf(receipt.receivedOn, receipt.lot, measured(receipt.quantity, "kg"), description)
        }
    } + if (purchase) {
        emptyList()
    } else {
        returns.map { entry ->
            listOf(entry.returnedOn, entry.lot, measured("-${entry.quantity}", "kg"), stringResource(Res.string.invoice_yarn_returned))
        }
    }
    val yarnQuantity = orders.amountTotal(yarns.map { it.quantity })
    val yarnNet = orders.amountDifference(yarnQuantity, returnedQuantity)
    val yarnTotal = if (purchase) {
        listOf("", stringResource(Res.string.invoice_total), measured(yarnQuantity, "kg"), "", yarnBill.orEmpty())
    } else {
        listOf("", stringResource(Res.string.invoice_total), measured(yarnNet, "kg"), "")
    }
    val weights = deliveries.map { it.second }.filter { it.isNotBlank() }
    val deliveryRows = deliveries.map { (quantity, weight) ->
        listOf(
            measured(quantity, deliveryUnit),
            measured(weight, "kg"),
            rate,
            if (rate.isBlank()) "" else orders.price(quantity, rate).orEmpty(),
        )
    }
    val deliveryTotal = listOf(
        measured(orders.amountTotal(deliveries.map { it.first }), deliveryUnit),
        if (weights.isEmpty()) "" else measured(orders.amountTotal(weights), "kg"),
        stringResource(Res.string.invoice_total),
        total.orEmpty(),
    )
    val completedJob = !purchase && orders.stage(order, orders.jobs(actor, orderId)) == "COMPLETED"
    val variance = orders.jobWorkVariance(actor, orderId)
    val varianceHeaders = listOf(
        stringResource(Res.string.invoice_yarn_received),
        stringResource(Res.string.invoice_delivered_weight),
        stringResource(Res.string.invoice_difference),
        stringResource(Res.string.field_allowance),
    )
    val varianceRows = if (variance == null) {
        emptyList()
    } else {
        listOf(
            listOf(
                measured(orders.amountDifference(variance.received, variance.returned), "kg"),
                measured(variance.deliveredWeight, "kg"),
                measured(variance.difference, "kg"),
                "${variance.allowedPercent}%",
            ),
        )
    }
    val deduction = variance?.deduction
    val excessRows = if (variance != null && deduction != null && deduction != "0") {
        listOf(
            listOf(stringResource(Res.string.invoice_excess), measured(variance.excess, "kg"), deduction),
            listOf(stringResource(Res.string.invoice_total), "", bill.orEmpty()),
        )
    } else {
        emptyList()
    }
    val varianceNote = when {
        variance == null -> ""
        deduction == "0" -> stringResource(Res.string.invoice_within)
        deduction == null -> stringResource(Res.string.invoice_yarn_price_missing)
        else -> stringResource(Res.string.invoice_outside)
    }
    val print = rememberInvoicePrinter()
    val title = stringResource(Res.string.action_invoice)
    val deliveryHeaders = listOf(
        stringResource(Res.string.column_qty),
        stringResource(Res.string.column_weight),
        stringResource(Res.string.field_order_rate),
        stringResource(Res.string.column_amount),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).pageScroll(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PageText(title, style = FactoryType.screenTitle)
                PillButton(stringResource(Res.string.action_print), Action) {
                    val document = invoiceDocument(
                        title, party?.name.orEmpty(), order, line, yarnHeaders, yarnRows, yarnTotal,
                        deliveryHeaders,
                        deliveryRows + listOf(deliveryTotal),
                        varianceHeaders, varianceRows, excessRows, varianceNote,
                        if (purchase) bill else null,
                    )
                    print("$title ${order.reference}", document.first, document.second)
                }
            }
            InvoiceTable(
                listOf(
                    stringResource(Res.string.yarn_party),
                    stringResource(Res.string.field_reference),
                    stringResource(Res.string.field_order_date),
                    stringResource(Res.string.field_due_date),
                ),
                listOf(listOf(party?.name.orEmpty(), order.reference, order.orderedOn, order.dueOn)),
            )
            if (line != null) {
                InvoiceTable(
                    listOf(
                        stringResource(Res.string.field_product),
                        stringResource(Res.string.column_qty),
                        stringResource(Res.string.field_order_rate),
                    ),
                    listOf(listOf(line.product, line.quantity, line.rateAmount.ifBlank { "—" })),
                )
            }
            PageText(stringResource(Res.string.section_yarn), style = FactoryType.section)
            if (yarnRows.isEmpty()) {
                PageText(stringResource(Res.string.empty_invoice_yarn), style = FactoryType.body)
            } else {
                InvoiceTable(yarnHeaders, yarnRows + listOf(yarnTotal))
            }
            if (purchase && yarns.any { it.priceAmount.isBlank() }) {
                PageText(stringResource(Res.string.invoice_yarn_price_missing), style = FactoryType.meta)
            }
            PageText(stringResource(Res.string.section_delivery), style = FactoryType.section)
            if (deliveryRows.isEmpty()) {
                PageText(stringResource(Res.string.empty_invoice_deliveries), style = FactoryType.body)
            } else {
                InvoiceTable(deliveryHeaders, deliveryRows + listOf(deliveryTotal))
            }
            if (rate.isBlank()) PageText(stringResource(Res.string.invoice_rate_missing), style = FactoryType.meta)
            if (completedJob && variance == null) {
                val message = when {
                    order.allowedVariance.isBlank() -> stringResource(Res.string.invoice_variance_missing)
                    deliveries.isEmpty() || deliveries.any { it.second.isBlank() } -> stringResource(Res.string.invoice_weight_missing)
                    yarns.any { it.priceAmount.isBlank() } -> stringResource(Res.string.invoice_yarn_price_missing)
                    else -> null
                }
                if (message != null) PageText(message, style = FactoryType.meta)
            }
            if (varianceRows.isNotEmpty()) {
                InvoiceTable(varianceHeaders, varianceRows)
                if (varianceNote.isNotBlank()) PageText(varianceNote, style = FactoryType.meta)
                if (excessRows.isNotEmpty()) {
                    InvoiceTable(
                        listOf(
                            "",
                            stringResource(Res.string.column_weight),
                            stringResource(Res.string.column_amount),
                        ),
                        excessRows,
                    )
                }
            }
            if (purchase) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PageText(stringResource(Res.string.invoice_total), style = FactoryType.section)
                    PageText(bill.orEmpty(), style = FactoryType.section)
                }
            }
        }
    }
}

@Composable
private fun InvoiceTable(headers: List<String>, rows: List<List<String>>) {
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard(),
    ) {
        InvoiceRow(headers, header = true)
        rows.forEach { InvoiceRow(it, header = false) }
    }
    }
}

@Composable
private fun InvoiceRow(cells: List<String>, header: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Line)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        cells.forEach { cell ->
            PageText(
                cell,
                style = if (header) FactoryType.caption else FactoryType.meta.copy(color = Ink),
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun invoiceDocument(
    title: String,
    party: String,
    order: CustomerOrder,
    line: factory.ops.domain.orders.OrderLine?,
    yarnHeaders: List<String>,
    yarnRows: List<List<String>>,
    yarnTotal: List<String>,
    deliveryHeaders: List<String>,
    deliveryRows: List<List<String>>,
    varianceHeaders: List<String>,
    varianceRows: List<List<String>>,
    excessRows: List<List<String>>,
    varianceNote: String,
    bill: String?,
): Pair<String, String> {
    val plain = buildString {
        appendLine(title)
        appendLine("$party  ${order.reference}  ${order.orderedOn}  ${order.dueOn}")
        if (line != null) appendLine("${line.product}  ${line.quantity}  ${line.rateAmount}")
        appendLine("Yarn")
        appendLine(yarnHeaders.joinToString("  "))
        yarnRows.forEach { appendLine(it.joinToString("  ")) }
        appendLine(yarnTotal.joinToString("  "))
        appendLine("Delivery")
        appendLine(deliveryHeaders.joinToString("  "))
        deliveryRows.forEach { appendLine(it.joinToString("  ")) }
        if (varianceRows.isNotEmpty()) {
            appendLine(varianceHeaders.joinToString("  "))
            varianceRows.forEach { appendLine(it.joinToString("  ")) }
            if (varianceNote.isNotBlank()) appendLine(varianceNote)
            excessRows.forEach { appendLine(it.joinToString("  ")) }
        }
        if (bill != null) appendLine(bill)
    }
    fun table(rows: List<List<String>>) = rows.joinToString("") { row ->
        "<tr>${row.joinToString("") { "<td>${it.escapeHtml().replace("\n", "<br>")}</td>" }}</tr>"
    }
    val yarnHead = yarnHeaders.joinToString("") { "<th>${it.escapeHtml()}</th>" }
    val deliveryHead = deliveryHeaders.joinToString("") { "<th>${it.escapeHtml()}</th>" }
    val billRow = if (bill == null) "" else "<h2>Total</h2><p>${bill.escapeHtml()}</p>"
    val html = """
        <html><head><meta charset="utf-8">
        <style>
        body { font-family: sans-serif; color: #1A1A1A; }
        h1 { font-size: 22px; }
        table { width: 100%; border-collapse: collapse; margin: 12px 0 20px; }
        th, td { border: 1px solid #E7EEF5; padding: 8px; text-align: left; font-size: 14px; }
        th { color: #5C6B7A; font-weight: 600; }
        </style></head><body>
        <h1>${title.escapeHtml()}</h1>
        <table><tr><th>Party</th><th>Reference</th><th>Order date</th><th>Due date</th></tr>
        <tr><td>${party.escapeHtml()}</td><td>${order.reference.escapeHtml()}</td><td>${order.orderedOn}</td><td>${order.dueOn}</td></tr></table>
        <table><tr><th>Product</th><th>Qty</th><th>Order rate</th></tr>
        <tr><td>${line?.product.orEmpty().escapeHtml()}</td><td>${line?.quantity.orEmpty()}</td><td>${line?.rateAmount.orEmpty().escapeHtml()}</td></tr></table>
        <h2>Yarn</h2>
        <table><tr>$yarnHead</tr>${table(yarnRows + listOf(yarnTotal))}</table>
        <h2>Delivery</h2>
        <table><tr>$deliveryHead</tr>${table(deliveryRows)}</table>
        ${if (varianceRows.isEmpty()) "" else "<table><tr>${varianceHeaders.joinToString("") { "<th>${it.escapeHtml()}</th>" }}</tr>${table(varianceRows)}</table>"}
        ${if (varianceNote.isBlank()) "" else "<p>${varianceNote.escapeHtml()}</p>"}
        ${if (excessRows.isEmpty()) "" else "<table>${table(excessRows)}</table>"}
        $billRow
        </body></html>
    """.trimIndent()
    return html to plain
}

private fun measured(quantity: String, unit: String): String =
    if (quantity.isBlank() || unit.isBlank()) quantity else "$quantity ($unit)"

private fun bracketUnit(unit: String): String = when (unit) {
    OrderUnit.METERS -> "m"
    OrderUnit.FEET -> "ft"
    OrderUnit.PIECES -> "piece"
    "kg" -> "kg"
    else -> unit
}

private fun String.escapeHtml(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

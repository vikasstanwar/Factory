package factory.ops.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import factory.ops.ui.components.pageScroll
import factory.ops.ui.components.PageText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyDetails
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.production.LoomService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.production.GramsLine
import factory.ops.domain.catalog.PartyRecord
import factory.ops.ui.components.ContactFields
import factory.ops.ui.components.DetailLine
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.PillButton
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import org.jetbrains.compose.resources.stringResource

@Composable
fun WorkersScreen(
    parties: PartyService,
    looms: LoomService,
    orders: OrderService,
    actor: Actor,
    canEdit: Boolean,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var postal by remember { mutableStateOf("") }
    var assigning by remember { mutableStateOf(false) }
    var endingId by remember { mutableStateOf<String?>(null) }
    var endReason by remember { mutableStateOf("") }
    var loomId by remember { mutableStateOf("") }
    var startsOn by remember { mutableStateOf("") }
    var endsOn by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    AppBackHandler(enabled = editing || selectedId != null) {
        error = null
        when {
            assigning -> assigning = false
            editing -> editing = false
            else -> selectedId = null
        }
    }
    fun details() = PartyDetails(phone = phone, address = address, city = city, region = region, postalCode = postal)
    fun clearForm() {
        name = ""
        phone = ""
        address = ""
        city = ""
        region = ""
        postal = ""
        contacts = emptyList()
        editingId = null
    }
    fun openEdit(worker: PartyRecord) {
        editing = true
        editingId = worker.id
        name = worker.name
        phone = worker.phone.orEmpty()
        address = worker.address.orEmpty()
        city = worker.city.orEmpty()
        region = worker.region.orEmpty()
        postal = worker.postalCode.orEmpty()
        contacts = parties.contacts(actor, worker.id).map { it.name to it.phone }
        error = null
    }
    val all = parties.list(actor, "WORKER")
    val rows = all.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val selected = all.firstOrNull { it.id == selectedId }
    val active = stringResource(Res.string.status_active)
    val inactive = stringResource(Res.string.status_inactive)
    val mappedLabel = stringResource(Res.string.tag_mapped)
    val assignedLabel = stringResource(Res.string.tag_assigned)
    val today = orders.today(actor)
    val orderJobs = orders.list(actor).flatMap { orders.jobs(actor, it.id) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).pageScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                editing -> {
                    LabeledField(stringResource(Res.string.field_name), name, { name = it; error = null })
                    LabeledField(stringResource(Res.string.field_phone), phone, { phone = it; error = null }, keyboard = KeyboardType.Phone)
                    LabeledField(stringResource(Res.string.field_address), address, { address = it; error = null })
                    LabeledField(stringResource(Res.string.field_city), city, { city = it; error = null })
                    LabeledField(stringResource(Res.string.field_region), region, { region = it; error = null })
                    LabeledField(stringResource(Res.string.field_postal), postal, { postal = it; error = null }, keyboard = KeyboardType.Number)
                    ContactFields(contacts) { contacts = it; error = null }
                }
                selected != null && assigning -> {
                    PageText(selected.name, style = FactoryType.screenTitle)
                    PageText(stringResource(Res.string.action_assign_loom), style = FactoryType.meta)
                    val assigned = looms.assignedLoomIds(actor)
                    val available = looms.list(actor).filter { it.status == "AVAILABLE" && it.id !in assigned }
                    if (available.isEmpty()) {
                        PageText(stringResource(Res.string.empty_unassigned_looms), style = FactoryType.body)
                    }
                    available.forEach { loom ->
                        ChoiceCard(loom.code, loom.loomType, loom.id == loomId) {
                            loomId = loom.id
                            error = null
                        }
                    }
                    DateRangeFields(startsOn, endsOn, { startsOn = it; error = null }, { endsOn = it; error = null })
                }
                selected != null -> {
                    PageText(selected.name, style = FactoryType.screenTitle)
                    PageText(if (selected.status == "ACTIVE") active else inactive, style = FactoryType.meta)
                    if (canEdit) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PillButton(stringResource(Res.string.action_edit), Action) { openEdit(selected) }
                        }
                    }
                    DetailLine(stringResource(Res.string.field_phone), selected.phone)
                    val phoneLabel = stringResource(Res.string.field_phone)
                    parties.contacts(actor, selected.id).forEach { extra ->
                        DetailLine(extra.name.ifBlank { phoneLabel }, extra.phone)
                    }
                    DetailLine(stringResource(Res.string.field_address), selected.address)
                    DetailLine(stringResource(Res.string.field_city), selected.city)
                    DetailLine(stringResource(Res.string.field_region), selected.region)
                    DetailLine(stringResource(Res.string.field_postal), selected.postalCode)
                    PageText(stringResource(Res.string.section_work), style = FactoryType.section)
                    val today = orders.today(actor)
                    val mapped = looms.assignmentsForWorker(actor, selected.id).sortedByDescending { it.startsOn }.let { if (revision < 0) emptyList() else it }
                    if (mapped.isEmpty()) {
                        PageText(stringResource(Res.string.empty_worker_work), style = FactoryType.body)
                    }
                    mapped.forEach { assignment ->
                        val loom = looms.list(actor).firstOrNull { it.id == assignment.loomId }
                        RecordCard(
                            reference = loom?.code ?: assignment.loomId,
                            status = "${assignment.startsOn} – ${assignment.endsOn}",
                            tone = StatusTone.Muted,
                            party = loom?.loomType.orEmpty(),
                            quantity = "",
                            unit = "",
                            onClick = {},
                        )
                        assignment.endReason?.takeIf { it.isNotBlank() }?.let { note ->
                            PageText(note, style = FactoryType.body)
                        }
                        if (canAssignLoom(actor) && assignment.endsOn >= today) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                PillButton(stringResource(Res.string.action_end_assignment), Bad) {
                                    endingId = assignment.id
                                    endReason = ""
                                    error = null
                                }
                            }
                        }
                    }
                    endingId?.let { assignmentId ->
                        EndAssignmentPrompt(
                            reason = endReason,
                            onReason = { endReason = it },
                            onDismiss = { endingId = null },
                            onConfirm = {
                                when (val result = looms.endAssignment(actor, assignmentId, endReason)) {
                                    is Outcome.Saved -> {
                                        endingId = null
                                        revision += 1
                                        error = null
                                    }
                                    is Outcome.Refused -> error = result.reason
                                }
                            },
                        )
                    }
                    val produced = orders.productionForWorker(actor, selected.id)
                    if (produced.isNotEmpty()) {
                        PageText(stringResource(Res.string.section_production), style = FactoryType.section)
                        produced.forEach { entry ->
                            val order = orders.list(actor).firstOrNull { it.id == entry.orderId }
                            val unit = when (entry.unit) {
                                ProductionUnit.METERS -> stringResource(Res.string.unit_meters)
                                ProductionUnit.PIECES -> stringResource(Res.string.unit_pieces)
                                else -> entry.unit
                            }
                            PageText(order?.reference.orEmpty(), style = FactoryType.body)
                            PageText(entry.workedOn, style = FactoryType.meta)
                            PageText("${entry.quantity} $unit", style = FactoryType.quantity)
                            if (!entry.weight.isNullOrBlank()) PageText("${entry.weight} ${stringResource(Res.string.unit_kg)}", style = FactoryType.meta)
                            GramsLine(entry.unit, entry.gramsPerUnit)
                            val payable = orders.payable(entry)
                            if (payable != null) PageText("${stringResource(Res.string.field_payable)} $payable", style = FactoryType.meta)
                        }
                    }
                    PageText(stringResource(Res.string.section_payments), style = FactoryType.section)
                    val payments = parties.paymentsForWorker(actor, selected.id)
                    if (payments.isEmpty()) {
                        PageText(stringResource(Res.string.empty_worker_payments), style = FactoryType.body)
                    }
                    payments.forEach { payment ->
                        RecordCard(
                            reference = payment.reference,
                            status = stringResource(Res.string.status_paid),
                            tone = StatusTone.Good,
                            party = payment.paidOn,
                            quantity = payment.amount,
                            unit = payment.currency,
                            onClick = {},
                        )
                    }
                    if (canEdit && selected.status == "ACTIVE") {
                        PageText(
                            stringResource(Res.string.action_assign_loom),
                            style = FactoryType.section.copy(color = Action),
                            modifier = Modifier.clickable {
                                assigning = true
                                loomId = ""
                                startsOn = ""
                                endsOn = ""
                                error = null
                            },
                        )
                    }
                }
                else -> {
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    if (rows.isEmpty()) {
                        PageText(stringResource(Res.string.empty_people), style = FactoryType.body)
                    }
                    rows.forEach { worker ->
                        val onLoom = worker.status == "ACTIVE" && looms.assignmentsForWorker(actor, worker.id).any {
                            it.startsOn <= today && today <= it.endsOn
                        }
                        val onOrder = onLoom && orderJobs.any {
                            it.workerId == worker.id && it.startsOn <= today && today <= it.endsOn
                        }
                        val tags = buildList {
                            if (onLoom) add(mappedLabel to StatusTone.Good)
                            if (onOrder) add(assignedLabel to StatusTone.Good)
                        }
                        RecordCard(
                            reference = worker.name,
                            status = if (worker.status == "ACTIVE") active else inactive,
                            tone = if (worker.status == "ACTIVE") StatusTone.Good else StatusTone.Muted,
                            party = worker.phone.orEmpty(),
                            quantity = "",
                            unit = "",
                            onClick = { selectedId = worker.id; error = null },
                            tags = tags,
                        )
                    }
                }
            }
            if (error != null) {
                PageText(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        if (canEdit) {
        val label = when {
            assigning || editing -> stringResource(Res.string.action_save)
            selected?.status == "ACTIVE" -> stringResource(Res.string.action_deactivate)
            selected != null -> stringResource(Res.string.action_back)
            else -> stringResource(Res.string.action_add)
        }
        val canSaveAssignment = loomId.isNotBlank() && startsOn.isNotBlank() && endsOn.isNotBlank()
        RegisterAction(label, enabled = if (assigning) canSaveAssignment else !editing || name.isNotBlank()) {
            error = null
            when {
                assigning && selected != null -> when (val result = looms.assignWorker(actor, selected.id, loomId, startsOn, endsOn)) {
                    is Outcome.Saved -> {
                        assigning = false
                        loomId = ""
                        startsOn = ""
                        endsOn = ""
                    }
                    is Outcome.Refused -> error = result.reason
                }
                editing -> {
                    val currentId = editingId
                    val result = if (currentId == null) {
                        parties.registerWorker(actor, name, details(), contacts)
                    } else {
                        parties.updateWorker(actor, currentId, name, details(), contacts)
                    }
                    when (result) {
                        is Outcome.Saved -> {
                            editing = false
                            clearForm()
                            selectedId = result.value.id
                        }
                        is Outcome.Refused -> error = result.reason
                    }
                }
                selected?.status == "ACTIVE" -> when (val result = parties.deactivateWorker(actor, selected.id)) {
                    is Outcome.Saved -> selectedId = result.value.id
                    is Outcome.Refused -> error = result.reason
                }
                selected != null -> selectedId = null
                else -> {
                    editing = true
                    clearForm()
                }
            }
        }
        }
    }
}

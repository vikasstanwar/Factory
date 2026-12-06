package factory.ops.ui.master

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.OrderService
import factory.ops.domain.production.LoomService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.admin.ChoiceCard
import factory.ops.ui.admin.DateRangeFields
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.production.ProductionEntry
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoomBoardScreen(looms: LoomService, parties: PartyService, orders: OrderService, actor: Actor, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var loomId by remember { mutableStateOf("") }
    var workerId by remember { mutableStateOf("") }
    var startsOn by remember { mutableStateOf("") }
    var endsOn by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val available = stringResource(Res.string.status_available)
    val down = stringResource(Res.string.status_down)
    val retired = stringResource(Res.string.status_retired)
    val assignedLabel = stringResource(Res.string.tag_assigned)
    val unassignedLabel = stringResource(Res.string.tag_unassigned)
    val today = orders.today(actor)
    val workers = parties.list(actor, "WORKER").filter { it.status == "ACTIVE" }
    val machines = looms.list(actor).filter { loom ->
        val names = looms.assignmentsForLoom(actor, loom.id)
            .filter { it.startsOn <= today && today <= it.endsOn }
            .map { assignment -> workers.firstOrNull { it.id == assignment.workerId }?.name.orEmpty() }
        val needle = query.trim()
        needle.isEmpty() || loom.code.contains(needle, ignoreCase = true) ||
            loom.loomType.contains(needle, ignoreCase = true) || names.any { it.contains(needle, ignoreCase = true) }
    }
    val selected = machines.firstOrNull { it.id == loomId }
    AppBackHandler(enabled = recording || loomId.isNotBlank()) {
        if (recording) recording = false else {
            loomId = ""
            workerId = ""
            error = null
        }
    }
    if (recording) {
        ProductionEntry(orders, parties, looms, actor, modifier) { recording = false }
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected == null) {
                SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                if (machines.isEmpty()) {
                    Text(stringResource(Res.string.empty_registered_looms), style = FactoryType.body)
                }
                machines.forEach { loom ->
                    val covering = looms.assignmentsForLoom(actor, loom.id)
                        .filter { it.startsOn <= today && today <= it.endsOn }
                    val held = covering.isNotEmpty()
                    val names = covering.map { assignment ->
                        workers.firstOrNull { it.id == assignment.workerId }?.name ?: assignment.workerId
                    }
                    val tone = when (loom.status) {
                        "DOWN" -> StatusTone.Hold
                        "RETIRED" -> StatusTone.Muted
                        else -> StatusTone.Good
                    }
                    RecordCard(
                        reference = loom.code,
                        status = when (loom.status) {
                            "DOWN" -> down
                            "RETIRED" -> retired
                            else -> available
                        },
                        tone = tone,
                        party = loom.loomType,
                        quantity = "",
                        unit = "",
                        onClick = {
                            if (loom.status == "AVAILABLE") {
                                loomId = loom.id
                                error = null
                            }
                        },
                        tag = if (held) assignedLabel else unassignedLabel,
                        tagTone = if (held) StatusTone.Good else StatusTone.Muted,
                    )
                    if (held) {
                        Text(
                            covering.mapIndexed { index, assignment ->
                                "${names[index]}  ${assignment.startsOn} – ${assignment.endsOn}"
                            }.joinToString(" · "),
                            style = FactoryType.meta,
                        )
                    }
                }
            } else {
                Text(selected.code, style = FactoryType.screenTitle)
                Text(selected.loomType, style = FactoryType.meta)
                if (workers.isEmpty()) {
                    Text(stringResource(Res.string.empty_people), style = FactoryType.body)
                }
                workers.forEach { worker ->
                    ChoiceCard(worker.name, worker.phone.orEmpty(), worker.id == workerId) {
                        workerId = worker.id
                        error = null
                    }
                }
                DateRangeFields(startsOn, endsOn, { startsOn = it; error = null }, { endsOn = it; error = null })
                looms.assignmentsForLoom(actor, selected.id).forEach { assignment ->
                    val worker = workers.firstOrNull { it.id == assignment.workerId }
                    Text("${worker?.name ?: assignment.workerId}  ${assignment.startsOn} – ${assignment.endsOn}", style = FactoryType.meta)
                }
            }
            if (error != null) {
                Text(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        if (selected == null) {
            RegisterAction(stringResource(Res.string.action_add_production), enabled = true) { recording = true }
        } else {
            RegisterAction(
                stringResource(Res.string.action_save),
                enabled = workerId.isNotBlank() && startsOn.isNotBlank() && endsOn.isNotBlank(),
            ) {
                error = null
                when (val result = looms.assignWorker(actor, workerId, selected.id, startsOn, endsOn)) {
                    is Outcome.Saved -> {
                        workerId = ""
                        startsOn = ""
                        endsOn = ""
                    }
                    is Outcome.Refused -> error = result.reason
                }
            }
        }
    }
}

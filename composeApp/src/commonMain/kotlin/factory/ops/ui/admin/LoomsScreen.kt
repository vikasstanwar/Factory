package factory.ops.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.LoomRecord
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.production.LoomService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.components.FilterChips
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.SearchField
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoomsScreen(looms: LoomService, parties: PartyService, actor: Actor, canEdit: Boolean, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var number by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var catalog by remember { mutableStateOf<LoomCatalog?>(null) }
    var catalogFailed by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        catalog = loadLoomCatalog()
        catalogFailed = catalog == null
    }
    AppBackHandler(enabled = editing || selectedId != null) {
        error = null
        if (editing) editing = false else selectedId = null
    }
    val all = looms.list(actor)
    val assigned = looms.assignedLoomIds(actor)
    val assignedLabel = stringResource(Res.string.tag_assigned)
    val unassignedLabel = stringResource(Res.string.tag_unassigned)
    val rows = all.filter { it.code.contains(query.trim(), ignoreCase = true) || it.loomType.contains(query.trim(), ignoreCase = true) }
    val selected = all.firstOrNull { it.id == selectedId }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                editing -> LoomEntry(
                    catalog = catalog,
                    failed = catalogFailed,
                    number = number,
                    onNumber = { number = it; error = null },
                    category = category,
                    group = group,
                    type = type,
                    onCategory = {
                        category = it
                        group = ""
                        type = ""
                        error = null
                    },
                    onGroup = {
                        group = it
                        type = ""
                        error = null
                    },
                    onType = { type = it; error = null },
                )
                selected != null -> LoomDetail(
                    looms,
                    parties,
                    actor,
                    selected,
                    catalog,
                    onError = { error = it },
                    onChanged = { selectedId = it },
                )
                else -> {
                    Text(
                        "${looms.loomCount(actor)} ${stringResource(Res.string.loom_count_unit)}",
                        style = FactoryType.meta,
                    )
                    SearchField(query, { query = it }, stringResource(Res.string.search_hint))
                    if (rows.isEmpty()) {
                        Text(stringResource(Res.string.empty_looms), style = FactoryType.body)
                    }
                    rows.forEach { loom ->
                        val held = loom.id in assigned
                        RecordCard(
                            reference = loom.code,
                            status = loomStatus(loom.status),
                            tone = loomTone(loom.status),
                            party = loom.loomType,
                            quantity = "",
                            unit = "",
                            onClick = { selectedId = loom.id; error = null },
                            tag = if (held) assignedLabel else unassignedLabel,
                            tagTone = if (held) StatusTone.Good else StatusTone.Muted,
                        )
                    }
                }
            }
            if (error != null) {
                Text(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
            }
        }
        if (canEdit) {
        val label = when {
            editing -> stringResource(Res.string.action_save)
            selected?.status == "RETIRED" -> stringResource(Res.string.action_back)
            selected != null -> stringResource(Res.string.action_retire)
            else -> stringResource(Res.string.action_add)
        }
        RegisterAction(label, enabled = !editing || (number.isNotBlank() && type.isNotBlank())) {
            error = null
            when {
                editing -> when (val result = looms.registerLoom(actor, number, type)) {
                    is Outcome.Saved -> {
                        editing = false
                        number = ""
                        category = ""
                        group = ""
                        type = ""
                        selectedId = result.value.id
                    }
                    is Outcome.Refused -> error = result.reason
                }
                selected != null && selected.status != "RETIRED" -> when (val result = looms.setLoomStatus(actor, selected.id, "RETIRED")) {
                    is Outcome.Saved -> selectedId = result.value.id
                    is Outcome.Refused -> error = result.reason
                }
                selected != null -> selectedId = null
                else -> {
                    editing = true
                    number = ""
                    category = ""
                    group = ""
                    type = ""
                }
            }
        }
        }
    }
}

@Composable
private fun LoomEntry(
    catalog: LoomCatalog?,
    failed: Boolean,
    number: String,
    onNumber: (String) -> Unit,
    category: String,
    group: String,
    type: String,
    onCategory: (String) -> Unit,
    onGroup: (String) -> Unit,
    onType: (String) -> Unit,
) {
    if (failed) {
        Text(stringResource(Res.string.loom_catalog_missing), style = FactoryType.meta.copy(color = Bad))
        return
    }
    val categories = catalog?.categories.orEmpty()
    val groups = categories.firstOrNull { it.name == category }?.groups.orEmpty()
    val types = groups.firstOrNull { it.name == group }?.types.orEmpty()
    LabeledField(stringResource(Res.string.field_loom_number), number, onNumber)
    Text(stringResource(Res.string.field_loom_category), style = FactoryType.meta)
    FilterChips(categories.map { it.name }, category, onCategory)
    if (category.isNotBlank()) {
        Text(stringResource(Res.string.field_loom_group), style = FactoryType.meta)
        FilterChips(groups.map { it.name }, group, onGroup)
    }
    if (group.isNotBlank()) {
        Text(stringResource(Res.string.field_loom_type), style = FactoryType.meta)
        types.forEach { option ->
            TypeChoice(option, option.name == type) { onType(option.name) }
        }
    }
}

@Composable
private fun TypeChoice(option: LoomTypeOption, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, if (selected) Action else Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(option.name, style = FactoryType.section.copy(color = if (selected) Action else Ink))
        Text(option.description, style = FactoryType.meta)
    }
}

@Composable
private fun LoomDetail(
    looms: LoomService,
    parties: PartyService,
    actor: Actor,
    loom: LoomRecord,
    catalog: LoomCatalog?,
    onError: (String?) -> Unit,
    onChanged: (String) -> Unit,
) {
    val description = catalog?.findType(loom.loomType)?.description
    Text(loom.code, style = FactoryType.screenTitle)
    Text(loomStatus(loom.status), style = FactoryType.meta)
    Text(loom.loomType, style = FactoryType.body)
    if (!description.isNullOrBlank()) {
        Text(description, style = FactoryType.meta)
    }
    Text(stringResource(Res.string.link_workers), style = FactoryType.section)
    val mapped = looms.assignmentsForLoom(actor, loom.id)
    val workers = parties.list(actor, "WORKER")
    if (mapped.isEmpty()) {
        Text(stringResource(Res.string.empty_loom_workers), style = FactoryType.body)
    }
    mapped.forEach { assignment ->
        val worker = workers.firstOrNull { it.id == assignment.workerId }
        Text(worker?.name ?: assignment.workerId, style = FactoryType.body)
        Text("${assignment.startsOn} – ${assignment.endsOn}", style = FactoryType.meta)
    }
    if (loom.status == "AVAILABLE") {
        Text(
            stringResource(Res.string.action_mark_down),
            style = FactoryType.section.copy(color = Action),
            modifier = Modifier.clickable {
                when (val result = looms.setLoomStatus(actor, loom.id, "DOWN")) {
                    is Outcome.Saved -> onChanged(result.value.id)
                    is Outcome.Refused -> onError(result.reason)
                }
            },
        )
    }
    if (loom.status == "DOWN") {
        Text(
            stringResource(Res.string.action_mark_available),
            style = FactoryType.section.copy(color = Action),
            modifier = Modifier.clickable {
                when (val result = looms.setLoomStatus(actor, loom.id, "AVAILABLE")) {
                    is Outcome.Saved -> onChanged(result.value.id)
                    is Outcome.Refused -> onError(result.reason)
                }
            },
        )
    }
}

@Composable
private fun loomStatus(status: String): String = stringResource(
    when (status) {
        "AVAILABLE" -> Res.string.status_available
        "DOWN" -> Res.string.status_down
        else -> Res.string.status_retired
    },
)

@OptIn(ExperimentalResourceApi::class)
private suspend fun loadLoomCatalog(): LoomCatalog? = try {
    parseLoomCatalog(Res.readBytes("files/loom-catalog.yaml").decodeToString())
} catch (_: Exception) {
    null
}

private fun loomTone(status: String): StatusTone = when (status) {
    "AVAILABLE" -> StatusTone.Good
    "DOWN" -> StatusTone.Hold
    else -> StatusTone.Muted
}

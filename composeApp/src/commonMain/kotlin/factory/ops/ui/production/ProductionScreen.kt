package factory.ops.ui.production

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import factory.ops.domain.catalog.Actor
import factory.ops.domain.catalog.Outcome
import factory.ops.domain.catalog.PartyService
import factory.ops.domain.orders.DailyProduction
import factory.ops.domain.orders.OrderService
import factory.ops.domain.orders.ProductionResult
import factory.ops.domain.orders.ProductionUnit
import factory.ops.domain.orders.WorkerRateBasis
import factory.ops.domain.production.LoomService
import factory.ops.ui.AppBackHandler
import factory.ops.ui.admin.ChoiceCard
import factory.ops.ui.admin.DateField
import factory.ops.ui.components.FilterChips
import factory.ops.ui.components.LabeledField
import factory.ops.ui.components.RecordCard
import factory.ops.ui.components.RegisterAction
import factory.ops.ui.components.StatusTone
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.theme.Bad
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Good
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProductionScreen(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
) {
    var recording by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    val rows = orders.production(actor).let { if (revision < 0) emptyList() else it }
    AppBackHandler(enabled = recording) { recording = false }
    if (recording) {
        ProductionEntry(orders, parties, looms, actor, modifier) {
            recording = false
            revision += 1
        }
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (rows.isEmpty()) {
                Text(stringResource(Res.string.empty_production_recorded), style = FactoryType.body)
            }
            rows.forEach { entry -> ProductionStatus(orders, parties, looms, actor, entry) }
        }
        RegisterAction(stringResource(Res.string.action_record_production), enabled = true) { recording = true }
    }
}

@Composable
fun ProductionEntry(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    modifier: Modifier = Modifier,
    onSaved: () -> Unit = {},
) {
    var jobId by remember { mutableStateOf("") }
    var workedOn by remember { mutableStateOf(orders.today(actor)) }
    var quantity by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var disposition by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val meters = stringResource(Res.string.unit_meters)
    val pieces = stringResource(Res.string.unit_pieces)
    val good = stringResource(Res.string.field_good)
    val rejected = stringResource(Res.string.field_rejected)
    val rework = stringResource(Res.string.field_rework)
    val jobs = orders.assignments(actor)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.field_loom_number), style = FactoryType.meta)
            if (jobs.isEmpty()) {
                Text(stringResource(Res.string.empty_production_jobs), style = FactoryType.body)
            }
            jobs.forEach { job ->
                val order = orders.list(actor).firstOrNull { it.id == job.orderId }
                val worker = parties.list(actor, "WORKER").firstOrNull { it.id == job.workerId }
                val loom = looms.list(actor).firstOrNull { it.id == job.loomId }
                ChoiceCard(
                    title = "${order?.reference.orEmpty()} · ${loom?.code.orEmpty()}",
                    subtitle = "${worker?.name.orEmpty()} · ${job.rateAmount} ${rateBasisLabel(job.rateBasis)}",
                    selected = job.id == jobId,
                ) { jobId = job.id; error = null }
            }
            DateField(stringResource(Res.string.field_work_date), workedOn) { workedOn = it; error = null }
            LabeledField(stringResource(Res.string.field_quantity), quantity, { quantity = it; error = null }, keyboard = KeyboardType.Decimal)
            LabeledField(stringResource(Res.string.field_weight), weight, { weight = it; error = null }, keyboard = KeyboardType.Decimal)
            GramsLine(unit, orders.gramsPerUnit(quantity, unit, weight))
            Text(stringResource(Res.string.field_unit), style = FactoryType.meta)
            FilterChips(listOf(meters, pieces), unitLabel(unit, meters, pieces)) { label ->
                unit = if (label == meters) ProductionUnit.METERS else ProductionUnit.PIECES
                error = null
            }
            Text(stringResource(Res.string.field_result), style = FactoryType.meta)
            FilterChips(listOf(good, rejected, rework), resultLabel(disposition, good, rejected, rework)) { label ->
                disposition = when (label) {
                    rejected -> ProductionResult.REJECTED
                    rework -> ProductionResult.REWORK
                    else -> ProductionResult.GOOD
                }
                error = null
            }
            ProductionImageField(image) { image = it; error = null }
            if (error != null) Text(error.orEmpty(), style = FactoryType.meta.copy(color = Bad))
        }
        RegisterAction(
            stringResource(Res.string.action_record_production),
            enabled = jobId.isNotBlank() && workedOn.isNotBlank() && quantity.isNotBlank() && unit.isNotBlank() && disposition.isNotBlank(),
        ) {
            when (val result = orders.recordProduction(actor, jobId, workedOn, quantity, unit, disposition, image, weight)) {
                is Outcome.Saved -> onSaved()
                is Outcome.Refused -> error = result.reason
            }
        }
    }
}

@Composable
fun ProductionToday(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    revision: Int = 0,
) {
    val today = orders.today(actor)
    val rows = orders.production(actor).filter { it.workedOn == today }.let { if (revision < 0) emptyList() else it }
    val meters = stringResource(Res.string.unit_meters)
    val pieces = stringResource(Res.string.unit_pieces)
    val good = stringResource(Res.string.field_good)
    val rejected = stringResource(Res.string.field_rejected)
    val rework = stringResource(Res.string.field_rework)
    Text(stringResource(Res.string.section_production), style = FactoryType.section)
    if (rows.isEmpty()) {
        Text(stringResource(Res.string.empty_production_today), style = FactoryType.body)
        return
    }
    rows.groupBy { it.workerId }.forEach { (workerId, entries) ->
        val worker = parties.list(actor, "WORKER").firstOrNull { it.id == workerId }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceWhite)
                .border(1.dp, Line, RoundedCornerShape(8.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(worker?.name.orEmpty(), style = FactoryType.section)
            entries.forEach { entry ->
                val order = orders.list(actor).firstOrNull { it.id == entry.orderId }
                val loom = looms.list(actor).firstOrNull { it.id == entry.loomId }
                val tone = when (entry.disposition) {
                    ProductionResult.REJECTED -> Bad
                    ProductionResult.REWORK -> Hold
                    else -> Good
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${order?.reference.orEmpty()} · ${loom?.code.orEmpty()}", style = FactoryType.meta)
                    Text(resultLabel(entry.disposition, good, rejected, rework), style = FactoryType.meta.copy(color = tone))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    Text(entry.quantity, style = FactoryType.quantity)
                    Text(unitLabel(entry.unit, meters, pieces), style = FactoryType.body)
                }
                val gramsLabel = if (entry.unit == ProductionUnit.PIECES) {
                    stringResource(Res.string.grams_per_piece)
                } else {
                    stringResource(Res.string.grams_per_meter)
                }
                if (!entry.weight.isNullOrBlank() || !entry.gramsPerUnit.isNullOrBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (!entry.weight.isNullOrBlank()) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(Res.string.field_weight), style = FactoryType.meta)
                                Text(entry.weight.orEmpty(), style = FactoryType.body)
                            }
                        }
                        if (!entry.gramsPerUnit.isNullOrBlank()) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(gramsLabel, style = FactoryType.meta)
                                Text(entry.gramsPerUnit.orEmpty(), style = FactoryType.body)
                            }
                        }
                    }
                }
                val payable = orders.payable(entry)
                if (payable != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(Res.string.field_payable), style = FactoryType.meta)
                        Text(payable, style = FactoryType.section)
                    }
                }
            }
            if (entries.size > 1 && entries.any { orders.payable(it) != null }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(Res.string.field_payable), style = FactoryType.meta)
                    Text(orders.payableTotal(entries), style = FactoryType.section)
                }
            }
        }
    }
}

@Composable
private fun ProductionStatus(
    orders: OrderService,
    parties: PartyService,
    looms: LoomService,
    actor: Actor,
    entry: DailyProduction,
) {
    val worker = parties.list(actor, "WORKER").firstOrNull { it.id == entry.workerId }
    val order = orders.list(actor).firstOrNull { it.id == entry.orderId }
    val loom = looms.list(actor).firstOrNull { it.id == entry.loomId }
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
        status = resultLabel(entry.disposition, good, rejected, rework),
        tone = tone,
        party = "${worker?.name.orEmpty()} · ${entry.workedOn}",
        quantity = entry.quantity,
        unit = unitLabel(entry.unit, stringResource(Res.string.unit_meters), stringResource(Res.string.unit_pieces)),
        onClick = {},
    )
    if (!entry.weight.isNullOrBlank()) Text("${entry.weight} ${stringResource(Res.string.unit_kg)}", style = FactoryType.meta)
    GramsLine(entry.unit, entry.gramsPerUnit)
    val payable = orders.payable(entry)
    if (payable != null) {
        Text("${stringResource(Res.string.field_payable)} $payable", style = FactoryType.meta)
    }
}

@Composable
fun GramsLine(unit: String, grams: String?) {
    if (grams.isNullOrBlank()) return
    val label = if (unit == ProductionUnit.PIECES) {
        stringResource(Res.string.grams_per_piece)
    } else {
        stringResource(Res.string.grams_per_meter)
    }
    Text("$label $grams", style = FactoryType.quantity)
}

@Composable
private fun rateBasisLabel(basis: String): String = when (basis) {
    WorkerRateBasis.PER_METER -> stringResource(Res.string.basis_per_meter)
    WorkerRateBasis.PER_PIECE -> stringResource(Res.string.basis_per_piece)
    else -> basis
}

private fun unitLabel(unit: String, meters: String, pieces: String): String = when (unit) {
    ProductionUnit.METERS -> meters
    ProductionUnit.PIECES -> pieces
    else -> ""
}

private fun resultLabel(disposition: String, good: String, rejected: String, rework: String): String = when (disposition) {
    ProductionResult.GOOD -> good
    ProductionResult.REJECTED -> rejected
    ProductionResult.REWORK -> rework
    else -> ""
}

package factory.ops.ui.admin

import factory.ops.ui.components.raisedCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import factory.ops.ui.components.OnSurface
import factory.ops.ui.components.PageText
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import factory.ops.ui.resources.Res
import factory.ops.ui.resources.*
import factory.ops.ui.components.PillButton
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.SurfaceWhite
import org.jetbrains.compose.resources.stringResource

@Composable
fun DateField(label: String, value: String, onValue: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val picker = rememberDatePickerState()
    DateChoice(label, value, Modifier.fillMaxWidth()) { open = true }
    if (open) {
        LaunchedEffect(open) { picker.selectedDateMillis = isoToUtcMillis(value) }
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                PillButton(stringResource(Res.string.action_done), Action) {
                    picker.selectedDateMillis?.let { onValue(utcMillisToIso(it)) }
                    open = false
                }
            },
            dismissButton = {
                PillButton(stringResource(Res.string.action_cancel), InkMuted) { open = false }
            },
        ) {
            DatePicker(state = picker)
        }
    }
}

@Composable
fun DateRangeFields(
    start: String,
    end: String,
    onStart: (String) -> Unit,
    onEnd: (String) -> Unit,
) {
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }
    val picker = rememberDatePickerState()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DateChoice(stringResource(Res.string.field_start_date), start, Modifier.weight(1f)) { pickingStart = true }
        DateChoice(stringResource(Res.string.field_end_date), end, Modifier.weight(1f)) { pickingStart = false }
    }
    val which = pickingStart
    if (which != null) {
        LaunchedEffect(which) {
            picker.selectedDateMillis = isoToUtcMillis(if (which) start else end)
        }
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                PillButton(stringResource(Res.string.action_done), Action) {
                    picker.selectedDateMillis?.let { millis ->
                        val iso = utcMillisToIso(millis)
                        if (which) onStart(iso) else onEnd(iso)
                    }
                    pickingStart = null
                }
            },
            dismissButton = {
                PillButton(stringResource(Res.string.action_cancel), InkMuted) { pickingStart = null }
            },
        ) {
            DatePicker(state = picker)
        }
    }
}

@Composable
private fun DateChoice(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PageText(label, style = FactoryType.meta)
        PageText(
            text = value.ifBlank { stringResource(Res.string.date_hint) },
            style = FactoryType.body.copy(color = if (value.isBlank()) InkMuted else Ink),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceWhite)
                .border(1.dp, Line, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun ChoiceCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard(if (selected) Action else Line)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PageText(title, style = FactoryType.section.copy(color = if (selected) Action else Ink))
        if (subtitle.isNotBlank()) PageText(subtitle, style = FactoryType.meta)
    }
    }
}

private const val DAY_MILLIS = 86_400_000L

private fun isoToUtcMillis(iso: String): Long? {
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(iso.trim()) ?: return null
    val year = match.groupValues[1].toInt()
    val month = match.groupValues[2].toInt()
    val day = match.groupValues[3].toInt()
    if (month !in 1..12 || day !in 1..31) return null
    return civilToEpochDay(year, month, day) * DAY_MILLIS
}

private fun utcMillisToIso(millis: Long): String {
    val (year, month, day) = epochDayToCivil(floorDiv(millis, DAY_MILLIS))
    return "%04d-%02d-%02d".format(year, month, day)
}

private fun floorDiv(value: Long, divisor: Long): Long {
    val quotient = value / divisor
    val remainder = value % divisor
    return if (remainder != 0L && value < 0) quotient - 1 else quotient
}

private fun civilToEpochDay(year: Int, month: Int, day: Int): Long {
    val shifted = year.toLong() - if (month <= 2) 1 else 0
    val era = floorDiv(if (shifted >= 0) shifted else shifted - 399, 400)
    val yearOfEra = shifted - era * 400
    val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + day - 1
    val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
    return era * 146097 + dayOfEra - 719468
}

private fun epochDayToCivil(epochDay: Long): Triple<Int, Int, Int> {
    val shifted = epochDay + 719468
    val era = floorDiv(if (shifted >= 0) shifted else shifted - 146096, 146097)
    val dayOfEra = (shifted - era * 146097).toInt()
    val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
    val year = yearOfEra + era * 400
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val monthPart = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * monthPart + 2) / 5 + 1
    val month = monthPart + if (monthPart < 10) 3 else -9
    return Triple((year + if (month <= 2) 1 else 0).toInt(), month, day)
}

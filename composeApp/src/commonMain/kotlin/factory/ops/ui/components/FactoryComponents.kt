package factory.ops.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Chip
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.OnAction
import factory.ops.ui.theme.SurfaceWhite

enum class StatusTone { Good, Hold, Bad, Muted }

@Composable
fun FactoryScaffold(
    tabs: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    stickyLabel: String?,
    stickyEnabled: Boolean,
    stickyReason: String?,
    onSticky: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .background(factory.ops.ui.theme.Canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 16.dp),
            content = content,
        )
        if (stickyLabel != null) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (!stickyReason.isNullOrBlank()) {
                    Text(stickyReason, style = FactoryType.meta, modifier = Modifier.padding(bottom = 8.dp))
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    PillButton(stickyLabel, Action, stickyEnabled) { if (stickyEnabled) onSticky?.invoke() }
                }
            }
        }
        NavigationBar(containerColor = SurfaceWhite) {
            tabs.forEachIndexed { index, (label, icon) ->
                NavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = { androidx.compose.material3.Icon(icon, contentDescription = label) },
                    label = { Text(label, style = FactoryType.caption) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Action,
                        selectedTextColor = Action,
                        unselectedIconColor = InkMuted,
                        unselectedTextColor = InkMuted,
                        indicatorColor = Chip,
                    ),
                )
            }
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = FactoryType.body,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(placeholder, style = FactoryType.meta)
                }
                inner()
            }
        },
    )
}

@Composable
fun FilterChips(labels: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEach { label ->
            val active = label == selected
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Text(
                    text = label,
                    style = FactoryType.meta.copy(color = if (active) OnAction else Ink, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) Action else Chip)
                        .clickable { onSelect(label) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
fun RecordCard(
    reference: String,
    status: String,
    tone: StatusTone,
    party: String,
    quantity: String,
    unit: String,
    onClick: () -> Unit,
    tag: String = "",
    tagTone: StatusTone = StatusTone.Muted,
) {
    val statusColor = when (tone) {
        StatusTone.Good -> factory.ops.ui.theme.Good
        StatusTone.Hold -> Hold
        StatusTone.Bad -> factory.ops.ui.theme.Bad
        StatusTone.Muted -> InkMuted
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(reference, style = FactoryType.section)
            Text(status, style = FactoryType.meta.copy(color = statusColor))
        }
        if (party.isNotBlank()) {
            Text(party, style = FactoryType.meta)
        }
        if (tag.isNotBlank()) {
            val tagColor = when (tagTone) {
                StatusTone.Good -> factory.ops.ui.theme.Good
                StatusTone.Hold -> Hold
                StatusTone.Bad -> factory.ops.ui.theme.Bad
                StatusTone.Muted -> InkMuted
            }
            Text(
                tag,
                style = FactoryType.caption.copy(color = tagColor),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Chip)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (quantity.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                Text(quantity, style = FactoryType.quantity)
                if (unit.isNotBlank()) {
                    Text(unit, style = FactoryType.body)
                }
            }
        }
    }
}

@Composable
fun EmptyState(message: String, action: String, reason: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(message, style = FactoryType.body)
        Text(action, style = FactoryType.section.copy(color = InkMuted))
        Text(reason, style = FactoryType.meta)
    }
}

@Composable
fun SectionCard(title: String, body: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = FactoryType.section)
        body()
    }
}

@Composable
fun MenuTile(title: String, modifier: Modifier = Modifier, subtitle: String = "", onClick: () -> Unit) {
    Column(
        modifier
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = FactoryType.section)
        if (subtitle.isNotBlank()) Text(subtitle, style = FactoryType.meta)
    }
}

@Composable
fun PillButton(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Text(
            text = label,
            style = FactoryType.meta.copy(
                color = if (enabled) OnAction else InkMuted,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (enabled) color else Line)
                .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun RegisterAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        PillButton(label, Action, enabled, onClick)
    }
}

@Composable
fun PinPad(entered: Int, onDigit: (String) -> Unit, onDelete: () -> Unit, deleteLabel: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (index < entered) Ink else Line),
                )
            }
        }
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", deleteLabel)).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(Modifier.weight(1f).height(36.dp))
                    } else {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(SurfaceWhite)
                                    .border(1.dp, Line, RoundedCornerShape(50))
                                    .clickable { if (key == deleteLabel) onDelete() else onDigit(key) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(key, style = if (key == deleteLabel) FactoryType.meta else FactoryType.quantity)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricTile(title: String, quantity: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceWhite)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = FactoryType.meta)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            Text(quantity, style = FactoryType.quantity)
            if (unit.isNotBlank()) Text(unit, style = FactoryType.body)
        }
    }
}

@Composable
fun DetailLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = FactoryType.meta)
        Text(value, style = FactoryType.body)
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hidden: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String = "",
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = FactoryType.meta)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = FactoryType.body,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, style = FactoryType.meta)
                    }
                    inner()
                }
            },
            visualTransformation = if (hidden) {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            } else {
                androidx.compose.ui.text.input.VisualTransformation.None
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceWhite)
                .border(1.dp, Line, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp),
        )
    }
}

package factory.ops.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import factory.ops.ui.theme.Action
import factory.ops.ui.theme.Blue
import factory.ops.ui.theme.contrastColor
import factory.ops.ui.theme.Chip
import factory.ops.ui.theme.FactoryType
import factory.ops.ui.theme.Hold
import factory.ops.ui.theme.Ink
import factory.ops.ui.theme.InkMuted
import factory.ops.ui.theme.Line
import factory.ops.ui.theme.OnAction
import factory.ops.ui.theme.SurfaceWhite

enum class StatusTone { Good, Hold, Bad, Muted }

enum class BlueBand { Split, ThroughMenu }

class PageScroll(val state: ScrollState, val band: Dp)

val LocalPageScroll = compositionLocalOf<PageScroll?> { null }

enum class PageGround { Surface, Band }

class BandFrame(
    val viewportTopPx: Float,
    val bandHeightPx: Float,
    val scrollPx: Int,
    val contrast: Color,
)

val LocalPageGround = compositionLocalOf { PageGround.Surface }

val LocalBandFrame = compositionLocalOf<BandFrame?> { null }

@Composable
fun OnSurface(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPageGround provides PageGround.Surface, content = content)
}

@Composable
fun PageText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = FactoryType.body,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
) {
    val ground = LocalPageGround.current
    val frame = LocalBandFrame.current
    var topPx by remember { mutableFloatStateOf(Float.NaN) }
    var heightPx by remember { mutableIntStateOf(0) }
    val onBand = ground == PageGround.Band && frame != null && frame.bandHeightPx > 0f && run {
        if (topPx.isNaN()) return@run true
        val yInContent = topPx - frame.viewportTopPx + frame.scrollPx
        yInContent < frame.bandHeightPx && yInContent + heightPx > 0f
    }
    val bandColor = if (onBand && frame != null) frame.contrast else null
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier.onGloballyPositioned { coords ->
            val top = coords.positionInRoot().y
            if (top != topPx) topPx = top
            if (coords.size.height != heightPx) heightPx = coords.size.height
        },
        style = if (bandColor != null) style.copy(color = bandColor) else style,
        textAlign = textAlign,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
    )
}

@Composable
fun Modifier.pageScroll(): Modifier {
    val shared = LocalPageScroll.current
    val state = shared?.state ?: rememberScrollState()
    val band = shared?.band ?: 0.dp
    return if (band > 0.dp) verticalScroll(state).padding(bottom = band) else verticalScroll(state)
}

fun Modifier.raisedCard(border: Color = Line): Modifier =
    shadow(elevation = 8.dp, shape = RoundedCornerShape(8.dp))
        .clip(RoundedCornerShape(8.dp))
        .background(SurfaceWhite)
        .border(1.dp, border, RoundedCornerShape(8.dp))

@Composable
fun FactoryScaffold(
    tabs: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    stickyLabel: String?,
    stickyEnabled: Boolean,
    stickyReason: String?,
    onSticky: (() -> Unit)? = null,
    band: BlueBand = BlueBand.Split,
    scrollKey: Any = Unit,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val throughMenu = band == BlueBand.ThroughMenu
    val density = LocalDensity.current
    val pageScroll = remember(scrollKey) { ScrollState(0) }
    val headerPx = remember(scrollKey) { mutableIntStateOf(0) }
    val contentTopPx = remember(scrollKey) { mutableFloatStateOf(0f) }
    BoxWithConstraints(Modifier.fillMaxSize().background(SurfaceWhite).imePadding()) {
        val contentBluePx = with(density) {
            ((maxHeight * 0.40f).toPx() - headerPx.intValue).coerceAtLeast(0f)
        }
        val blueOffset = if (throughMenu) 0 else -pageScroll.value
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Blue)
                    .onGloballyPositioned { headerPx.intValue = it.size.height }
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            ) {
                header()
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onGloballyPositioned {
                        val top = it.positionInRoot().y
                        if (contentTopPx.floatValue != top) contentTopPx.floatValue = top
                    },
            ) {
                if (!throughMenu && contentBluePx > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(with(density) { contentBluePx.toDp() })
                            .offset { IntOffset(0, blueOffset) }
                            .background(Blue),
                    )
                }
                CompositionLocalProvider(
                    LocalPageScroll provides PageScroll(
                        pageScroll,
                        if (throughMenu) 0.dp else with(density) { contentBluePx.toDp() },
                    ),
                    LocalPageGround provides if (throughMenu) PageGround.Surface else PageGround.Band,
                    LocalBandFrame provides BandFrame(
                        contentTopPx.floatValue,
                        if (throughMenu) 0f else contentBluePx,
                        pageScroll.value,
                        Blue.contrastColor(),
                    ),
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp),
                        content = content,
                    )
                }
            }
            if (stickyLabel != null) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (!stickyReason.isNullOrBlank()) {
                        PageText(stickyReason, style = FactoryType.meta, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        PillButton(stickyLabel, Action, stickyEnabled) { if (stickyEnabled) onSticky?.invoke() }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(SurfaceWhite).padding(top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, (label, icon) ->
                    val selected = index == selectedIndex
                    val tint = if (selected) Action else InkMuted
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable { onSelect(index) }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
                        PageText(label, style = FactoryType.caption.copy(color = tint), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    OnSurface {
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
                    PageText(placeholder, style = FactoryType.meta)
                }
                inner()
            }
        },
    )
    }
}

@Composable
fun FilterChips(labels: List<String>, selected: String, onSelect: (String) -> Unit) {
    OnSurface {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEach { label ->
            val active = label == selected
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                PageText(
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
    tags: List<Pair<String, StatusTone>> = emptyList(),
) {
    val statusColor = when (tone) {
        StatusTone.Good -> factory.ops.ui.theme.Good
        StatusTone.Hold -> Hold
        StatusTone.Bad -> factory.ops.ui.theme.Bad
        StatusTone.Muted -> InkMuted
    }
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val chips = buildList {
            if (tag.isNotBlank()) add(tag to tagTone)
            addAll(tags)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageText(reference, style = FactoryType.section, modifier = Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageText(status, style = FactoryType.meta.copy(color = statusColor))
                chips.forEach { (label, chipTone) ->
                    val tagColor = when (chipTone) {
                        StatusTone.Good -> factory.ops.ui.theme.Good
                        StatusTone.Hold -> Hold
                        StatusTone.Bad -> factory.ops.ui.theme.Bad
                        StatusTone.Muted -> InkMuted
                    }
                    PageText(
                        label,
                        style = FactoryType.caption.copy(color = tagColor),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Chip)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (party.isNotBlank()) {
            PageText(party, style = FactoryType.meta)
        }
        if (quantity.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                PageText(quantity, style = FactoryType.quantity)
                if (unit.isNotBlank()) {
                    PageText(unit, style = FactoryType.body)
                }
            }
        }
    }
    }
}

@Composable
fun EmptyState(message: String, action: String, reason: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PageText(message, style = FactoryType.body)
        PageText(action, style = FactoryType.section.copy(color = InkMuted))
        PageText(reason, style = FactoryType.meta)
    }
}

@Composable
fun SectionCard(title: String, body: @Composable ColumnScope.() -> Unit) {
    OnSurface {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageText(title, style = FactoryType.section)
        body()
    }
    }
}

@Composable
fun MenuTile(title: String, modifier: Modifier = Modifier, subtitle: String = "", onClick: () -> Unit) {
    OnSurface {
    Column(
        modifier
            .heightIn(min = 96.dp)
            .raisedCard()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PageText(title, style = FactoryType.section)
        if (subtitle.isNotBlank()) PageText(subtitle, style = FactoryType.meta)
    }
    }
}

@Composable
fun PillButton(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    OnSurface {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        PageText(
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
}

@Composable
fun ActionButton(
    label: String,
    color: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OnSurface {
    PageText(
        text = label,
        textAlign = TextAlign.Center,
        style = FactoryType.body.copy(
            color = if (enabled) OnAction else InkMuted,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (enabled) color else Line)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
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
fun MetricTile(
    title: String,
    quantity: String,
    unit: String,
    modifier: Modifier = Modifier,
    titleColor: Color = InkMuted,
) {
    OnSurface {
    Column(
        modifier
            .heightIn(min = 96.dp)
            .raisedCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PageText(title, style = FactoryType.meta.copy(color = titleColor))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            PageText(quantity, style = FactoryType.quantity)
            if (unit.isNotBlank()) PageText(unit, style = FactoryType.body)
        }
    }
    }
}

@Composable
fun DetailLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PageText(label, style = FactoryType.meta)
        PageText(value, style = FactoryType.body)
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
    focusRequester: FocusRequester? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PageText(label, style = FactoryType.meta)
        OnSurface {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = FactoryType.body,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        PageText(placeholder, style = FactoryType.meta)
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
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        )
        }
    }
}

@Composable
fun DropdownField(
    label: String,
    open: Boolean,
    onOpen: () -> Unit,
    placeholder: String,
    empty: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PageText(label, style = FactoryType.meta)
        OptionMenu(open, onOpen, placeholder, empty, options, selectedId, onSelect)
    }
}

@Composable
fun OptionMenu(
    open: Boolean,
    onOpen: () -> Unit,
    placeholder: String,
    empty: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val selected = options.firstOrNull { it.first == selectedId }?.second
    OnSurface {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceWhite)
                    .border(1.dp, Line, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageText(
                    selected ?: placeholder,
                    style = FactoryType.body.copy(color = if (selected == null) InkMuted else Ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (open) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Line, RoundedCornerShape(8.dp)),
                ) {
                    if (options.isEmpty()) {
                        PageText(empty, Modifier.padding(12.dp), style = FactoryType.body)
                    }
                    options.forEach { (id, option) ->
                        val chosen = id == selectedId
                        PageText(
                            option,
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(if (chosen) Chip else SurfaceWhite)
                                .clickable {
                                    onSelect(id)
                                    onOpen()
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            style = FactoryType.body.copy(color = if (chosen) Action else Ink),
                        )
                    }
                }
            }
        }
    }


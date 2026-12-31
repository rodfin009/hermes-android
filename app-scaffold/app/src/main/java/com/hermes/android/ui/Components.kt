package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Press feedback: soft spring scale (0.94) instead of a stiff tween —
 * the tile "breathes" under the finger rather than snapping.
 */
@Composable
fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f), label = "pressScale"
    )
    return this.graphicsLayer(scaleX = scale, scaleY = scale)
}

/** Animated soft shadow: rests low, lifts while pressed. Surfaces only. */
@Composable
fun rememberPressElevation(
    interactionSource: MutableInteractionSource,
    rest: Dp = 1.dp,
    pressed: Dp = 6.dp
): Dp {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateDpAsState(
        if (isPressed) pressed else rest,
        spring(dampingRatio = 0.7f, stiffness = 300f), label = "pressElevation"
    ).value
}

/**
 * App backdrop: a subtle vertical gradient over the flat background plus two
 * soft radial glows (primary top-start, tertiary bottom-end). Never loud —
 * visible gradient, alpha up to 0.16 so text contrast is untouched.
 */
@Composable
fun Modifier.hermesBackdrop(): Modifier {
    val c = MaterialTheme.colorScheme
    val glowA = c.primary
    val light = c.background.luminance() > 0.5f
    val midAlpha = if (light) 0.05f else 0.22f
    val topAlpha = if (light) 0.03f else 0.09f
    return this.drawBehind {
        drawRect(c.background)
        val mid = Offset(size.width * 0.5f, size.height * 0.42f)
        drawRect(Brush.radialGradient(listOf(c.outline.copy(alpha = midAlpha), Color.Transparent), center = mid, radius = size.width * 0.95f))
        val top = Offset(size.width * 0.85f, 0f)
        drawRect(Brush.radialGradient(listOf(glowA.copy(alpha = topAlpha), Color.Transparent), center = top, radius = size.width * 1.1f))
    }
}

@Composable
private fun softBorder(): BorderStroke =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

@Composable
fun Modifier.appear(delayMillis: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(1f, tween(HermesMotion.ENTER_MS))
    }
    return this.graphicsLayer(alpha = progress.value, translationY = (1f - progress.value) * 28f)
}

@Composable
fun Appear(delayMillis: Int = 0, content: @Composable () -> Unit) {
    Box(Modifier.appear(delayMillis)) { content() }
}

@Composable
fun HermesIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
    iconRotation: Float = 0f,
    size: Dp = HermesIconSize.touchTarget,
    iconSize: Dp = HermesIconSize.standard
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        // Disabled fades content only: a transparent container must stay
        // transparent (copy(alpha=.38) turned it into a dark disc).
        color = when {
            enabled -> containerColor
            containerColor.alpha == 0f -> Color.Transparent
            else -> containerColor.copy(alpha = containerColor.alpha * 0.38f)
        },
        contentColor = contentColor, interactionSource = interaction,
        modifier = modifier.size(size).pressScale(interaction).semantics {
            this.contentDescription = contentDescription; role = Role.Button
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            HermesIcon(
                icon, contentDescription,
                modifier = Modifier.size(iconSize).graphicsLayer(rotationZ = iconRotation),
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
            )
        }
    }
}

/**
 * Back button fixed at 40dp so it can never outweigh the 40dp menu icon
 * above it (defect round-7/5). Transparent container by default.
 */
@Composable
fun BackIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HermesIconButton(
        icon = if (rtl) HermesIcons.ChevronRight else HermesIcons.ChevronLeft,
        contentDescription = "رجوع", onClick = onClick,
        modifier = modifier.size(40.dp),
        containerColor = containerColor, contentColor = contentColor
    )
}

@Composable
fun HermesForwardChevron(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HermesIcon(
        icon = if (rtl) HermesIcons.ChevronLeft else HermesIcons.ChevronRight,
        contentDescription = null, modifier = modifier.size(HermesIconSize.compact), tint = tint
    )
}

@Composable
private fun statusColor(state: RunState): Color = when (state) {
    RunState.RUNNING -> MaterialTheme.semanticColors.success
    RunState.STARTING -> MaterialTheme.semanticColors.warning
    RunState.ERROR -> MaterialTheme.colorScheme.error
    RunState.STOPPED -> MaterialTheme.colorScheme.outline
    RunState.NOT_INSTALLED -> MaterialTheme.colorScheme.outline
}

@Composable
fun StatusDot(state: RunState) {
    val color = statusColor(state)
    val pulsing = state == RunState.STARTING
    val live = state == RunState.RUNNING || pulsing
    val haloAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "statusPulse")
        val a by transition.animateFloat(
            initialValue = 0.10f, targetValue = 0.34f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "haloAlpha"
        )
        a
    } else if (live) 0.22f else 0.14f
    Box(
        Modifier.size(18.dp).drawBehind {
            if (live) {
                val r = size.minDimension * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(listOf(color.copy(alpha = haloAlpha), Color.Transparent), center = center, radius = r),
                    radius = r, center = center
                )
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).background(color.copy(alpha = haloAlpha)))
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
    }
}

@Composable
fun StatusChip(state: RunState) {
    val color = statusColor(state)
    Surface(shape = CircleShape, color = color.copy(alpha = 0.13f), border = BorderStroke(1.dp, color.copy(alpha = 0.30f))) {
        Row(
            Modifier.padding(start = HermesSpacing.sm, end = HermesSpacing.md, top = HermesSpacing.xs, bottom = HermesSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            StatusDot(state)
            Text(state.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun SectionCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(HermesMotion.standardSpring()),
        shape = RoundedCornerShape(HermesRadius.xxl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = softBorder()
    ) {
        Column(Modifier.padding(HermesSpacing.card), verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Box(Modifier.size(width = 4.dp, height = 20.dp).clip(CircleShape).background(hermesAccentBrush()))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
fun QuickAction(
    @DrawableRes icon: Int, title: String, subtitle: String,
    modifier: Modifier = Modifier, glow: Boolean = false, onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        modifier = modifier.pressScale(interaction).animateContentSize(HermesMotion.standardSpring()),
        shape = RoundedCornerShape(HermesRadius.xl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                )
            )
        ),
        interactionSource = interaction, onClick = onClick
    ) {
        Column(Modifier.padding(HermesSpacing.lg), verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            HermesIconTile(icon, null, size = 44.dp, iconSize = 22.dp, active = true, glow = glow)
            Text(title, style = MaterialTheme.typography.labelLarge)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ToggleRow(
    title: String, subtitle: String? = null, checked: Boolean,
    enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(HermesRadius.md))
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { stateDescription = if (checked) "مفعّل" else "معطّل" }
            .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(HermesSpacing.md))
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedBorderColor = Color.Transparent,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected, onClick = { onSelect(option) },
                label = { Text(option) }, shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                )
            )
        }
    }
}

/** حالة فارغة مدمجة — لا بطاقة عملاقة تأكل نصف الشاشة. */
@Composable
fun EmptyState(
    @DrawableRes icon: Int, title: String, subtitle: String,
    actionLabel: String? = null, onAction: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().appear()
            .clip(RoundedCornerShape(HermesRadius.lg))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
            .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        HermesIcon(icon, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) { Text(actionLabel) }
        }
    }
}

@Composable
fun LoadingRow(text: String) {
    Surface(shape = RoundedCornerShape(HermesRadius.lg), color = MaterialTheme.colorScheme.surfaceContainer, border = softBorder()) {
        Row(Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                Modifier.size(18.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.primaryContainer
            )
            Spacer(Modifier.width(HermesSpacing.sm))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** التفاف متوازن: قسمة عند حد كلمة تُصغّر أطول سطر، فقط إن كان الالتفاف الطبيعي سطرين. */
private fun balancedBannerText(
    text: String, style: TextStyle, measurer: TextMeasurer, maxWidthPx: Int
): String {
    if (maxWidthPx <= 0) return text
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size < 4) return text
    fun width(s: String): Int = measurer.measure(
        AnnotatedString(s), style, constraints = Constraints(maxWidth = Int.MAX_VALUE)
    ).size.width
    if (width(text) <= maxWidthPx) return text
    val natural = measurer.measure(
        AnnotatedString(text), style, constraints = Constraints(maxWidth = maxWidthPx)
    )
    if (natural.lineCount != 2) return text
    var best: String? = null
    var bestMax = Int.MAX_VALUE
    for (i in 1 until words.size) {
        val a = words.subList(0, i).joinToString(" ")
        val b = words.subList(i, words.size).joinToString(" ")
        val wa = width(a); val wb = width(b)
        if (wa <= maxWidthPx && wb <= maxWidthPx) {
            val m = maxOf(wa, wb)
            if (m < bestMax) { bestMax = m; best = "$a\n$b" }
        }
    }
    return best ?: text
}

@Composable
fun Banner(message: String?, onDismiss: () -> Unit) {
    var lastMessage by remember { mutableStateOf(message) }
    LaunchedEffect(message) {
        if (message != null) {
            lastMessage = message
        }
    }
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(HermesMotion.ENTER_MS)) +
            slideInVertically(tween(HermesMotion.ENTER_MS)) { -it / 2 } +
            expandVertically(HermesMotion.standardSpring()),
        exit = fadeOut(tween(HermesMotion.EXIT_MS)) +
            slideOutVertically(tween(HermesMotion.EXIT_MS)) { -it / 2 } +
            shrinkVertically(HermesMotion.standardSpring())
    ) {
        val shown = message ?: lastMessage
        if (shown != null) {
            val c = MaterialTheme.colorScheme
            val container = c.surface
            val content = c.onSurface
            val accent = MaterialTheme.semanticColors.info
            Card(
                Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
                shape = RoundedCornerShape(HermesRadius.lg),
                colors = CardDefaults.cardColors(containerColor = container),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = softBorder()
            ) {
                Row(
                    Modifier.padding(start = HermesSpacing.lg, end = HermesSpacing.xs, top = HermesSpacing.xs, bottom = HermesSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(
                        HermesIcons.Info, "تنبيه",
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = accent
                    )
                    val bannerStyle = MaterialTheme.typography.bodyMedium
                    val measurer = rememberTextMeasurer()
                    BoxWithConstraints(Modifier.weight(1f)) {
                        val balanced = remember(shown, constraints.maxWidth, bannerStyle) {
                            balancedBannerText(shown, bannerStyle, measurer, constraints.maxWidth)
                        }
                        Text(balanced, style = bannerStyle, color = content, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    HermesIconButton(
                        HermesIcons.Close, "إغلاق التنبيه", onDismiss,
                        containerColor = Color.Transparent, contentColor = content
                    )
                }
            }
        }
    }
}

/**
 * العنوان الكبير يعيش الآن في ترويسة التطبيق بجانب زر القائمة (صف واحد، بلا فجوة).
 * هنا يبقى سطر الفرعي فقط كتسمية صغيرة؛ وإن كان فارغاً لا يُرسم شيء إطلاقاً —
 * فلا عنوان مكرر ولا فراغ علوي في الشاشات الفرعية.
 */
@Composable
fun ScreenTitle(title: String, subtitle: String) {
    if (subtitle.isBlank()) return
    Row(
        Modifier.fillMaxWidth().appear(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(CircleShape).background(hermesAccentBrush()))
        Text(
            subtitle, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

/** زر رئيسي موحّد: ارتفاع صفوف الواجهة ونصف قطر الحقول؛ التعطيل رمادي مقروء لا غسيل شفاف. */
@Composable
fun PrimaryAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(HermesRadius.md)
    Surface(
        onClick = onClick, enabled = enabled,
        modifier = modifier.pressScale(interaction).clip(shape)
            .then(if (enabled) Modifier.background(hermesAccentBrush()) else Modifier),
        shape = shape,
        color = if (enabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (enabled) hermesOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
        interactionSource = interaction
    ) {
        Box(
            Modifier.defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text, style = MaterialTheme.typography.labelLarge,
                color = if (enabled) hermesOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SecondaryAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, enabled = enabled,
        modifier = modifier.pressScale(interaction).alpha(if (enabled) 1f else 0.55f),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = softBorder(), interactionSource = interaction,
        shadowElevation = rememberPressElevation(interaction, rest = 1.dp, pressed = 4.dp)
    ) {
        Box(
            Modifier.defaultMinSize(minHeight = 52.dp).padding(horizontal = HermesSpacing.xxl, vertical = HermesSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    dismissLabel: String = "إلغاء",
    danger: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(HermesRadius.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}
/** قرص نجاح أخضر واحد بلغة لونية واحدة (semantic success) — أدوات مكتملة وروابط مربوط. */
@Composable
fun SuccessCheck(contentDescription: String, modifier: Modifier = Modifier) {
    val success = MaterialTheme.semanticColors.success
    Box(
        modifier
            .clip(CircleShape)
            .background(success)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        HermesIcon(
            HermesIcons.Check, null,
            modifier = Modifier.size(11.dp),
            tint = if (success.luminance() > 0.5f) Color(0xFF052E16) else Color.White
        )
    }
}

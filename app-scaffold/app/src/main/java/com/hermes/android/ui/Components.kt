package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
private fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(HermesMotion.PRESS_MS),
        label = "pressScale"
    )
    return this.graphicsLayer(scaleX = scale, scaleY = scale)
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
    return this.graphicsLayer(
        alpha = progress.value,
        translationY = (1f - progress.value) * 28f
    )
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
    /** تدوير الأيقونة بالدرجات (مثلاً شيفرون لأسفل يصير شيفرون رجوع). */
    iconRotation: Float = 0f
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.38f),
        contentColor = contentColor,
        interactionSource = interaction,
        modifier = modifier
            .size(HermesIconSize.touchTarget)
            .pressScale(interaction)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            HermesIcon(
                icon = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(HermesIconSize.standard)
                    .graphicsLayer(rotationZ = iconRotation),
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
            )
        }
    }
}

/**
 * زر رجوع بشيفرون ينعكس مع اتجاه الواجهة: في RTL يشير يميناً
 * (نحو بداية القراءة) وفي LTR يساراً. استعمله بدل شيفرون لأسفل
 * (Expand) غير المدوَّر في شاشات التفاصيل.
 */
@Composable
fun BackIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HermesIconButton(
        icon = if (rtl) HermesIcons.ChevronRight else HermesIcons.ChevronLeft,
        contentDescription = "رجوع",
        onClick = onClick,
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor
    )
}

/** شيفرون تقدّم/فتح: يساراً في RTL ويميناً في LTR (عكس الرجوع). */
@Composable
fun HermesForwardChevron(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HermesIcon(
        icon = if (rtl) HermesIcons.ChevronLeft else HermesIcons.ChevronRight,
        contentDescription = null, // الصف الحاوي يحمل الوصف
        modifier = modifier.size(HermesIconSize.compact),
        tint = tint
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
    val haloAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "statusPulse")
        val a by transition.animateFloat(
            initialValue = 0.10f, targetValue = 0.34f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "haloAlpha"
        )
        a
    } else 0.16f
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp).clip(CircleShape)
            .background(color.copy(alpha = haloAlpha)))
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
    }
}

@Composable
fun StatusChip(state: RunState) {
    val color = statusColor(state)
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.30f))
    ) {
        Row(
            Modifier.padding(
                start = HermesSpacing.sm, end = HermesSpacing.md,
                top = HermesSpacing.xs, bottom = HermesSpacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            StatusDot(state)
            Text(state.label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(HermesMotion.standardSpring()),
        shape = RoundedCornerShape(HermesRadius.xxl),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = softBorder()
    ) {
        Column(
            Modifier.padding(HermesSpacing.card),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                Box(Modifier.size(width = 4.dp, height = 20.dp).clip(CircleShape)
                    .background(hermesAccentBrush()))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun QuickAction(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        modifier = modifier.pressScale(interaction)
            .animateContentSize(HermesMotion.standardSpring()),
        shape = RoundedCornerShape(HermesRadius.xl),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = softBorder(),
        interactionSource = interaction,
        onClick = onClick
    ) {
        Column(
            Modifier.padding(HermesSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            Box(
                Modifier.size(HermesIconSize.touchTarget)
                    .clip(RoundedCornerShape(HermesRadius.md))
                    .background(hermesAccentBrush()),
                contentAlignment = Alignment.Center
            ) {
                HermesIcon(icon, title,
                    modifier = Modifier.size(HermesIconSize.standard),
                    tint = MaterialTheme.colorScheme.onPrimary)
            }
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    /** false = قراءة فقط: يعرض الحالة دون وهم أنه يغيّر شيئاً. */
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(HermesRadius.md))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(HermesSpacing.md))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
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
fun ChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(option) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        Modifier.fillMaxWidth().appear()
            .padding(vertical = HermesSpacing.xxl, horizontal = HermesSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(hermesSoftBrush()),
            contentAlignment = Alignment.Center
        ) {
            HermesIcon(icon, title,
                modifier = Modifier.size(HermesIconSize.standard),
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(HermesSpacing.xs))
        Text(title, style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(HermesSpacing.xs))
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = HermesIconSize.touchTarget),
                shape = CircleShape,
                contentPadding = PaddingValues(
                    horizontal = HermesSpacing.xl, vertical = HermesSpacing.sm
                )
            ) { Text(actionLabel) }
        }
    }
}

@Composable
fun LoadingRow(text: String) {
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = softBorder()
    ) {
        Row(
            Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                Modifier.size(18.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
            Spacer(Modifier.width(HermesSpacing.sm))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Banner(message: String?, onDismiss: () -> Unit) {
    // احتفظ بآخر رسالة: عند الإغلاق تصير message فارغة فوراً، وبدون
    // هذا تختفي البطاقة دفعة واحدة وتتحرك حركة الخروج على فراغ.
    var lastMessage by remember { mutableStateOf(message) }
    LaunchedEffect(message) { if (message != null) lastMessage = message }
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
            Card(
                Modifier.fillMaxWidth()
                    .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
                shape = RoundedCornerShape(HermesRadius.lg),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(
                    1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    Modifier.padding(
                        start = HermesSpacing.lg, end = HermesSpacing.xs,
                        top = HermesSpacing.xs, bottom = HermesSpacing.xs
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(HermesIcons.Info, "تنبيه",
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = MaterialTheme.semanticColors.info)
                    Text(shown, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                    HermesIconButton(
                        icon = HermesIcons.Close,
                        contentDescription = "إغلاق التنبيه",
                        onClick = onDismiss,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().appear(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        Box(
            Modifier.padding(top = HermesSpacing.xs)
                .size(width = 5.dp, height = 44.dp)
                .clip(CircleShape)
                .background(hermesAccentBrush())
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PrimaryAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interaction).clip(CircleShape)
            .background(hermesAccentBrush()),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interaction
    ) {
        Box(
            Modifier.defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = HermesSpacing.xxl, vertical = HermesSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun SecondaryAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interaction),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = softBorder(),
        interactionSource = interaction
    ) {
        Box(
            Modifier.defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = HermesSpacing.xxl, vertical = HermesSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center)
        }
    }
}
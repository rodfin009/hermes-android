// ===== app/src/main/java/com/hermes/android/ui/HermesIcons.kt =====
package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.R as LucideR
import com.hermes.android.R

/** أيقونات Hermes — مصدر Lucide واحد، تلوين صلب فقط. */
object HermesIcons {
    @DrawableRes val Menu: Int = LucideR.drawable.lucide_ic_menu
    @DrawableRes val Drawer: Int = LucideR.drawable.lucide_ic_panel_left
    @DrawableRes val Chat: Int = LucideR.drawable.lucide_ic_message_circle
    @DrawableRes val Chats: Int = LucideR.drawable.lucide_ic_messages_square
    @DrawableRes val NewChat: Int = LucideR.drawable.lucide_ic_square_pen
    @DrawableRes val NewChatMark: Int = R.drawable.ic_hermes_new_chat
    @DrawableRes val System: Int = LucideR.drawable.lucide_ic_activity
    @DrawableRes val Resources: Int = LucideR.drawable.lucide_ic_cpu
    @DrawableRes val Preview: Int = LucideR.drawable.lucide_ic_monitor
    @DrawableRes val PreviewWindow: Int = LucideR.drawable.lucide_ic_app_window
    @DrawableRes val Tasks: Int = LucideR.drawable.lucide_ic_list_checks
    @DrawableRes val Cron: Int = LucideR.drawable.lucide_ic_clock
    @DrawableRes val More: Int = LucideR.drawable.lucide_ic_ellipsis
    @DrawableRes val Providers: Int = LucideR.drawable.lucide_ic_plug_zap
    @DrawableRes val Server: Int = LucideR.drawable.lucide_ic_server
    @DrawableRes val Skills: Int = LucideR.drawable.lucide_ic_sparkles
    @DrawableRes val Plugin: Int = LucideR.drawable.lucide_ic_puzzle
    @DrawableRes val Memory: Int = LucideR.drawable.lucide_ic_brain
    @DrawableRes val Gateways: Int = LucideR.drawable.lucide_ic_network
    @DrawableRes val Webhook: Int = LucideR.drawable.lucide_ic_webhook
    @DrawableRes val Terminal: Int = LucideR.drawable.lucide_ic_square_terminal
    @DrawableRes val Settings: Int = LucideR.drawable.lucide_ic_settings
    @DrawableRes val Workflow: Int = LucideR.drawable.lucide_ic_workflow
    @DrawableRes val Bot: Int = LucideR.drawable.lucide_ic_bot
    @DrawableRes val Search: Int = LucideR.drawable.lucide_ic_search
    @DrawableRes val Close: Int = LucideR.drawable.lucide_ic_x
    @DrawableRes val Add: Int = LucideR.drawable.lucide_ic_plus
    @DrawableRes val Send: Int = LucideR.drawable.lucide_ic_send_horizontal
    @DrawableRes val SendUp: Int = LucideR.drawable.lucide_ic_arrow_up
    @DrawableRes val Play: Int = LucideR.drawable.lucide_ic_play
    @DrawableRes val Pause: Int = LucideR.drawable.lucide_ic_pause
    @DrawableRes val Stop: Int = LucideR.drawable.lucide_ic_square
    @DrawableRes val Power: Int = LucideR.drawable.lucide_ic_power
    @DrawableRes val Eye: Int = LucideR.drawable.lucide_ic_eye
    @DrawableRes val EyeOff: Int = LucideR.drawable.lucide_ic_eye_off
    @DrawableRes val Check: Int = LucideR.drawable.lucide_ic_check
    @DrawableRes val Selected: Int = LucideR.drawable.lucide_ic_circle_check
    @DrawableRes val Copy: Int = LucideR.drawable.lucide_ic_copy
    @DrawableRes val Delete: Int = LucideR.drawable.lucide_ic_trash_2
    @DrawableRes val Save: Int = LucideR.drawable.lucide_ic_save
    @DrawableRes val Refresh: Int = LucideR.drawable.lucide_ic_refresh_cw
    @DrawableRes val Download: Int = LucideR.drawable.lucide_ic_download
    @DrawableRes val Upload: Int = LucideR.drawable.lucide_ic_upload
    @DrawableRes val Key: Int = LucideR.drawable.lucide_ic_key_round
    @DrawableRes val Folder: Int = LucideR.drawable.lucide_ic_folder_open
    @DrawableRes val Code: Int = LucideR.drawable.lucide_ic_code
    @DrawableRes val History: Int = LucideR.drawable.lucide_ic_history
    @DrawableRes val Notifications: Int = LucideR.drawable.lucide_ic_bell
    @DrawableRes val Globe: Int = LucideR.drawable.lucide_ic_globe
    @DrawableRes val Layers: Int = LucideR.drawable.lucide_ic_layers
    @DrawableRes val Collapse: Int = LucideR.drawable.lucide_ic_chevron_up
    @DrawableRes val Expand: Int = LucideR.drawable.lucide_ic_chevron_down
    @DrawableRes val ChevronLeft: Int = LucideR.drawable.lucide_ic_chevron_left
    @DrawableRes val ChevronRight: Int = LucideR.drawable.lucide_ic_chevron_right
    @DrawableRes val Thinking: Int = LucideR.drawable.lucide_ic_brain_circuit
    @DrawableRes val Tool: Int = LucideR.drawable.lucide_ic_wrench
    @DrawableRes val ToolResult: Int = LucideR.drawable.lucide_ic_clipboard_check
    @DrawableRes val Loading: Int = LucideR.drawable.lucide_ic_loader_circle
    @DrawableRes val Backup: Int = LucideR.drawable.lucide_ic_database_backup
    @DrawableRes val Archive: Int = LucideR.drawable.lucide_ic_archive
    @DrawableRes val Restore: Int = LucideR.drawable.lucide_ic_archive_restore
    @DrawableRes val HealthCheck: Int = LucideR.drawable.lucide_ic_heart_pulse
    @DrawableRes val Diagnostics: Int = LucideR.drawable.lucide_ic_stethoscope
    @DrawableRes val Verified: Int = LucideR.drawable.lucide_ic_shield_check
    @DrawableRes val Info: Int = LucideR.drawable.lucide_ic_info
    @DrawableRes val Warning: Int = LucideR.drawable.lucide_ic_triangle_alert
    @DrawableRes val Error: Int = LucideR.drawable.lucide_ic_circle_alert
    // إضافات: دلالات صحيحة للتنقل والإجراءات
    @DrawableRes val Retry: Int = LucideR.drawable.lucide_ic_rotate_ccw
    @DrawableRes val ScrollBottom: Int = LucideR.drawable.lucide_ic_chevrons_down
    @DrawableRes val ExternalLink: Int = LucideR.drawable.lucide_ic_external_link
    // أيقونة روابط مميزة (سلسلة) — ليست سهماً خارجياً مضللاً.
    @DrawableRes val Links: Int = R.drawable.ic_hermes_links
    @DrawableRes val Lock: Int = LucideR.drawable.lucide_ic_lock
    @DrawableRes val Eraser: Int = LucideR.drawable.lucide_ic_eraser
    // أدوات الوكيل: أيقونات دلالية حقيقية + مراقبة الوكلاء
    @DrawableRes val FileRead: Int = LucideR.drawable.lucide_ic_file_text
    @DrawableRes val FileWrite: Int = LucideR.drawable.lucide_ic_file_plus
    @DrawableRes val FileEdit: Int = LucideR.drawable.lucide_ic_file_pen
    @DrawableRes val FileList: Int = LucideR.drawable.lucide_ic_folder_tree
    @DrawableRes val FileSearch: Int = LucideR.drawable.lucide_ic_file_search
    @DrawableRes val Browser: Int = LucideR.drawable.lucide_ic_compass
    @DrawableRes val Image: Int = LucideR.drawable.lucide_ic_image
    @DrawableRes val Camera: Int = R.drawable.ic_hermes_camera
    @DrawableRes val Video: Int = LucideR.drawable.lucide_ic_film
    @DrawableRes val Audio: Int = LucideR.drawable.lucide_ic_music
    @DrawableRes val Git: Int = LucideR.drawable.lucide_ic_git_branch
    @DrawableRes val Database: Int = LucideR.drawable.lucide_ic_database
    @DrawableRes val Schedule: Int = LucideR.drawable.lucide_ic_calendar_clock
    @DrawableRes val Mail: Int = LucideR.drawable.lucide_ic_mail
    @DrawableRes val AgentMonitor: Int = LucideR.drawable.lucide_ic_radar
}

@Composable
fun HermesIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(painter = painterResource(icon), contentDescription = contentDescription, modifier = modifier, tint = tint)
}

@Composable
fun HermesIconTile(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    active: Boolean = false,
    gradient: Boolean = false,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(size * 0.32f)
    val bg = when {
        gradient -> hermesAccentBrush()
        active -> Brush.linearGradient(listOf(c.primaryContainer, c.surfaceContainerHigh))
        else -> Brush.linearGradient(listOf(c.surfaceContainerHigh, c.surfaceContainer))
    }
    val border = BorderStroke(
        1.dp,
        if (active || gradient) c.primary.copy(alpha = 0.45f) else c.outlineVariant.copy(alpha = 0.6f)
    )
    val iconTint = when {
        gradient -> Color.White
        active -> c.primary
        else -> c.onSurfaceVariant
    }
    val glowColor = if (glow || active) c.primary else null
    val core: @Composable () -> Unit = {
        Box(
            Modifier.size(size).clip(shape).background(bg)
                .then(
                    if (glowColor != null) Modifier.drawBehind {
                        val r = size.toPx() * 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(glowColor.copy(alpha = 0.22f), Color.Transparent),
                                center = center, radius = r
                            ),
                            radius = r, center = center
                        )
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            HermesIcon(icon, contentDescription, modifier = Modifier.size(iconSize), tint = iconTint)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = Color.Transparent, border = border, modifier = modifier) { core() }
    } else {
        Surface(shape = shape, color = Color.Transparent, border = border, modifier = modifier) { core() }
    }
}
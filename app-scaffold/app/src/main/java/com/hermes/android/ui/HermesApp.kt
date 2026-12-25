package com.hermes.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * هيكل التطبيق: شريط حالة دائم، تنقّل سفلي بخمس وجهات، وشاشات فرعية
 * (Skills/بوابات/إعدادات) من «المزيد». كل الشاشات تعمل بحالة محلية stub
 * حتى يُربط Gateway/API وPTY وطبقة Ubuntu فعلياً.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HermesApp() {
    val state = remember { HermesUiState() }
    var destination by remember { mutableStateOf(Destination.HERMES) }
    val bottomDestinations = listOf(
        Destination.HERMES, Destination.TERMINAL, Destination.PREVIEW,
        Destination.TASKS, Destination.MORE
    )
    val selectedBottom = when (destination) {
        Destination.SKILLS, Destination.GATEWAYS, Destination.SETTINGS -> Destination.MORE
        else -> destination
    }

    // عرض محلي: إقلاع Gateway يكتمل بعد تأخير قصير أينما ضُغط الزر.
    LaunchedEffect(state.gatewayState) {
        if (state.gatewayState == RunState.STARTING) {
            delay(1200)
            state.gatewayStarted()
        }
    }

    BackHandler(enabled = destination !in bottomDestinations) {
        destination = Destination.MORE
    }

    HermesTheme(state.themeMode) {
        CompositionLocalProvider(
            LocalLayoutDirection provides
                if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(state.gatewayState)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Hermes",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Gateway: ${state.gatewayState.label} · ${state.provider}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            TextButton(onClick = { state.toggleGateway() }) {
                                Text(
                                    if (state.gatewayState == RunState.RUNNING) "إيقاف"
                                    else "تشغيل"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    NavigationBar {
                        bottomDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = selectedBottom == dest,
                                onClick = { destination = dest },
                                icon = { Text(dest.glyph, fontWeight = FontWeight.Bold) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    Banner(state.banner) { state.banner = null }
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 })
                                .togetherWith(fadeOut(tween(160)))
                        },
                        label = "destination"
                    ) { dest ->
                        when (dest) {
                            Destination.HERMES -> HermesScreen(state) { destination = it }
                            Destination.TERMINAL -> TerminalScreen(state)
                            Destination.PREVIEW -> PreviewScreen(state)
                            Destination.TASKS -> TasksScreen(state)
                            Destination.MORE -> MoreScreen { destination = it }
                            Destination.SKILLS -> SkillsScreen(state)
                            Destination.GATEWAYS -> GatewaysScreen(state)
                            Destination.SETTINGS -> SettingsScreen(state)
                        }
                    }
                }
            }
        }
    }
}

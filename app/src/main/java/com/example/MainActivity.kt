package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ThemeMode
import com.example.ui.screens.*
import com.example.ui.theme.GoldBright
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.ReunionAttendTheme
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.ReunionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ReunionViewModel = viewModel()
            val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
            val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
            val showOnlineRegistration by viewModel.showOnlineRegistration.collectAsStateWithLifecycle()
            val showBigDisplay by viewModel.showBigDisplay.collectAsStateWithLifecycle()
            val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()
            val events by viewModel.events.collectAsStateWithLifecycle()
            val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
            val participants by viewModel.participants.collectAsStateWithLifecycle()
            val attendanceRecords by viewModel.attendanceRecords.collectAsStateWithLifecycle()
            val payments by viewModel.payments.collectAsStateWithLifecycle()
            val categories by viewModel.categories.collectAsStateWithLifecycle()
            val schedules by viewModel.schedules.collectAsStateWithLifecycle()
            val users by viewModel.users.collectAsStateWithLifecycle()
            val notifications by viewModel.notifications.collectAsStateWithLifecycle()
            val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
            val selectedCardParticipant by viewModel.selectedCardParticipant.collectAsStateWithLifecycle()
            val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
            val checkInValidation by viewModel.checkInValidation.collectAsStateWithLifecycle()
            val authError by viewModel.authError.collectAsStateWithLifecycle()
            val registeredParticipant by viewModel.registeredSuccessParticipant.collectAsStateWithLifecycle()
            val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(snackbarMessage) {
                val msg = snackbarMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackbar()
                }
            }

            val themeMode = remember(settings?.themeMode) {
                settings?.themeMode?.let {
                    runCatching { ThemeMode.valueOf(it) }.getOrNull()
                } ?: ThemeMode.SYSTEM
            }
            val systemDark = isSystemInDarkTheme()
            val effectiveDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val dynamicColorEnabled = settings?.dynamicColorEnabled == true

            LaunchedEffect(effectiveDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { effectiveDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { effectiveDarkTheme }
                )
            }

            ReunionAttendTheme(
                darkTheme = effectiveDarkTheme,
                dynamicColor = dynamicColorEnabled
            ) {
                when {
                    !isInitialized -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NavyDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = GoldBright)
                                Text(
                                    text = "Menyiapkan Reunion Attend...",
                                    color = WhitePure,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }

                    showBigDisplay -> {
                        BigDisplayScreen(
                            activeEvent = activeEvent,
                            stats = stats,
                            recentAttendance = attendanceRecords,
                            onClose = { viewModel.setBigDisplayOpen(false) }
                        )
                    }

                    showOnlineRegistration -> {
                        OnlineRegistrationScreen(
                            activeEvent = activeEvent,
                            categories = categories,
                            registeredParticipant = registeredParticipant,
                            onBack = { viewModel.setOnlineRegistrationOpen(false) },
                            onSubmit = { name, batch, grad, major, wa, email, addr, job, cat, conf, photo, customPwd ->
                                viewModel.submitOnlineRegistration(
                                    name, batch, grad, major, wa, email, addr, job, cat, conf, photo, customPwd
                                )
                            },
                            onDownloadPng = { viewModel.exportAndShareCardPng(it, share = true) },
                            onDownloadPdf = { viewModel.exportAndShareCardPdf(it, printDirect = false) },
                            onSendWhatsApp = { viewModel.exportAndShareCardPng(it, share = false, viaWhatsApp = true) }
                        )
                    }

                    currentUser == null -> {
                        LoginScreen(
                            activeEvent = activeEvent,
                            authError = authError,
                            themeMode = themeMode,
                            onCycleThemeMode = { viewModel.cycleThemeMode() },
                            onLogin = { email, pwd -> viewModel.login(email, pwd) },
                            onOpenOnlineRegistration = { viewModel.setOnlineRegistrationOpen(true) },
                            onChangePasswordByEmail = { email, oldP, newP, cb ->
                                viewModel.changePasswordByEmail(email, oldP, newP, cb)
                            },
                            onClearError = { viewModel.clearAuthError() }
                        )
                    }

                    else -> {
                        ReunionAppScaffold(
                            viewModel = viewModel,
                            currentUser = currentUser!!,
                            currentDestination = currentDestination,
                            settings = settings,
                            activeEvent = activeEvent,
                            events = events,
                            stats = stats,
                            participants = participants,
                            attendanceRecords = attendanceRecords,
                            payments = payments,
                            categories = categories,
                            schedules = schedules,
                            users = users,
                            notifications = notifications,
                            activityLogs = activityLogs,
                            selectedCardParticipant = selectedCardParticipant,
                            unreadNotificationCount = unreadNotificationCount,
                            checkInValidation = checkInValidation,
                            snackbarHostState = snackbarHostState
                        )
                    }
                }
            }
        }
    }
}

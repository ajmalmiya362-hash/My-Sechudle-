package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.ThemeMode
import com.example.ui.screens.EventEditorSheet
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PhotoScanSheet
import com.example.ui.screens.ScheduleHomeScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.state.ScheduleViewMode
import com.example.ui.state.ScheduleViewModel
import com.example.ui.theme.MyScheduleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: ScheduleViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            val useDarkTheme = when (state.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            MyScheduleTheme(darkTheme = useDarkTheme) {
                BackHandler(
                    enabled = state.splashDismissed &&
                        state.userName.isNotBlank() &&
                        state.viewMode == ScheduleViewMode.WEEK &&
                        state.editorDraft == null &&
                        !state.showPhotoSheet
                ) {
                    viewModel.setViewMode(ScheduleViewMode.DAY)
                }

                val screenKey = when {
                    !state.splashDismissed || !state.isPrefsLoaded -> "splash"
                    state.userName.isBlank() -> "login"
                    else -> "home"
                }

                Crossfade(targetState = screenKey, label = "root_screen") { screen ->
                    when (screen) {
                        "splash" -> SplashScreen(
                            userName = state.userName,
                            language = state.language,
                            strings = state.strings,
                            onContinue = viewModel::dismissSplash
                        )

                        "login" -> LoginScreen(
                            strings = state.strings,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onStartOffline = viewModel::signInOffline
                        )

                        else -> ScheduleHomeScreen(
                            state = state,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onToggleTheme = viewModel::toggleTheme,
                            onSignOut = viewModel::signOut,
                            onPreviousWeek = viewModel::previousWeek,
                            onNextWeek = viewModel::nextWeek,
                            onJumpThisWeek = viewModel::jumpToThisWeek,
                            onSelectDay = viewModel::selectDay,
                            onSetViewMode = viewModel::setViewMode,
                            onAddNew = viewModel::openNewEditor,
                            onEditEvent = viewModel::openEditEditor,
                            onOpenPhotoScan = viewModel::openPhotoSheet,
                            onExportCalendar = { viewModel.exportCalendar(context) },
                            onTestNotification = { viewModel.sendTestNotification(context) },
                            onShowMessage = viewModel::showMessage,
                            onClearMessage = viewModel::clearMessage,
                            onDismissAlert = viewModel::dismissInAppAlert
                        )
                    }
                }

                state.editorDraft?.let { draft ->
                    EventEditorSheet(
                        draft = draft,
                        strings = state.strings,
                        onUpdate = viewModel::updateEditorDraft,
                        onSave = viewModel::saveEditor,
                        onDelete = viewModel::deleteEditingEvent,
                        onDismiss = viewModel::closeEditor
                    )
                }

                if (state.showPhotoSheet) {
                    PhotoScanSheet(
                        scanState = state.photoScanState,
                        strings = state.strings,
                        onPhotoPicked = { uri -> viewModel.scanPhotoUri(context, uri) },
                        onRemoveItem = viewModel::removeScannedItem,
                        onConfirmAddAll = viewModel::confirmScannedItems,
                        onDismiss = viewModel::closePhotoSheet
                    )
                }
            }
        }
    }
}

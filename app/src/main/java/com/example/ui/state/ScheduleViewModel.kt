package com.example.ui.state

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ScannedScheduleItem
import com.example.ai.TimetableScanner
import com.example.data.AppDatabase
import com.example.data.AppLanguage
import com.example.data.ScheduleDateUtils
import com.example.data.ScheduleEvent
import com.example.data.ScheduleRepository
import com.example.data.ThemeMode
import com.example.data.UserPrefs
import com.example.data.UserPrefsRepository
import com.example.export.IcsExporter
import com.example.reminders.ReminderScheduler
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalizedStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

enum class ScheduleViewMode { DAY, WEEK }

sealed interface PhotoScanState {
    data object Idle : PhotoScanState
    data object LoadingImage : PhotoScanState
    data class Scanning(val preview: Bitmap) : PhotoScanState
    data class Preview(val preview: Bitmap, val items: List<ScannedScheduleItem>) : PhotoScanState
    data class Error(val preview: Bitmap?, val message: String) : PhotoScanState
}

data class ActiveHighlight(
    val event: ScheduleEvent,
    val isLiveNow: Boolean,
    val minutesUntilStart: Int,
    val progressFraction: Float
)

data class InAppAlert(
    val id: String,
    val title: String,
    val time: String,
    val minutesLeft: Int
)

data class EditorDraft(
    val editingId: String? = null,
    val title: String = "",
    val note: String = "",
    val dayOfWeek: Int = 0,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val remindMinutes: Int = 10,
    val colorKey: String = "cobalt",
    val repeatWeekly: Boolean = true
)

data class ScheduleUiState(
    val isPrefsLoaded: Boolean = false,
    val splashDismissed: Boolean = false,
    val userName: String = "",
    val language: AppLanguage = AppLanguage.NE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val weekStartCal: Calendar = ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar()),
    val selectedDay: Int = ScheduleDateUtils.currentDayIndex(),
    val viewMode: ScheduleViewMode = ScheduleViewMode.DAY,
    val allEvents: List<ScheduleEvent> = emptyList(),
    val activeHighlight: ActiveHighlight? = null,
    val editorDraft: EditorDraft? = null,
    val showPhotoSheet: Boolean = false,
    val photoScanState: PhotoScanState = PhotoScanState.Idle,
    val inAppAlerts: List<InAppAlert> = emptyList(),
    val snackbarMessage: String? = null
) {
    val strings: LocalizedStrings get() = AppStrings.forLanguage(language)
    val weekStartIso: String get() = ScheduleDateUtils.toIsoDate(weekStartCal)
    val isCurrentWeek: Boolean
        get() = weekStartIso == ScheduleDateUtils.toIsoDate(
            ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar())
        )

    fun eventsForDay(dayIndex: Int): List<ScheduleEvent> {
        val wk = weekStartIso
        return allEvents
            .filter { it.dayOfWeek == dayIndex && (it.weekStartIso == null || it.weekStartIso == wk) }
            .sortedBy { it.startTime }
    }
}

private data class TransientControls(
    val splashDismissed: Boolean = false,
    val weekStartCal: Calendar = ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar()),
    val selectedDay: Int = ScheduleDateUtils.currentDayIndex(),
    val viewMode: ScheduleViewMode = ScheduleViewMode.DAY,
    val editorDraft: EditorDraft? = null,
    val showPhotoSheet: Boolean = false,
    val photoScanState: PhotoScanState = PhotoScanState.Idle,
    val inAppAlerts: List<InAppAlert> = emptyList(),
    val snackbarMessage: String? = null,
    val tickCounter: Long = 0L
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "ScheduleViewModel"
    }

    private val prefsRepo = UserPrefsRepository(application)
    private val scheduleRepo = ScheduleRepository(
        application,
        AppDatabase.getInstance(application).scheduleDao()
    )
    private val scanner = TimetableScanner()

    private val controls = MutableStateFlow(TransientControls())
    private val firedKeys = mutableSetOf<String>()

    val uiState: StateFlow<ScheduleUiState> = combine(
        prefsRepo.prefsFlow,
        scheduleRepo.allEvents,
        controls
    ) { prefs: UserPrefs, events: List<ScheduleEvent>, ctrl: TransientControls ->
        val highlight = computeHighlight(events)
        ScheduleUiState(
            isPrefsLoaded = true,
            splashDismissed = ctrl.splashDismissed,
            userName = prefs.userName,
            language = prefs.language,
            themeMode = prefs.themeMode,
            weekStartCal = ctrl.weekStartCal,
            selectedDay = ctrl.selectedDay,
            viewMode = ctrl.viewMode,
            allEvents = events,
            activeHighlight = highlight,
            editorDraft = ctrl.editorDraft,
            showPhotoSheet = ctrl.showPhotoSheet,
            photoScanState = ctrl.photoScanState,
            inAppAlerts = ctrl.inAppAlerts,
            snackbarMessage = ctrl.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState()
    )

    init {
        viewModelScope.launch {
            scheduleRepo.syncAllAlarms()
        }
        viewModelScope.launch {
            while (isActive) {
                checkForegroundReminders()
                controls.update { it.copy(tickCounter = it.tickCounter + 1) }
                delay(15_000L)
            }
        }
    }

    fun dismissSplash() {
        controls.update { it.copy(splashDismissed = true) }
    }

    fun signInOffline(name: String) {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.setUserName(clean)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            prefsRepo.setUserName("")
        }
    }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.NE) AppLanguage.EN else AppLanguage.NE
        viewModelScope.launch { prefsRepo.setLanguage(next) }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        viewModelScope.launch { prefsRepo.setThemeMode(next) }
    }

    fun previousWeek() {
        controls.update { it.copy(weekStartCal = ScheduleDateUtils.addDays(it.weekStartCal, -7)) }
    }

    fun nextWeek() {
        controls.update { it.copy(weekStartCal = ScheduleDateUtils.addDays(it.weekStartCal, 7)) }
    }

    fun jumpToThisWeek() {
        controls.update {
            it.copy(
                weekStartCal = ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar()),
                selectedDay = ScheduleDateUtils.currentDayIndex(),
                viewMode = ScheduleViewMode.DAY
            )
        }
    }

    fun selectDay(dayIndex: Int) {
        controls.update { it.copy(selectedDay = dayIndex.coerceIn(0, 6), viewMode = ScheduleViewMode.DAY) }
    }

    fun setViewMode(mode: ScheduleViewMode) {
        controls.update { it.copy(viewMode = mode) }
    }

    fun openNewEditor(dayOverride: Int? = null) {
        val targetDay = dayOverride ?: controls.value.selectedDay
        controls.update {
            it.copy(
                editorDraft = EditorDraft(
                    dayOfWeek = targetDay,
                    startTime = "09:00",
                    endTime = "10:00",
                    remindMinutes = 10,
                    colorKey = "cobalt",
                    repeatWeekly = true
                )
            )
        }
    }

    fun openEditEditor(event: ScheduleEvent) {
        controls.update {
            it.copy(
                editorDraft = EditorDraft(
                    editingId = event.id,
                    title = event.title,
                    note = event.note,
                    dayOfWeek = event.dayOfWeek,
                    startTime = event.startTime,
                    endTime = event.endTime,
                    remindMinutes = event.remindMinutes,
                    colorKey = event.colorKey,
                    repeatWeekly = event.weekStartIso == null
                )
            )
        }
    }

    fun updateEditorDraft(transform: (EditorDraft) -> EditorDraft) {
        controls.update { ctrl ->
            val current = ctrl.editorDraft ?: return@update ctrl
            ctrl.copy(editorDraft = transform(current))
        }
    }

    fun closeEditor() {
        controls.update { it.copy(editorDraft = null) }
    }

    fun saveEditor() {
        val draft = controls.value.editorDraft ?: return
        val cleanTitle = draft.title.trim().take(80)
        val startMins = ScheduleDateUtils.parseTimeMinutes(draft.startTime)
        if (cleanTitle.isEmpty() || startMins == null) {
            showMessage(uiState.value.strings.validationTitleStart)
            return
        }
        val cleanEnd = ScheduleDateUtils.parseTimeMinutes(draft.endTime)?.let { endM ->
            if (endM > startMins) ScheduleDateUtils.formatTime(endM / 60, endM % 60) else ""
        } ?: ""

        val event = ScheduleEvent(
            id = draft.editingId ?: UUID.randomUUID().toString(),
            title = cleanTitle,
            dayOfWeek = draft.dayOfWeek.coerceIn(0, 6),
            startTime = ScheduleDateUtils.formatTime(startMins / 60, startMins % 60),
            endTime = cleanEnd,
            remindMinutes = draft.remindMinutes,
            weekStartIso = if (draft.repeatWeekly) null else uiState.value.weekStartIso,
            colorKey = draft.colorKey,
            note = draft.note.trim().take(80)
        )

        viewModelScope.launch {
            scheduleRepo.saveEvent(event)
            controls.update {
                it.copy(
                    editorDraft = null,
                    selectedDay = event.dayOfWeek
                )
            }
        }
    }

    fun deleteEditingEvent() {
        val editingId = controls.value.editorDraft?.editingId ?: return
        viewModelScope.launch {
            scheduleRepo.deleteEvent(editingId)
            controls.update { it.copy(editorDraft = null) }
        }
    }

    fun openPhotoSheet() {
        controls.update { it.copy(showPhotoSheet = true, photoScanState = PhotoScanState.Idle) }
    }

    fun closePhotoSheet() {
        controls.update { it.copy(showPhotoSheet = false, photoScanState = PhotoScanState.Idle) }
    }

    fun scanPhotoUri(context: Context, uri: Uri) {
        val strings = uiState.value.strings
        viewModelScope.launch {
            controls.update { it.copy(photoScanState = PhotoScanState.LoadingImage) }
            var loadedBitmap: Bitmap? = null
            try {
                loadedBitmap = scanner.loadDownscaledBitmap(context, uri)
                if (loadedBitmap == null) {
                    controls.update {
                        it.copy(photoScanState = PhotoScanState.Error(null, strings.scanEmptyResult))
                    }
                    return@launch
                }
                controls.update { it.copy(photoScanState = PhotoScanState.Scanning(loadedBitmap)) }
                val items = scanner.scanTimetable(loadedBitmap)
                if (items.isEmpty()) {
                    controls.update {
                        it.copy(photoScanState = PhotoScanState.Error(loadedBitmap, strings.scanEmptyResult))
                    }
                } else {
                    controls.update {
                        it.copy(photoScanState = PhotoScanState.Preview(loadedBitmap, items))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timetable scan timed out", e)
                controls.update {
                    it.copy(photoScanState = PhotoScanState.Error(loadedBitmap, strings.scanOfflineError))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Timetable scan failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: strings.scanOfflineError
                controls.update {
                    it.copy(photoScanState = PhotoScanState.Error(loadedBitmap, msg))
                }
            }
        }
    }

    fun removeScannedItem(id: String) {
        controls.update { ctrl ->
            val preview = ctrl.photoScanState as? PhotoScanState.Preview ?: return@update ctrl
            val remaining = preview.items.filterNot { it.id == id }
            if (remaining.isEmpty()) {
                ctrl.copy(photoScanState = PhotoScanState.Idle)
            } else {
                ctrl.copy(photoScanState = preview.copy(items = remaining))
            }
        }
    }

    fun confirmScannedItems(repeatWeekly: Boolean) {
        val preview = controls.value.photoScanState as? PhotoScanState.Preview ?: return
        val wkIso = if (repeatWeekly) null else uiState.value.weekStartIso
        val toSave = preview.items.map { item ->
            ScheduleEvent(
                id = item.id,
                title = item.title,
                dayOfWeek = item.dayOfWeek,
                startTime = item.startTime,
                endTime = item.endTime,
                remindMinutes = 10,
                weekStartIso = wkIso,
                colorKey = item.colorKey,
                note = item.note
            )
        }
        viewModelScope.launch {
            scheduleRepo.saveEvents(toSave)
            controls.update {
                it.copy(
                    showPhotoSheet = false,
                    photoScanState = PhotoScanState.Idle,
                    viewMode = ScheduleViewMode.WEEK
                )
            }
        }
    }

    fun exportCalendar(context: Context) {
        val state = uiState.value
        if (state.allEvents.isEmpty()) {
            showMessage(state.strings.calendarEmptyMsg)
            return
        }
        val ok = runCatching { IcsExporter.shareIcsFile(context, state.allEvents) }.getOrDefault(false)
        if (ok) {
            showMessage(state.strings.calendarReadyMsg)
        }
    }

    fun sendTestNotification(context: Context) {
        ReminderScheduler.showTestNotification(context, uiState.value.language)
    }

    fun showMessage(msg: String) {
        controls.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    fun dismissInAppAlert(id: String) {
        controls.update { ctrl ->
            ctrl.copy(inAppAlerts = ctrl.inAppAlerts.filterNot { it.id == id })
        }
    }

    private fun computeHighlight(events: List<ScheduleEvent>): ActiveHighlight? {
        val todayWeekIso = ScheduleDateUtils.toIsoDate(
            ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar())
        )
        val todayDay = ScheduleDateUtils.currentDayIndex()
        val nowMins = ScheduleDateUtils.currentMinutesOfDay()

        val todaysEvents = events
            .filter { it.dayOfWeek == todayDay && (it.weekStartIso == null || it.weekStartIso == todayWeekIso) }
            .sortedBy { it.startTime }

        for (ev in todaysEvents) {
            val s = ScheduleDateUtils.parseTimeMinutes(ev.startTime) ?: continue
            val e = ScheduleDateUtils.parseTimeMinutes(ev.endTime) ?: (s + 45)
            if (nowMins in s until e) {
                val frac = ((nowMins - s).toFloat() / (e - s).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                return ActiveHighlight(
                    event = ev,
                    isLiveNow = true,
                    minutesUntilStart = 0,
                    progressFraction = frac
                )
            }
            if (s > nowMins) {
                return ActiveHighlight(
                    event = ev,
                    isLiveNow = false,
                    minutesUntilStart = s - nowMins,
                    progressFraction = 0f
                )
            }
        }
        return null
    }

    private fun checkForegroundReminders() {
        val state = uiState.value
        if (state.userName.isBlank()) return
        val todayCal = ScheduleDateUtils.todayCalendar()
        val todayIso = ScheduleDateUtils.toIsoDate(todayCal)
        val todayWeekIso = ScheduleDateUtils.toIsoDate(ScheduleDateUtils.weekStart(todayCal))
        val todayDay = ScheduleDateUtils.currentDayIndex()
        val nowMins = ScheduleDateUtils.currentMinutesOfDay()

        state.allEvents.forEach { ev ->
            if (ev.dayOfWeek != todayDay || ev.remindMinutes < 0) return@forEach
            if (ev.weekStartIso != null && ev.weekStartIso != todayWeekIso) return@forEach
            val startMins = ScheduleDateUtils.parseTimeMinutes(ev.startTime) ?: return@forEach
            val fireAtMins = startMins - ev.remindMinutes
            val key = "${ev.id}|$todayIso"
            if (key in firedKeys) return@forEach
            if (nowMins in fireAtMins..(startMins + 1)) {
                firedKeys.add(key)
                val alert = InAppAlert(
                    id = key,
                    title = ev.title,
                    time = ev.startTime,
                    minutesLeft = (startMins - nowMins).coerceAtLeast(0)
                )
                controls.update { ctrl ->
                    ctrl.copy(inAppAlerts = (ctrl.inAppAlerts + alert).distinctBy { it.id })
                }
            }
        }
    }
}

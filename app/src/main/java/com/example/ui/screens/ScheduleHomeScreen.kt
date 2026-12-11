package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.ScheduleDateUtils
import com.example.data.ScheduleEvent
import com.example.reminders.ReminderScheduler
import com.example.ui.i18n.LocalizedStrings
import com.example.ui.state.ActiveHighlight
import com.example.ui.state.InAppAlert
import com.example.ui.state.ScheduleUiState
import com.example.ui.state.ScheduleViewMode
import com.example.ui.theme.EventColorTag
import com.example.ui.theme.LocalIsDarkTheme
import java.util.Calendar

@Composable
fun ScheduleHomeScreen(
    state: ScheduleUiState,
    onToggleLanguage: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpThisWeek: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onSetViewMode: (ScheduleViewMode) -> Unit,
    onAddNew: (Int?) -> Unit,
    onEditEvent: (ScheduleEvent) -> Unit,
    onOpenPhotoScan: () -> Unit,
    onExportCalendar: () -> Unit,
    onTestNotification: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClearMessage: () -> Unit,
    onDismissAlert: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val strings = state.strings
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onTestNotification()
                onShowMessage(strings.notificationGrantedMsg)
            } else {
                onShowMessage(strings.notificationDeniedMsg)
            }
        }
    )

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                TopHeaderBar(
                    userName = state.userName,
                    strings = strings,
                    isDark = isDark,
                    onToggleLanguage = onToggleLanguage,
                    onBellClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !ReminderScheduler.hasNotificationPermission(context)
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onTestNotification()
                            onShowMessage(strings.notificationGrantedMsg)
                        }
                    },
                    onToggleTheme = { onToggleTheme(isDark) },
                    onSignOut = onSignOut
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 128.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "hero") {
                        HeroStatusCard(
                            highlight = state.activeHighlight,
                            strings = strings,
                            isEnglish = state.language == AppLanguage.EN,
                            onTapEvent = onEditEvent
                        )
                    }

                    item(key = "week_nav") {
                        WeekNavigatorBar(
                            weekStartCal = state.weekStartCal,
                            isCurrentWeek = state.isCurrentWeek,
                            strings = strings,
                            onPreviousWeek = onPreviousWeek,
                            onNextWeek = onNextWeek,
                            onJumpThisWeek = onJumpThisWeek
                        )
                    }

                    item(key = "day_strip") {
                        DayPillStrip(
                            state = state,
                            isDark = isDark,
                            onSelectDay = onSelectDay
                        )
                    }

                    item(key = "view_switcher") {
                        ViewModeTabs(
                            viewMode = state.viewMode,
                            strings = strings,
                            onSelect = onSetViewMode
                        )
                    }

                    if (state.viewMode == ScheduleViewMode.DAY) {
                        val dayEvents = state.eventsForDay(state.selectedDay)
                        if (dayEvents.isEmpty()) {
                            item(key = "empty_day") {
                                EmptyDayCard(
                                    dayName = strings.daysFull.getOrElse(state.selectedDay) { "" },
                                    strings = strings,
                                    onAddClick = { onAddNew(state.selectedDay) }
                                )
                            }
                        } else {
                            items(dayEvents, key = { it.id }) { event ->
                                val isHighlighted = state.activeHighlight?.event?.id == event.id &&
                                    state.isCurrentWeek &&
                                    state.selectedDay == ScheduleDateUtils.currentDayIndex()
                                ScheduleTimelineCard(
                                    event = event,
                                    isHighlighted = isHighlighted,
                                    isLiveNow = isHighlighted && state.activeHighlight?.isLiveNow == true,
                                    strings = strings,
                                    isEnglish = state.language == AppLanguage.EN,
                                    isDark = isDark,
                                    onClick = { onEditEvent(event) }
                                )
                            }
                        }
                    } else {
                        for (dayIdx in 0..6) {
                            val dayEvents = state.eventsForDay(dayIdx)
                            val dayCal = ScheduleDateUtils.addDays(state.weekStartCal, dayIdx)
                            item(key = "wk_hdr_$dayIdx") {
                                WeekDayGroupHeader(
                                    dayName = strings.daysFull[dayIdx],
                                    dateText = "${dayCal.get(Calendar.DAY_OF_MONTH)} ${strings.months[dayCal.get(Calendar.MONTH)]}",
                                    count = dayEvents.size,
                                    onQuickAdd = { onAddNew(dayIdx) }
                                )
                            }
                            if (dayEvents.isEmpty()) {
                                item(key = "wk_empty_$dayIdx") {
                                    Text(
                                        text = strings.nothingInWeek,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                                    )
                                }
                            } else {
                                items(dayEvents, key = { "${dayIdx}_${it.id}" }) { event ->
                                    ScheduleTimelineCard(
                                        event = event,
                                        isHighlighted = state.activeHighlight?.event?.id == event.id &&
                                            state.isCurrentWeek,
                                        isLiveNow = state.activeHighlight?.event?.id == event.id &&
                                            state.activeHighlight?.isLiveNow == true &&
                                            state.isCurrentWeek,
                                        strings = strings,
                                        isEnglish = state.language == AppLanguage.EN,
                                        isDark = isDark,
                                        onClick = { onEditEvent(event) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "export_ics") {
                        OutlinedButton(
                            onClick = onExportCalendar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_ics_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.exportCalendar, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // In-app foreground reminder banners
            AnimatedVisibility(
                visible = state.inAppAlerts.isNotEmpty(),
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .widthIn(max = 560.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.inAppAlerts.forEach { alert ->
                        InAppAlertBanner(
                            alert = alert,
                            strings = strings,
                            onDismiss = { onDismissAlert(alert.id) }
                        )
                    }
                }
            }

            // Floating bottom action dock
            FloatingActionDock(
                strings = strings,
                onScanPhoto = onOpenPhotoScan,
                onAddNew = { onAddNew(null) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp)
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    userName: String,
    strings: LocalizedStrings,
    isDark: Boolean,
    onToggleLanguage: () -> Unit,
    onBellClick: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = strings.offlineBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${strings.helloPrefix} $userName",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleLanguage)
                .testTag("language_toggle_button")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.languageToggleLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        HeaderIconPill(
            icon = Icons.Rounded.NotificationsActive,
            contentDescription = strings.reminderLabel,
            onClick = onBellClick,
            testTag = "bell_button"
        )

        HeaderIconPill(
            icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = "Theme",
            onClick = onToggleTheme,
            testTag = "theme_toggle_button"
        )

        HeaderIconPill(
            icon = Icons.AutoMirrored.Rounded.Logout,
            contentDescription = "Logout",
            onClick = onSignOut,
            testTag = "logout_button"
        )
    }
}

@Composable
private fun HeaderIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .size(44.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HeroStatusCard(
    highlight: ActiveHighlight?,
    strings: LocalizedStrings,
    isEnglish: Boolean,
    onTapEvent: (ScheduleEvent) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val deep = Color(0xFF0E2C6C)

    Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (highlight != null) {
                    Modifier.clickable { onTapEvent(highlight.event) }
                } else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(primary, deep)))
                .padding(20.dp)
        ) {
            if (highlight == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.EventAvailable,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.allDoneToday,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = strings.noUpcomingDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                }
            } else {
                val ev = highlight.event
                val statusLabel = if (highlight.isLiveNow) strings.liveNow else strings.upNext
                val countdownLabel = when {
                    highlight.isLiveNow -> strings.liveNow
                    highlight.minutesUntilStart <= 0 -> strings.startsNow
                    highlight.minutesUntilStart < 60 -> strings.startsInMin(highlight.minutesUntilStart)
                    else -> {
                        val h = highlight.minutesUntilStart / 60
                        val m = highlight.minutesUntilStart % 60
                        if (isEnglish) "${h}h ${m}m" else "$h घण्टा $m मि"
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (highlight.isLiveNow) Color(0xFF22C55E) else Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = statusLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondary
                        ) {
                            Text(
                                text = countdownLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = ev.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                        val timeText = if (ev.endTime.isNotBlank()) "${ev.startTime} – ${ev.endTime}" else ev.startTime
                        Text(
                            text = if (ev.note.isNotBlank()) "$timeText • ${ev.note}" else timeText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (highlight.isLiveNow) {
                        LinearProgressIndicator(
                            progress = { highlight.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = Color(0xFF4ADE80),
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekNavigatorBar(
    weekStartCal: Calendar,
    isCurrentWeek: Boolean,
    strings: LocalizedStrings,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpThisWeek: () -> Unit
) {
    val weekEndCal = ScheduleDateUtils.addDays(weekStartCal, 6)
    val startMonth = strings.months[weekStartCal.get(Calendar.MONTH)]
    val endMonth = strings.months[weekEndCal.get(Calendar.MONTH)]
    val rangeText = if (startMonth == endMonth) {
        "$startMonth ${weekStartCal.get(Calendar.DAY_OF_MONTH)} – ${weekEndCal.get(Calendar.DAY_OF_MONTH)}"
    } else {
        "$startMonth ${weekStartCal.get(Calendar.DAY_OF_MONTH)} – $endMonth ${weekEndCal.get(Calendar.DAY_OF_MONTH)}"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        HeaderIconPill(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = "Previous week",
            onClick = onPreviousWeek,
            testTag = "prev_week_button"
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onJumpThisWeek)
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = rangeText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = weekStartCal.get(Calendar.YEAR).toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isCurrentWeek) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = strings.thisWeek,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "• ${strings.thisWeek}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("this_week_button")
                    )
                }
            }
        }

        HeaderIconPill(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Next week",
            onClick = onNextWeek,
            testTag = "next_week_button"
        )
    }
}

@Composable
private fun DayPillStrip(
    state: ScheduleUiState,
    isDark: Boolean,
    onSelectDay: (Int) -> Unit
) {
    val todayIso = ScheduleDateUtils.toIsoDate(ScheduleDateUtils.todayCalendar())
    val strings = state.strings

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (i in 0..6) {
            val dayCal = ScheduleDateUtils.addDays(state.weekStartCal, i)
            val isToday = ScheduleDateUtils.toIsoDate(dayCal) == todayIso
            val isSelected = state.selectedDay == i && state.viewMode == ScheduleViewMode.DAY
            val dayEvents = state.eventsForDay(i)

            val containerColor = when {
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surface
            }
            val contentColor = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }
            val borderStroke = when {
                isSelected -> null
                isToday -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectDay(i) }
                    .testTag("day_chip_$i"),
                shape = RoundedCornerShape(16.dp),
                color = containerColor,
                border = borderStroke,
                tonalElevation = if (isSelected) 4.dp else 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = strings.daysShort[i],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) contentColor.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = dayCal.get(Calendar.DAY_OF_MONTH).toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = contentColor
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.height(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dayEvents.take(3).forEach { ev ->
                            val dotColor = if (isSelected) contentColor
                            else EventColorTag.fromKey(ev.colorKey).accent(isDark)
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModeTabs(
    viewMode: ScheduleViewMode,
    strings: LocalizedStrings,
    onSelect: (ScheduleViewMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ViewModeTabItem(
                label = strings.oneDay,
                selected = viewMode == ScheduleViewMode.DAY,
                onClick = { onSelect(ScheduleViewMode.DAY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_day")
            )
            ViewModeTabItem(
                label = strings.wholeWeek,
                selected = viewMode == ScheduleViewMode.WEEK,
                onClick = { onSelect(ScheduleViewMode.WEEK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_week")
            )
        }
    }
}

@Composable
private fun ViewModeTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScheduleTimelineCard(
    event: ScheduleEvent,
    isHighlighted: Boolean,
    isLiveNow: Boolean,
    strings: LocalizedStrings,
    isEnglish: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val accent = EventColorTag.fromKey(event.colorKey).accent(isDark)
    val duration = ScheduleDateUtils.formatDuration(event.startTime, event.endTime, isEnglish)
    val reminderLabel = when {
        event.remindMinutes < 0 -> strings.noReminder
        event.remindMinutes == 0 -> strings.remindOnTime
        event.remindMinutes == 60 -> strings.remindHourBefore
        else -> strings.remindMinBefore(event.remindMinutes)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        ),
        tonalElevation = if (isHighlighted) 3.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left color accent bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )

            // Time column
            Column(
                modifier = Modifier.width(66.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = event.startTime,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (event.endTime.isNotBlank()) {
                    Text(
                        text = event.endTime,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (duration.isNotBlank()) {
                    Text(
                        text = duration,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            // Event body
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLiveNow) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiary
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (event.note.isNotBlank()) {
                    Text(
                        text = event.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (event.remindMinutes >= 0) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = null,
                            tint = if (event.remindMinutes >= 0) accent
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = reminderLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (event.weekStartIso == null) strings.everyWeekTag else strings.thisWeekOnlyTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekDayGroupHeader(
    dayName: String,
    dateText: String,
    count: Int,
    onQuickAdd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = dayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "• $dateText",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (count > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        IconButton(
            onClick = onQuickAdd,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = dayName,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyDayCard(
    dayName: String,
    strings: LocalizedStrings,
    onAddClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onAddClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = strings.nothingAddedForDay(dayName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FloatingActionDock(
    strings: LocalizedStrings,
    onScanPhoto: () -> Unit,
    onAddNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onScanPhoto,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("scan_photo_button"),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.scanPhoto,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onAddNew,
                modifier = Modifier
                    .weight(1.15f)
                    .height(50.dp)
                    .testTag("add_event_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.addNew,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InAppAlertBanner(
    alert: InAppAlert,
    strings: LocalizedStrings,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = Color.White
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (alert.minutesLeft > 0) strings.startsInMin(alert.minutesLeft)
                    else strings.startsNow,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = "${alert.title} • ${alert.time}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Text(strings.dismiss, fontWeight = FontWeight.Bold)
            }
        }
    }
}

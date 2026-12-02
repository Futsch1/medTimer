package com.futsch1.medtimer.feature.ui.overview

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.common.helpers.safeStartActivity
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.OverviewFilter
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.ScreenTestTags
import com.futsch1.medtimer.core.ui.list.SelectionListController
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.rememberFormattedDate
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders.Companion.DEFAULT_SIMULATION_DAYS
import com.futsch1.medtimer.feature.ui.overview.actions.Button
import com.futsch1.medtimer.feature.ui.overview.actions.MultipleActions
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEventContent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewState
import com.google.gson.Gson
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.futsch1.medtimer.core.ui.R as CoreUiR

/** Below this width the week selector and filter row don't both fit on one line and stack instead. */
private val NAVIGATION_ROW_MIN_WIDTH = 600.dp

internal enum class OverviewDaySlideDirection {
    LEFT,
    RIGHT,
}

internal fun overviewDaySlideDirection(
    initialDay: LocalDate,
    targetDay: LocalDate,
): OverviewDaySlideDirection? = when {
    targetDay > initialDay -> OverviewDaySlideDirection.LEFT
    targetDay < initialDay -> OverviewDaySlideDirection.RIGHT
    else -> null
}

@Composable
fun OverviewScreen(
    viewModel: OverviewViewModel,
    onEventClick: (OverviewEvent) -> Unit,
    onAction: (Button, List<OverviewEvent>) -> Unit,
    onLogManualDose: () -> Unit,
    topBarActions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    onLogSymptom: (() -> Unit)? = null,
    symptomFooter: LazyListScope.(LocalDate) -> Unit = {},
) {
    val context = LocalContext.current
    OverviewScreen(
        state = viewModel.state,
        selection = viewModel.selection,
        onDaySelected = viewModel::selectDay,
        onToggleFilter = viewModel::toggleFilter,
        onDismissBatteryWarning = viewModel::dismissBatteryWarning,
        onDismissExactRemindersWarning = viewModel::dismissExactRemindersWarning,
        onEnableExactReminders = {
            viewModel.enableExactReminders()
            requestExactAlarmPermissionIfNeeded(context)
        },
        onEnterSelectionMode = { event ->
            viewModel.selection.enterSelectionMode()
            if (viewModel.state.combineNotifications) {
                viewModel.selectSameTimeEvents(event)
            } else {
                viewModel.selection.toggleSelection(event)
            }
        },
        onEventClick = onEventClick,
        onAction = onAction,
        onScrolledToTarget = viewModel::onScrolledToTarget,
        onLogManualDose = onLogManualDose,
        topBarActions = topBarActions,
        modifier = modifier,
        onLogSymptom = onLogSymptom,
        symptomFooter = symptomFooter,
    )
}

/**
 * Exact reminders also need the system's exact alarm permission on Android 12+;
 * sends the user to grant it when it is still missing.
 */
private fun requestExactAlarmPermissionIfNeeded(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == false
    ) {
        safeStartActivity(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
    }
}

/** Stateless screen — the `@Preview`/test target. Renders purely from its inputs. */
@Composable
@SuppressWarnings("kotlin:S107")
fun OverviewScreen(
    state: OverviewScreenState,
    selection: SelectionListController<OverviewEvent>,
    onDaySelected: (LocalDate) -> Unit,
    onToggleFilter: (OverviewFilter) -> Unit,
    onDismissBatteryWarning: () -> Unit,
    onDismissExactRemindersWarning: () -> Unit,
    onEnableExactReminders: () -> Unit,
    onEnterSelectionMode: (OverviewEvent) -> Unit,
    onEventClick: (OverviewEvent) -> Unit,
    onAction: (Button, List<OverviewEvent>) -> Unit,
    onScrolledToTarget: () -> Unit,
    onLogManualDose: () -> Unit,
    topBarActions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    onLogSymptom: (() -> Unit)? = null,
    symptomFooter: LazyListScope.(LocalDate) -> Unit = {},
) {
    // Keep the event payload separate from the animation key. The selected day changes before
    // its asynchronous event query completes, so the incoming composition must be able to update
    // its events without starting another day transition.
    val dayContents = remember { mutableStateMapOf<LocalDate, ImmutableList<OverviewEvent>>() }
    dayContents[state.day] = state.events
    val rangeStart = remember { LocalDate.now().minusYears(3) }
    val rangeEnd = maxOf(state.simulatedThrough, LocalDate.now().plusDays(DEFAULT_SIMULATION_DAYS))

    BackHandler(enabled = selection.isInSelectionMode) { selection.exitSelectionMode() }

    val title = "${stringResource(CoreUiR.string.tab_overview)} - ${rememberFormattedDate(state.day, "MMMMy")}"
    Column(modifier.testTag(ScreenTestTags.OVERVIEW)) {
        OverviewTopBar(
            title = title,
            isInSelectionMode = selection.isInSelectionMode,
            selectedCount = selection.selectedIds.size,
            selectionActions = remember(selection.selectedItems) {
                MultipleActions(selection.selectedItems)
            },
            onExitSelectionMode = selection::exitSelectionMode,
            onSelectAll = selection::selectAll,
            onSelectionAction = { button ->
                val selected = selection.selectedItems.toList()
                selection.exitSelectionMode()
                onAction(button, selected)
            },
            actions = topBarActions,
        )

        Warnings(
            state = state.warnings,
            onDismissBatteryWarning = onDismissBatteryWarning,
            onDismissExactRemindersWarning = onDismissExactRemindersWarning,
            onEnableExactReminders = onEnableExactReminders,
        )

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= NAVIGATION_ROW_MIN_WIDTH) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    OverviewWeekSelector(
                        selectedDay = state.day,
                        rangeEnd = state.simulatedThrough,
                        onDaySelected = onDaySelected,
                        modifier = Modifier.weight(1f),
                    )

                    OverviewFilterRow(
                        activeFilters = state.activeFilters,
                        onToggleFilter = onToggleFilter,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                Column {
                    OverviewWeekSelector(
                        selectedDay = state.day,
                        rangeEnd = state.simulatedThrough,
                        onDaySelected = onDaySelected,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OverviewFilterRow(
                        activeFilters = state.activeFilters,
                        onToggleFilter = onToggleFilter,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .overviewDaySwipe(
                        threshold = constraints.maxWidth.toFloat() / 4.0f,
                    ) { dayOffset ->
                        val target = state.day.plusDays(dayOffset.toLong())
                        if (target in rangeStart..rangeEnd) onDaySelected(target)
                    },
            ) {
                AnimatedContent(
                    targetState = state.day,
                    transitionSpec = {
                        // Match the content movement to the swipe: later days enter from the right.
                        overviewDaySlideDirection(initialState, targetState)?.let { slideDirection ->
                            val direction = when (slideDirection) {
                                OverviewDaySlideDirection.LEFT -> AnimatedContentTransitionScope.SlideDirection.Left
                                OverviewDaySlideDirection.RIGHT -> AnimatedContentTransitionScope.SlideDirection.Right
                            }
                            (
                                    slideIntoContainer(towards = direction, animationSpec = tween(500)) togetherWith
                                            (
                                                    slideOutOfContainer(towards = direction, animationSpec = tween(500)) +
                                                            ExitTransition.KeepUntilTransitionsFinished
                                                    )
                                    )
                                .using(SizeTransform(clip = false))
                                .apply { targetContentZIndex = 1f }
                        } ?: (EnterTransition.None togetherWith ExitTransition.None)
                    },
                    contentAlignment = Alignment.TopStart,
                    label = "overview_day_content",
                    modifier = Modifier.fillMaxSize(),
                ) { content ->
                    OverviewEventList(
                        events = dayContents[content] ?: persistentListOf(),
                        selection = selection,
                        onEventClick = onEventClick,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onAction = { button, event -> onAction(button, listOf(event)) },
                        // The day sliding out keeps its list until the transition ends; only the selected day scrolls.
                        scrollTargetEventIds = if (content == state.day) state.scrollTargetEventIds else persistentSetOf(),
                        onScrolledToTarget = onScrolledToTarget,
                        modifier = Modifier.padding(end = 8.dp),
                        hasSymptomButton = onLogSymptom != null,
                        footer = { symptomFooter(content) },
                    )
                }

                Column(
                    Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    if (onLogSymptom != null && !state.day.isAfter(LocalDate.now())) {
                        ExtendedFloatingActionButton(
                            onClick = onLogSymptom,
                            icon = { Icon(painterResource(CoreUiR.drawable.clipboard_plus), contentDescription = null) },
                            text = { Text(stringResource(CoreUiR.string.log_symptom)) },
                        )
                    }
                    ExtendedFloatingActionButton(
                        onClick = onLogManualDose,
                        modifier = Modifier.testTag(OverviewTestTags.LOG_MANUAL_DOSE),
                        icon = { Icon(painterResource(CoreUiR.drawable.capsule), contentDescription = null) },
                        text = { Text(stringResource(CoreUiR.string.log_additional_dose), maxLines = 2) },
                    )
                }
            }
        }
    }
}

private val PREVIEW_TIME: Instant = LocalDate.of(2026, 5, 28).atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()

private class PreviewOverviewEvent(
    override val id: Int,
    override val timestamp: Long,
    override val content: OverviewEventContent,
    override val state: OverviewState,
    preferencesDataSource: PreferencesDataSource,
) : OverviewEvent(preferencesDataSource) {
    override val icon = 0
    override val color: Int? = null
    override val reminderId = id
    override val cannotSkipMedicine = false
}

@Composable
private fun rememberPreviewEvents(): List<OverviewEvent> {
    val context = LocalContext.current
    val preferencesDataSource = remember {
        val prefs = context.getSharedPreferences("overview_screen_preview", Context.MODE_PRIVATE)
        PreferencesDataSource(prefs, CoroutineScope(Dispatchers.Unconfined), Gson())
    }
    return remember {
        listOf(
            PreviewOverviewEvent(
                id = 1,
                timestamp = PREVIEW_TIME.epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = PREVIEW_TIME,
                    medicineName = "Vitamin D",
                    dose = "1 tablet",
                    takenTime = PREVIEW_TIME.plus(Duration.ofMinutes(42)),
                ),
                state = OverviewState.TAKEN,
                preferencesDataSource = preferencesDataSource,
            ),
            PreviewOverviewEvent(
                id = 2,
                timestamp = PREVIEW_TIME.plus(Duration.ofHours(4)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = PREVIEW_TIME.plus(Duration.ofHours(4)),
                    medicineName = "Ibuprofen",
                    dose = "2 tablets",
                ),
                state = OverviewState.RAISED,
                preferencesDataSource = preferencesDataSource,
            ),
            PreviewOverviewEvent(
                id = 3,
                timestamp = PREVIEW_TIME.plus(Duration.ofHours(8)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = PREVIEW_TIME.plus(Duration.ofHours(8)),
                    medicineName = "Antibiotic",
                    dose = "1 capsule",
                ),
                state = OverviewState.SKIPPED,
                preferencesDataSource = preferencesDataSource,
            ),
        )
    }
}

@MedTimerPreview
@Composable
private fun OverviewScreenPreview() {
    val state = remember { MutableOverviewScreenState() }
    state.events = rememberPreviewEvents().toPersistentList()
    val selection = remember { SelectionListController<OverviewEvent> { it.id } }
    MedTimerTheme {
        Surface {
            OverviewScreen(
                state = state,
                selection = selection,
                onDaySelected = {},
                onToggleFilter = {},
                onDismissBatteryWarning = {},
                onDismissExactRemindersWarning = {},
                onEnableExactReminders = {},
                onEnterSelectionMode = {},
                onEventClick = {},
                onAction = { _, _ -> },
                onScrolledToTarget = {},
                onLogManualDose = {},
                topBarActions = {},
            )
        }
    }
}

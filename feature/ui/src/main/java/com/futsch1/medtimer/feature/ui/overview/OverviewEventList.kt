package com.futsch1.medtimer.feature.ui.overview

import android.content.Context
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.list.SelectionListController
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.rememberMedicineIcon
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.overview.actions.ActionsFactory
import com.futsch1.medtimer.feature.ui.overview.actions.Button
import com.futsch1.medtimer.feature.ui.overview.actions.MultipleActions
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEventContent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewGroup
import com.futsch1.medtimer.feature.ui.overview.model.OverviewState
import com.futsch1.medtimer.feature.ui.overview.model.PastReminderEvent
import com.futsch1.medtimer.feature.ui.overview.model.StockChange
import com.futsch1.medtimer.feature.ui.overview.model.groupOverviewEvents
import com.google.gson.Gson
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.absoluteValue
import com.futsch1.medtimer.core.ui.R as CoreUiR

/** Caps row width on wide/landscape screens so event rows stay readable instead of stretching edge to edge. */
private val EVENT_LIST_MAX_WIDTH = 540.dp

/** Bottom padding so the FAB, which floats over the list's bottom-end corner, doesn't cover the last event. */
private val FAB_CLEARANCE = 80.dp

private val ITEM_SPACING_NO_GROUPS = 8.dp
private val ITEM_SPACING_GROUPS = 12.dp
private val ITEM_SPACING_IN_GROUP = 4.dp

/** Test seam: disable cache window to fix stale semantics position in row-order tests */
var overviewEventListCacheWindowEnabled = true

/** Test seam: the jump to the next upcoming event leaves the rows above it uncomposed, so index-based tests miss them. */
var overviewEventListScrollToNowEnabled = true

@Composable
fun OverviewEventList(
    groups: ImmutableList<OverviewGroup>,
    selection: SelectionListController<OverviewEvent>,
    onEventClick: (OverviewEvent) -> Unit,
    onEnterSelectionMode: (OverviewEvent) -> Unit,
    onAction: (Button, List<OverviewEvent>) -> Unit,
    modifier: Modifier = Modifier,
    scrollTargetEventIds: ImmutableSet<Int> = persistentSetOf(),
    onScrolledToTarget: () -> Unit = {},
    relativeTimeMinute: Long? = null,
) {
    val railColor = MaterialTheme.colorScheme.primary
    val railAnchors = remember { mutableStateMapOf<String, Float>() }
    var listCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val overscrollEffect = rememberOverscrollEffect()
    val listState = rememberLazyListState()
    val cacheWindow = if (overviewEventListCacheWindowEnabled) {
        remember { LazyLayoutCacheWindow(ahead = 200.dp, behind = 200.dp) }
    } else {
        LazyListDefaults.cacheWindow(listState)
    }
    val anyGroup = groups.any { it.events.size > 1 }
    val groupStartIndices = remember(groups) { groups.runningFold(0) { start, group -> start + group.events.size } }
    InitialScrollEffect(listState, groups, groupStartIndices, scrollTargetEventIds, onScrolledToTarget)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = FAB_CLEARANCE),
        overscrollEffect = overscrollEffect?.withoutVisualEffect(),
        cacheWindow = cacheWindow,
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .wrapContentWidth(Alignment.Start)
            .widthIn(max = EVENT_LIST_MAX_WIDTH)
            .padding(horizontal = 4.dp)
            .overscroll(overscrollEffect)
            .clipToBounds()
            .onGloballyPositioned { listCoordinates = it }
            .drawBehind { drawRailPills(railAnchors.values, railColor) }
            .testTag(OverviewTestTags.EVENT_LIST),
    ) {
        groups.forEachIndexed { groupIndex, group ->
            itemsIndexed(group.events, key = { _, event -> event.stableKey }) { indexInGroup, event ->
                DisposableEffect(event.stableKey) {
                    onDispose { railAnchors.remove(event.stableKey) }
                }
                val position = OverviewGroupPosition.of(indexInGroup, group.events.size)
                // Multi-event groups use the header's height as separation; lone events need an explicit group gap.
                val showsGroupHeader = position == OverviewGroupPosition.FIRST
                val topPadding = when {
                    showsGroupHeader -> 0.dp
                    position != OverviewGroupPosition.ONLY -> ITEM_SPACING_IN_GROUP
                    anyGroup -> ITEM_SPACING_GROUPS
                    else -> ITEM_SPACING_NO_GROUPS
                }
                Column(
                    Modifier
                        .animateItem()
                        .padding(top = topPadding)
                ) {
                    if (showsGroupHeader) {
                        val groupActions = remember(group) { MultipleActions(group.events) }
                        OverviewGroupHeader(
                            timestamp = group.timestamp,
                            menuButtons = groupActions.visibleButtons,
                            onMenuAction = { button -> onAction(button, group.events) },
                            modifier = Modifier.testTag(OverviewTestTags.group(groupIndex)),
                        )
                    }
                    OverviewEventItem(
                        content = event.content,
                        relativeTimeMinute = relativeTimeMinute,
                        state = event.state,
                        color = event.color,
                        icon = rememberOverviewEventIcon(event.icon),
                        isSelected = selection.isSelected(event),
                        isInSelectionMode = selection.isInSelectionMode,
                        actions = remember(event) { ActionsFactory().createActions(event) },
                        onClick = { onEventClick(event) },
                        onToggleSelection = { selection.toggleSelection(event) },
                        onEnterSelectionMode = { onEnterSelectionMode(event) },
                        onAction = { button -> onAction(button, listOf(event)) },
                        modifier = Modifier.testTag(OverviewTestTags.event(groupStartIndices[groupIndex] + indexInGroup)),
                        position = position,
                        onRailAnchor = { button ->
                            listCoordinates?.takeIf { it.isAttached }?.let { list ->
                                // Root coordinates can use stale cached positions for lazy items.
                                railAnchors[event.stableKey] = list.localPositionOf(button, Offset(0f, button.size.height / 2f)).y
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Scrolls the list once: to the group of the first of [scrollTargetEventIds] when there are any, otherwise to the first
 * group with an open event. Scrolling to the group rather than to the event keeps the group's header in view.
 *
 * A target is only found once its day's events have arrived, and it wins over the open event even when the list has
 * already scrolled to that. The target is a one-off request, so it is reported as consumed from the effect.
 */
@Composable
private fun InitialScrollEffect(
    listState: LazyListState,
    groups: ImmutableList<OverviewGroup>,
    groupStartIndices: List<Int>,
    scrollTargetEventIds: ImmutableSet<Int>,
    onScrolledToTarget: () -> Unit,
) {
    val currentOnScrolledToTarget by rememberUpdatedState(onScrolledToTarget)
    var scrolled by remember { mutableStateOf(false) }

    LaunchedEffect(groups, scrollTargetEventIds) {
        if (scrollTargetEventIds.isNotEmpty()) {
            val groupIndex = groups.indexOfFirst { group ->
                group.events.any {
                    it is PastReminderEvent && it.reminderEvent.reminderEventId in scrollTargetEventIds
                }
            }
            if (groupIndex >= 0) {
                scrolled = true
                listState.scrollToItem(groupStartIndices[groupIndex])
                currentOnScrolledToTarget()
            }
            return@LaunchedEffect
        }

        if (!overviewEventListScrollToNowEnabled || scrolled || groups.isEmpty()) {
            return@LaunchedEffect
        }
        scrolled = true
        val groupIndex = groups.indexOfFirst { group ->
            group.events.any { it.state == OverviewState.PENDING || it.state == OverviewState.RAISED }
        }
        if (groupIndex >= 0) {
            listState.scrollToItem(groupStartIndices[groupIndex])
        }
    }
}

internal fun Modifier.overviewDaySwipe(threshold: Float, onDaySwipe: (Int) -> Unit): Modifier =
    pointerInput(threshold, onDaySwipe) {
        var totalDrag = 0f
        var swipeHandled = false
        detectHorizontalDragGestures(
            onDragStart = {
                totalDrag = 0f
                swipeHandled = false
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                totalDrag += dragAmount
            },
            onDragEnd = {
                if (!swipeHandled && totalDrag.absoluteValue > threshold) {
                    swipeHandled = true
                    onDaySwipe(if (totalDrag < 0) 1 else -1)
                }
            },
        )
    }

/**
 * One pill per gap between adjacent events, spanning the corridor between the two neighboring
 * state buttons. A taller item centres its button further from the gap, so the pill facing it
 * stretches toward it, and so does a group header between two groups.
 *
 * The rows of one group stack without a gap, which leaves a corridor too short for [RAIL_INSET].
 * There the inset shrinks, so that the rail still runs through the group as a short pill.
 *
 * [anchors] are button centres in list coordinates; sorting them recovers the visual order
 * without assuming anything about composition order.
 */
private fun DrawScope.drawRailPills(anchors: Collection<Float>, color: Color) {
    if (anchors.size < 2) return
    val centers = anchors.sorted()
    val width = RAIL_PILL_WIDTH.toPx()
    val buttonRadius = EVENT_STATE_BUTTON_SIZE.toPx() / 2
    for (i in 0 until centers.lastIndex) {
        val corridorTop = centers[i] + buttonRadius
        val corridorBottom = centers[i + 1] - buttonRadius
        val inset = RAIL_INSET.toPx().coerceAtMost((corridorBottom - corridorTop - width) / 2).coerceAtLeast(0f)
        val top = corridorTop + inset
        val bottom = corridorBottom - inset
        if (bottom <= top) continue
        drawRoundRect(
            color = color,
            topLeft = Offset(RAIL_CENTER_X.toPx() - width / 2, top),
            size = Size(width, bottom - top),
            cornerRadius = CornerRadius(width / 2),
        )
    }
}

// Negative IDs are preview-only keys, separate from real icon-pack IDs.
private const val PREVIEW_CAPSULE_ICON_ID = -1
private const val PREVIEW_BOTTLE_ICON_ID = -2

@Composable
private fun rememberOverviewEventIcon(iconId: Int): ImageBitmap? {
    if (!LocalInspectionMode.current || iconId >= 0) return rememberMedicineIcon(iconId)
    val drawableId = when (iconId) {
        PREVIEW_CAPSULE_ICON_ID -> CoreUiR.drawable.capsule
        PREVIEW_BOTTLE_ICON_ID -> CoreUiR.drawable.medication_pill_bottle
        else -> return rememberMedicineIcon(iconId)
    }
    val context = LocalContext.current
    return remember(context, drawableId) {
        ContextCompat.getDrawable(context, drawableId)?.toBitmap()?.asImageBitmap()
    }
}

private val EVENT_LIST_PREVIEW_TIME: Instant =
    LocalDate.of(2026, 5, 28).atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()

private class EventListPreviewEvent(
    override val stableKey: String,
    override val reminderId: Int,
    override val timestamp: Long,
    override val content: OverviewEventContent,
    override val state: OverviewState,
    preferencesDataSource: PreferencesDataSource,
    override val icon: Int = 0,
    override val color: Int? = null,
) : OverviewEvent(preferencesDataSource) {
    override val cannotSkipMedicine = false
}

@Composable
private fun rememberEventListPreviewGroups(): ImmutableList<OverviewGroup> {
    val context = LocalContext.current
    val preferencesDataSource = remember {
        val prefs = context.getSharedPreferences("overview_event_list_preview", Context.MODE_PRIVATE)
        PreferencesDataSource(prefs, CoroutineScope(Dispatchers.Unconfined), Gson())
    }
    return remember {
        listOf(
            EventListPreviewEvent(
                stableKey = "preview:1",
                reminderId = 1,
                timestamp = EVENT_LIST_PREVIEW_TIME.epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = EVENT_LIST_PREVIEW_TIME,
                    medicineName = "Vitamin D",
                    dose = "1 tablet",
                    takenTime = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofMinutes(42)),
                    interval = Duration.ofMinutes(150),
                    stock = StockChange(before = 12.0, after = 11.0, unit = "tablets"),
                ),
                state = OverviewState.TAKEN,
                icon = PREVIEW_CAPSULE_ICON_ID,
                preferencesDataSource = preferencesDataSource,
            ),
            EventListPreviewEvent(
                stableKey = "preview:2",
                reminderId = 2,
                timestamp = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)),
                    medicineName = "Ibuprofen for occasional headaches",
                    dose = "2 tablets",
                ),
                state = OverviewState.RAISED,
                color = 0xFF64B5F6.toInt(),
                preferencesDataSource = preferencesDataSource,
            ),
            EventListPreviewEvent(
                stableKey = "preview:4",
                reminderId = 4,
                timestamp = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)),
                    medicineName = "Magnesium",
                    dose = "1 tablet",
                    stock = StockChange(before = 8.0, after = 7.0, unit = "tablets"),
                ),
                state = OverviewState.PENDING,
                icon = PREVIEW_CAPSULE_ICON_ID,
                color = 0xFF81C784.toInt(),
                preferencesDataSource = preferencesDataSource,
            ),
            EventListPreviewEvent(
                stableKey = "preview:5",
                reminderId = 5,
                timestamp = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(4)),
                    medicineName = "Selen",
                    dose = "3 tablets",
                ),
                state = OverviewState.SKIPPED,
                preferencesDataSource = preferencesDataSource,
            ),
            EventListPreviewEvent(
                stableKey = "preview:3",
                reminderId = 3,
                timestamp = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(8)).epochSecond,
                content = OverviewEventContent(
                    reminderType = ReminderType.TIME_BASED,
                    time = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(8)),
                    medicineName = "Antibiotic",
                    dose = "1 capsule",
                    takenTime = EVENT_LIST_PREVIEW_TIME.plus(Duration.ofHours(8)).plus(Duration.ofMinutes(12)),
                ),
                state = OverviewState.TAKEN,
                icon = PREVIEW_BOTTLE_ICON_ID,
                color = 0xFFFFD54F.toInt(),
                preferencesDataSource = preferencesDataSource,
            ),
        ).let { groupOverviewEvents(it, groupByReminderTime = true) }
    }
}

@MedTimerPreview
@Composable
private fun OverviewEventListPreview() {
    val selection = remember { SelectionListController<OverviewEvent> { it.stableKey } }
    MedTimerTheme {
        Surface {
            OverviewEventList(
                groups = rememberEventListPreviewGroups(),
                selection = selection,
                onEventClick = {},
                onEnterSelectionMode = {},
                onAction = { _, _ -> },
            )
        }
    }
}

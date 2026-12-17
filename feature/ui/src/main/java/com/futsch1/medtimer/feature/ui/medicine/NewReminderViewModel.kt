package com.futsch1.medtimer.feature.ui.medicine

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.fragment.findNavController
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.Interval
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.TimeFormatter
import com.futsch1.medtimer.core.ui.component.MedTimerTopAppBar
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.AppOptionsMenuHost
import com.futsch1.medtimer.feature.ui.AppOptionsViewModel
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class NewReminderViewModel @Inject constructor(
    private val medicineRepository: MedicineRepository,
    private val reminderRepository: ReminderRepository,
    timeFormatter: TimeFormatter,
) : ViewModel() {
    private val mutableState = MutableNewReminderState(timeFormatter)
    val state: NewReminderState = mutableState

    private var medicineId: Int = 0
    private var linkedReminderId: Int? = null
    val hasActiveLinkedReminder: Boolean
        get() = linkedReminderId != null && !mutableState.created

    fun startNewReminder(
        medicineId: Int,
        amount: Double
    ) {
        this.medicineId = medicineId
        val defaultTime = LocalTime.of(ReminderTime.DEFAULT_TIME / 60, ReminderTime.DEFAULT_TIME % 60)
        val defaultDateTime = LocalDateTime.of(LocalDate.now(), defaultTime)
        mutableState.draft = NewReminderDraft(
            time = defaultTime,
            intervalStart = defaultDateTime,
            threshold = amount.toInt().toString(),
            targetMedicineId = medicineId
        )
        mutableState.created = false
        mutableState.invalid = false
    }

    fun startNewLinkedReminder(source: Reminder) {
        medicineId = source.medicineRelId
        linkedReminderId = source.id
        mutableState.draft = NewReminderDraft(
            selectedType = ReminderType.LINKED,
            targetMedicineId = source.medicineRelId,
            time = LocalTime.MIDNIGHT,
        )
        mutableState.created = false
        mutableState.invalid = false
        viewModelScope.launch {
            mutableState.availableMedicines = medicineRepository.getAll().map { it.toNewReminderMedicine() }
                .toImmutableList()
        }
    }

    fun updateDraft(draft: NewReminderDraft) {
        mutableState.draft = draft
        mutableState.invalid = false
    }

    fun createReminder(): Boolean {
        val reminder = mutableState.draft.toReminder(mutableState.draft.targetMedicineId, linkedReminderId ?: 0)
        if (reminder == null) {
            mutableState.invalid = true
            return false
        }

        viewModelScope.launch {
            reminderRepository.create(reminder)
            mutableState.created = true
        }
        return true
    }
}

private fun Medicine.toNewReminderMedicine() = NewReminderMedicine(
    id = id,
    name = name,
    stockTrackingActive = isStockManagementActive(),
)

internal fun NewReminderDraft.toReminder(medicineId: Int, linkedReminderId: Int = 0): Reminder? = runCatching {
    val type = checkNotNull(selectedType)
    val timeMinutes = time.hour * 60 + time.minute
    val base = Reminder.default().copy(
        medicineRelId = medicineId,
        createdTime = Instant.now(),
        cycleStartDay = LocalDate.now().plusDays(1),
        instructions = "",
        time = ReminderTime(timeMinutes)
    )

    when (type) {
        ReminderType.TIME_BASED -> base.copy(amount = amount.trim())

        ReminderType.CONTINUOUS_INTERVAL -> base.copy(
            amount = amount.trim(),
            time = ReminderTime(intervalMinutes(Interval.MAX_INTERVAL_MINUTES), isDuration = true),
            intervalStart = intervalStart.atZone(ZoneId.systemDefault()).toInstant(),
            intervalStartsFromProcessed = intervalStartsFromProcessed,
        )

        ReminderType.WINDOWED_INTERVAL -> base.copy(
            amount = amount.trim(),
            time = ReminderTime(intervalMinutes(24 * 60), isDuration = true),
            windowedInterval = true,
            intervalStartTimeOfDay = dailyStart,
            intervalEndTimeOfDay = dailyEnd,
        )

        ReminderType.OUT_OF_STOCK -> base.copy(
            outOfStockThreshold = checkNotNull(DoseAmountParser.parseAmount(threshold)),
            outOfStockReminderType = when (stockReminderType) {
                NewReminderStockReminderType.ONCE -> Reminder.OutOfStockReminderType.ONCE
                NewReminderStockReminderType.ALWAYS -> Reminder.OutOfStockReminderType.ALWAYS
                NewReminderStockReminderType.DAILY -> Reminder.OutOfStockReminderType.DAILY
            },
        )

        ReminderType.EXPIRATION_DATE -> base.copy(
            expirationReminderType = when (expirationReminderType) {
                NewReminderExpirationReminderType.ONCE -> Reminder.ExpirationReminderType.ONCE
                NewReminderExpirationReminderType.DAILY -> Reminder.ExpirationReminderType.DAILY
            },
            periodStart = LocalDate.ofEpochDay(expirationDays.toLong()),
        )

        ReminderType.LINKED -> base.copy(
            amount = amount.trim(),
            time = ReminderTime(timeMinutes, isDuration = true),
            linkedReminderId = linkedReminderId,
        )

        ReminderType.REFILL -> error("Unsupported new reminder type: $type")
    }
}.getOrNull()

private fun NewReminderDraft.intervalMinutes(maxMinutes: Int): Int {
    val value = interval.toIntOrNull()?.coerceAtLeast(1) ?: 12
    return Interval(value, intervalUnit).minutesValue.coerceAtMost(maxMinutes)
}

@AndroidEntryPoint
class CalendarFragment : Fragment() {
    private val calendarScreenViewModel: CalendarScreenViewModel by viewModels()

    private val tagFilterViewModel: TagFilterViewModel by viewModels()
    private val appOptionsViewModel: AppOptionsViewModel by viewModels()

    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    private lateinit var appOptionsActions: AppOptionsActions

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appOptionsActions = appOptionsActionsFactory.create(this)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val navController = findNavController()
        return ComposeView(requireContext()).apply {
            setContent {
                MedTimerTheme {
                    Column {
                        MedTimerTopAppBar(
                            title = stringResource(R.string.calendar),
                            onNavigateUp = { navController.navigateUp() },
                            actions = {
                                AppOptionsMenuHost(
                                    fragment = this@CalendarFragment,
                                    actions = appOptionsActions,
                                    optionsViewModel = appOptionsViewModel,
                                    tagFilterViewModel = tagFilterViewModel,
                                    showTagFilter = false,
                                )
                            },
                        )
                        CalendarScreen(
                            viewModel = calendarScreenViewModel
                        )
                    }

                }
            }
        }
    }
}
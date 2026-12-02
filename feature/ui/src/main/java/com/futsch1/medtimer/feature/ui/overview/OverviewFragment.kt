package com.futsch1.medtimer.feature.ui.overview

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.feature.ui.symptoms.LogSymptomDialog
import com.futsch1.medtimer.feature.ui.symptoms.SymptomLogRequests
import com.futsch1.medtimer.feature.ui.symptoms.SymptomsViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.AppOptionsMenuHost
import com.futsch1.medtimer.feature.ui.AppOptionsViewModel
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import com.futsch1.medtimer.feature.ui.overview.actions.ActionsFactory
import com.futsch1.medtimer.feature.ui.overview.actions.ActionsVisitor
import com.futsch1.medtimer.feature.ui.overview.actions.Button
import com.futsch1.medtimer.feature.ui.overview.actions.MultipleActions
import com.futsch1.medtimer.feature.ui.overview.manualDose.ManualDoseDialog
import com.futsch1.medtimer.feature.ui.overview.manualDose.ManualDoseSaveResult
import com.futsch1.medtimer.feature.ui.overview.manualDose.ManualDoseViewModel
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewState
import com.futsch1.medtimer.feature.ui.overview.model.PastReminderEvent
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.withCreationCallback
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class OverviewFragment : Fragment() {
    @Inject
    lateinit var actionsVisitor: ActionsVisitor

    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    @Inject
    lateinit var overviewDayRequests: OverviewDayRequests

    private lateinit var appOptionsActions: AppOptionsActions
    private val appOptionsViewModel: AppOptionsViewModel by viewModels()

    private val tagFilterViewModel: TagFilterViewModel by activityViewModels()
    private val overviewViewModel: OverviewViewModel by viewModels(
        extrasProducer = {
            defaultViewModelCreationExtras.withCreationCallback<OverviewViewModel.Factory> { factory ->
                factory.create(tagFilterViewModel)
            }
        }
    )

    // The same instance ManualDoseDialog gets from hiltViewModel(): both use this fragment as the owner.
    @Inject
    lateinit var symptomLogRequests: SymptomLogRequests

    private val symptomsViewModel: SymptomsViewModel by viewModels()
    private val manualDoseViewModel: ManualDoseViewModel by viewModels()
    // The same instance RescheduleDialog gets from hiltViewModel(): both use this fragment as the owner.
    private val rescheduleViewModel: RescheduleViewModel by viewModels()

    private val appStoppedObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            if (!requireActivity().isChangingConfigurations) {
                overviewViewModel.onAppStopped()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionsVisitor.onRescheduleRequested = rescheduleViewModel::request
        appOptionsActions = appOptionsActionsFactory.create(this)
        requireActivity().lifecycle.addObserver(appStoppedObserver)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val showManualDoseDialog = rememberSaveable { mutableStateOf(false) }
            val symptoms by symptomsViewModel.history.collectAsStateWithLifecycle()
            var symptomDay by rememberSaveable { mutableStateOf<Long?>(null) }
            val symptomsById = symptoms.symptoms.associateBy { it.id }
            LaunchedEffect(symptomLogRequests) {
                symptomLogRequests.requests.collect { day ->
                    overviewViewModel.selectDay(day)
                    symptomDay = day.toEpochDay()
                }
            }

            MedTimerTheme {
                OverviewScreen(
                    viewModel = overviewViewModel,
                    onEventClick = ::onEventClick,
                    onAction = ::onAction,
                    onLogManualDose = {
                        showManualDoseDialog.value = true
                        manualDoseViewModel.reset()
                        manualDoseViewModel.setSelectedDateTime(overviewViewModel.state.day.atTime(LocalTime.now()))
                    },
                    onLogSymptom = { symptomDay = overviewViewModel.state.day.toEpochDay() },
                    symptomFooter = { day ->
                        val logs = symptoms.logs.filter { it.day == day.toEpochDay() }.sortedBy { it.recordedAt }
                        if (logs.isNotEmpty()) {
                            item(key = "symptom-header") {
                                Text(
                                    stringResource(com.futsch1.medtimer.core.ui.R.string.symptoms),
                                    Modifier.padding(start = 16.dp, top = 8.dp),
                                )
                            }
                            items(logs, key = { "symptom-${it.id}" }) { log ->
                                val symptom = symptomsById[log.symptomId]
                                if (symptom != null) {
                                    ListItem(trailingContent = { Text(log.value.toString()) }) { Text(symptom.name) }
                                }
                            }
                        }
                    },
                    topBarActions = {
                        AppOptionsMenuHost(
                            fragment = this@OverviewFragment,
                            actions = appOptionsActions,
                            optionsViewModel = appOptionsViewModel,
                            tagFilterViewModel = tagFilterViewModel,
                        )
                    },
                )

                if (showManualDoseDialog.value) {
                    ManualDoseDialog(
                        onLogged = { result -> handleManualDoseResult(result) { showManualDoseDialog.value = false } },
                        onDismissDialog = { showManualDoseDialog.value = false },
                    )
                }

                symptomDay?.let { day ->
                    LogSymptomDialog(symptoms, java.time.LocalDate.ofEpochDay(day), symptomsViewModel, onDismiss = { symptomDay = null })
                }
                RescheduleDialog()
            }
        }
    }

    private fun handleManualDoseResult(result: ManualDoseSaveResult, closeDialog: () -> Unit) {
        closeDialog()
        val event = result.event
        if (event == null) {
            Toast.makeText(requireContext(), getString(R.string.manual_dose_log_failed), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), getString(R.string.manual_dose_logged), Toast.LENGTH_SHORT).show()
            overviewDayRequests.request(OverviewDayRequest(result.day, listOf(event)))
        }
    }

    override fun onResume() {
        super.onResume()
        // The battery exemption may have been granted in system settings while we were away.
        overviewViewModel.refreshWarnings()
        if (overviewViewModel.initializedDay != LocalDate.now()) {
            jumpToToday()
            overviewViewModel.initializedDay = LocalDate.now()
        }
    }

    fun jumpToToday() {
        overviewViewModel.selectDay(LocalDate.now())
    }

    override fun onDestroy() {
        super.onDestroy()
        requireActivity().lifecycle.removeObserver(appStoppedObserver)
        appOptionsActions.onDestroy()
    }

    private fun onEventClick(event: OverviewEvent) {
        val editable = event is PastReminderEvent &&
                event.state != OverviewState.RAISED &&
                event.state != OverviewState.PENDING &&
                event.state != OverviewState.LOCATION
        if (editable) {
            EditEventSheetDialogFragment
                .newInstance(event.reminderEvent.reminderEventId)
                .show(parentFragmentManager, "EditEventDialog")
        } else {
            ShowMedicineSheetDialogFragment.newInstance(event.reminderId)
                .show(parentFragmentManager, "ShowMedicineDialog")
        }
    }

    private fun onAction(button: Button, events: List<OverviewEvent>) {
        val actions = if (events.size == 1) {
            ActionsFactory().createActions(events.first())
        } else {
            MultipleActions(events)
        } ?: return
        lifecycleScope.launch {
            actionsVisitor.startVisit(button).use {
                actions.buttonClicked(actionsVisitor)
            }
        }
    }
}

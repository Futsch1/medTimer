package com.futsch1.medtimer.feature.ui.medicine.medicineSettings

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.createCalendarEventIntent
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.MedicineStringFormatter
import com.futsch1.medtimer.core.ui.TimeFormatter
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.R
import com.futsch1.medtimer.feature.ui.medicine.NewReminderViewModel
import com.futsch1.medtimer.feature.ui.medicine.advancedReminderPreferences.DateEditHandler
import com.futsch1.medtimer.feature.ui.medicine.dialogs.NewReminderStockDialog
import com.futsch1.medtimer.feature.ui.medicine.dialogs.startStockReminder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class StockSettingsFragment : MedicinePreferences(
    R.xml.stock_settings,
    mapOf(
    ),
    mapOf(
    ),
    listOf()
) {
    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    @Inject
    lateinit var simulatedRemindersRepository: SimulatedReminders

    private lateinit var appOptionsActions: AppOptionsActions

    @Inject
    lateinit var dateEditHandler: DateEditHandler

    @Inject
    lateinit var timeFormatter: TimeFormatter

    @Inject
    lateinit var medicineStringFormatter: MedicineStringFormatter

    @Inject
    lateinit var commandBus: ReminderCommandBus

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    // The same instance NewReminderStockDialog gets from hiltViewModel(): both use this fragment as the owner.
    private val newReminderViewModel: NewReminderViewModel by viewModels()

    /** The medicine's unit while the stock reminder dialog is open, `null` while it is closed. */
    private var stockReminderDialogUnit by mutableStateOf<String?>(null)
    private var trackingMedicine by mutableStateOf<Medicine?>(null)
    private var trackingDialogOpen by mutableStateOf(false)
    private var trackingError by mutableStateOf(false)
    private var savingTracking by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appOptionsActions = appOptionsActionsFactory.create(this)
        stockReminderDialogUnit = savedInstanceState?.getString(STATE_STOCK_REMINDER_DIALOG_UNIT)
        trackingDialogOpen = savedInstanceState?.getBoolean(STATE_TRACKING_DIALOG) ?: false
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Hosts the Compose dialog inside this fragment's view, so it shares the fragment's lifecycle and view models.
        (view as ViewGroup).addView(
            ComposeView(requireContext()).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    MedTimerTheme {
                        val medicine = trackingMedicine
                        if (trackingDialogOpen && medicine != null) {
                            TrackingSettingsDialog(
                                initial = medicine.tracking,
                                saving = savingTracking,
                                hasSaveError = trackingError,
                                onDismiss = { trackingDialogOpen = false },
                                onSave = { configuration ->
                                    savingTracking = true
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        try {
                                            val saved = medicineRepository.configureTracking(medicine.id, configuration)
                                            trackingError = !saved
                                            if (saved) trackingDialogOpen = false
                                        } finally {
                                            savingTracking = false
                                        }
                                    }
                                },
                            )
                        }
                        stockReminderDialogUnit?.let { unit ->
                            NewReminderStockDialog(
                                medicineUnit = unit,
                                onCreated = ::stockReminderCreated,
                                onDismiss = { stockReminderDialogUnit = null },
                            )
                        }
                    }
                }
            },
            ViewGroup.LayoutParams(0, 0)
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_STOCK_REMINDER_DIALOG_UNIT, stockReminderDialogUnit)
        outState.putBoolean(STATE_TRACKING_DIALOG, trackingDialogOpen)
    }

    override val customOnClick: Map<String, (FragmentActivity, Preference) -> Unit>
        get() = mapOf(
            "stock_run_out_to_calendar" to { _, _ -> addToCalendar() },
            "stock_tracking_help" to { _, _ -> appOptionsActions.openHelp("stock-handling") },
            "stock_refill_now" to { _, _ -> refillNow() },
            "tracking_mode" to { _, _ ->
                trackingError = false
                trackingDialogOpen = true
            },
            "production_date" to { activity, preference ->
                dateEditHandler.show(
                    activity,
                    preference
                )
            },
            "expiration_date" to { activity, preference ->
                dateEditHandler.show(
                    activity,
                    preference
                )
            },
            "clear_dates" to { _, _ ->
                dataStore.putLong("production_date", 0)
                dataStore.putLong("expiration_date", 0)
            },
            "create_out_of_stock_reminder" to { _, _ -> showStockReminderDialog(ReminderType.OUT_OF_STOCK) },
            "create_expiration_date_reminder" to { _, _ -> showStockReminderDialog(ReminderType.EXPIRATION_DATE) }
        )

    override fun onStart() {
        super.onStart()
        simulatedRemindersRepository.requestWindow("stockSettings", 365)
    }

    override fun onStop() {
        super.onStop()
        simulatedRemindersRepository.releaseWindow("stockSettings")
    }

    override fun customSetup(modelData: Medicine) {
        val unit = MedicineHelper.getUnit(modelData)
        setupAmountEdit(findPreference("amount")!!, unit)
        setupAmountEdit(findPreference("stock_refill_size")!!, unit)

        observeRunOutDate(modelData.id)
    }

    override fun onModelDataUpdated(modelData: Medicine) {
        super.onModelDataUpdated(modelData)
        trackingMedicine = modelData
        val unit = MedicineHelper.getUnit(modelData)
        setupAmountEdit(findPreference("amount")!!, unit)
        setupAmountEdit(findPreference("stock_refill_size")!!, unit)
        findPreference<Preference>("tracking_mode")?.summary = modelData.tracking?.displayUnit

        findPreference<EditTextPreference>("amount")!!.summary =
            MedicineHelper.formatAmount(modelData.amount, modelData)
        findPreference<EditTextPreference>("stock_refill_size")!!.summary =
            MedicineHelper.formatAmount(modelData.refillSize, modelData)
        if (modelData.isOutOfStock()) {
            findPreference<EditTextPreference>("amount")!!.setIcon(com.futsch1.medtimer.core.ui.R.drawable.exclamation_triangle_fill)
        } else {
            findPreference<EditTextPreference>("amount")!!.icon = null
        }
        if (modelData.hasExpired()) {
            findPreference<Preference>("expiration_date")!!.setIcon(com.futsch1.medtimer.core.ui.R.drawable.ban)
        } else {
            findPreference<Preference>("expiration_date")!!.icon = null
        }
        findPreference<Preference>("production_date")!!.summary =
            if (modelData.productionDate != LocalDate.EPOCH) {
                timeFormatter.localDateToString(modelData.productionDate)
            } else {
                ""
            }
        findPreference<Preference>("expiration_date")!!.summary =
            if (modelData.expirationDate != LocalDate.EPOCH) {
                timeFormatter.localDateToString(modelData.expirationDate)
            } else {
                ""
            }
    }

    private fun observeRunOutDate(medicineId: Int) {
        lifecycleScope.launch {
            simulatedRemindersRepository.stockRunOutDates
                .collect { dates ->
                    val runOutDate = dates[medicineId]
                    val simulatedThrough = simulatedRemindersRepository.simulatedThrough.value
                    val summary = medicineStringFormatter.getStockRunOutText(runOutDate, simulatedThrough)
                    withContext(mainDispatcher) {
                        findPreference<EditTextPreference>("stock_run_out_date")?.summary = summary

                        findPreference<Preference>("stock_run_out_to_calendar")?.isVisible =
                            runOutDate != null && runOutDate != LocalDate.MAX
                        findPreference<Preference>("create_out_of_stock_reminder")?.isVisible = runOutDate != null
                    }
                }
        }
    }

    private fun addToCalendar() {
        val date = simulatedRemindersRepository.stockRunOutDates.value[dataStore.modelData.id]
        if (date != null && date != LocalDate.MAX) {
            val intent =
                createCalendarEventIntent(
                    "💊 " + context?.getString(com.futsch1.medtimer.core.ui.R.string.out_of_stock_notification_title) + " - " + dataStore.modelData.name,
                    date
                )
            try {
                startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    com.futsch1.medtimer.core.ui.R.string.no_calendar_app,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun refillNow() {
        val medicineId = dataStore.modelData.id
        applicationScope.launch { commandBus.processRefill(medicineId) }
    }

    private fun showStockReminderDialog(type: ReminderType) {
        val medicine = dataStore.modelData
        newReminderViewModel.startStockReminder(medicine, type)
        stockReminderDialogUnit = MedicineHelper.getUnit(medicine)
    }

    private fun stockReminderCreated() {
        Toast.makeText(requireContext(), com.futsch1.medtimer.core.ui.R.string.successfully_created_reminder, Toast.LENGTH_LONG).show()
        stockReminderDialogUnit = null
    }

    private companion object {
        const val STATE_STOCK_REMINDER_DIALOG_UNIT = "stockReminderDialogUnit"
        const val STATE_TRACKING_DIALOG = "trackingDialogOpen"
    }
}

fun EditText.addDoubleValidator() {
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            // Only afterTextChanged required
        }

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            // Only afterTextChanged required
        }

        override fun afterTextChanged(s: Editable?) {
            if (s == null || s.toString().isEmpty()) return

            val parsed: Double? = DoseAmountParser.parseAmount(s.toString())
            if (parsed == null || parsed.isNaN() || parsed < 0.0) {
                // If the input is not a valid double, remove the last character
                s.delete(s.length - 1, s.length)
            }
        }
    })
}

fun setupAmountEdit(editTextPreference: EditTextPreference, unit: String = "") {
    editTextPreference.setOnBindEditTextListener { editText ->
        editText.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        editText.hint = unit.takeIf(String::isNotBlank)
        editText.addDoubleValidator()
        editText.keyListener = DigitsKeyListener.getInstance(Locale.getDefault(), false, true)
    }
}

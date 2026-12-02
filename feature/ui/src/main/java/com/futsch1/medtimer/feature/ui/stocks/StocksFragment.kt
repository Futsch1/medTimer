package com.futsch1.medtimer.feature.ui.stocks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.medicine.NewReminderViewModel
import com.futsch1.medtimer.feature.ui.medicine.dialogs.NewReminderStockDialog
import com.futsch1.medtimer.feature.ui.medicine.dialogs.startStockReminder
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class StocksFragment : Fragment() {
    private val viewModel: StocksViewModel by viewModels()
    private val newReminderViewModel: NewReminderViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MedTimerTheme {
                    val forecasts by viewModel.forecasts.collectAsStateWithLifecycle()
                    var reminderMedicineId by rememberSaveable { mutableStateOf<Int?>(null) }
                    StocksScreen(
                        forecasts = forecasts,
                        onRefill = viewModel::refill,
                        onConfigureRefill = { medicineId ->
                            findNavController().navigate(StocksFragmentDirections.actionStocksFragmentToStocksStockSettingsFragment(medicineId))
                        },
                        onCreateReminder = { medicine ->
                            newReminderViewModel.startStockReminder(medicine, ReminderType.OUT_OF_STOCK)
                            reminderMedicineId = medicine.id
                        },
                        onEnableReminder = viewModel::enableStockReminder,
                    )
                    val medicine = forecasts?.firstOrNull { it.medicine.id == reminderMedicineId }?.medicine
                    if (medicine != null && newReminderViewModel.state.draft.selectedType == ReminderType.OUT_OF_STOCK) {
                        NewReminderStockDialog(
                            medicineUnit = MedicineHelper.getUnit(medicine),
                            onCreated = { reminderMedicineId = null },
                            onDismiss = { reminderMedicineId = null },
                            viewModel = newReminderViewModel,
                        )
                    }
                }
            }
        }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}

package com.futsch1.medtimer.feature.ui.medicine

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.Navigation.findNavController
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.ui.ScreenTestTags
import com.futsch1.medtimer.core.ui.component.MedTimerTopAppBar
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.AppOptionsMenuHost
import com.futsch1.medtimer.feature.ui.AppOptionsViewModel
import com.futsch1.medtimer.feature.ui.R
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import com.futsch1.medtimer.feature.ui.medicine.dialogs.AddMedicineDialog
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.withCreationCallback
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MedicinesFragment : Fragment() {
    @Inject
    lateinit var medicineRepository: MedicineRepository

    @Inject
    lateinit var simulatedRemindersRepository: SimulatedReminders

    @Inject
    lateinit var medicinesMenu: MedicinesMenu

    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    private lateinit var appOptionsActions: AppOptionsActions
    private val appOptionsViewModel: AppOptionsViewModel by viewModels()
    private val tagFilterViewModel: TagFilterViewModel by activityViewModels()
    private val medicinesScreenViewModel: MedicinesScreenViewModel by viewModels(
        extrasProducer = {
            defaultViewModelCreationExtras.withCreationCallback<MedicinesScreenViewModel.Factory> { factory ->
                factory.create(
                    tagFilterViewModel
                )
            }
        }
    )

    override fun onStart() {
        super.onStart()
        simulatedRemindersRepository.requestWindow("medicines", 365)
    }

    override fun onStop() {
        super.onStop()
        simulatedRemindersRepository.releaseWindow("medicines")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appOptionsActions = appOptionsActionsFactory.create(this)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        medicinesMenu.medicinesProvider = { medicinesScreenViewModel.medicines.value }

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                var showAddMedicine by rememberSaveable { mutableStateOf(false) }
                MedTimerTheme {
                    Column(Modifier.testTag(ScreenTestTags.MEDICINES)) {
                        MedTimerTopAppBar(
                            title = stringResource(com.futsch1.medtimer.core.ui.R.string.tab_medicine),
                            actions = {
                                MedicinesMenuActions(medicinesMenu)
                                AppOptionsMenuHost(
                                    fragment = this@MedicinesFragment,
                                    actions = appOptionsActions,
                                    optionsViewModel = appOptionsViewModel,
                                    tagFilterViewModel = tagFilterViewModel,
                                )
                            },
                        )
                        MedicinesScreen(
                            medicinesScreenViewModel,
                            onMedicineAdd = { showAddMedicine = true },
                            onMedicineDelete = { medicineId -> deleteItem(medicineId) },
                            onMedicineEdit = { medicineId -> navigateToMedicineId(medicineId) },
                            onMedicineMove = { medicineId, newPosition ->
                                lifecycleScope.launch {
                                    medicineRepository.move(medicineId, newPosition)
                                }
                            },
                            onOpenHelp = { appOptionsActions.openHelp("getting-started") }
                        )
                    }
                    if (showAddMedicine) {
                        AddMedicineDialog(
                            onConfirm = { name ->
                                showAddMedicine = false
                                addMedicine(name)
                            },
                            onDismissRequest = { showAddMedicine = false },
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        appOptionsActions.onDestroy()
    }

    private fun deleteItem(medicineId: Int) {
        lifecycleScope.launch { medicineRepository.delete(medicineId) }
    }

    private fun addMedicine(name: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val medicine = Medicine.default()
                .copy(name = name, sortOrder = medicineRepository.getHighestSortOrder())
            val id = medicineRepository.create(medicine)
            navigateToMedicineId(id)
        }
    }

    private fun navigateToMedicineId(medicineId: Int) {
        val navController = findNavController(this.requireView())
        if (navController.currentDestination?.id == R.id.medicinesFragment) {
            val action = MedicinesFragmentDirections.actionMedicinesFragmentToEditMedicineFragment(
                medicineId
            )
            navController.navigate(action)
        }
    }
}
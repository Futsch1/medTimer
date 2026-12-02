package com.futsch1.medtimer.feature.ui.medicine

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.view.setPadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.Navigation.findNavController
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.dpToPx
import com.futsch1.medtimer.core.common.helpers.showSoftKeyboard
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
import com.futsch1.medtimer.feature.ui.BuildConfig
import com.futsch1.medtimer.feature.ui.R
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.withCreationCallback
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class MedicinesFragment : Fragment() {
    @Inject
    @Dispatcher(MedTimerDispatchers.IO)
    lateinit var dispatcher: CoroutineDispatcher

    @Inject
    @Dispatcher(MedTimerDispatchers.Main)
    lateinit var mainDispatcher: CoroutineDispatcher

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
                        onMedicineAdd = { addMedicine() },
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

    private fun addMedicine() {
        val textInputLayout = TextInputLayout(requireContext())
        val editText = TextInputEditText(requireContext())
        editText.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        editText.setHint(com.futsch1.medtimer.core.ui.R.string.medicine_name)
        editText.setSingleLine()
        editText.id = R.id.medicineName
        if (!BuildConfig.DEBUG) {
            editText.postDelayed({ editText.showSoftKeyboard() }, 200)
        }

        textInputLayout.addView(editText)
        textInputLayout.setPadding(requireContext().resources.dpToPx(16f).toInt())

        val builder = getAlertBuilder(textInputLayout, editText)
        val dialog = builder.create()
        dialog.show()
    }

    private fun getAlertBuilder(
        textInputLayout: TextInputLayout?,
        editText: TextInputEditText
    ): MaterialAlertDialogBuilder {
        return MaterialAlertDialogBuilder(requireContext())
            .setView(textInputLayout)
            .setTitle(com.futsch1.medtimer.core.ui.R.string.add_medicine)
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _: DialogInterface?, _: Int ->
                val text = editText.getText() ?: return@setPositiveButton

                lifecycleScope.launch(dispatcher) {
                    val highestSortOrder = medicineRepository.getHighestSortOrder()
                    val medicine = Medicine.default()
                        .copy(name = text.toString().trim(), sortOrder = highestSortOrder)
                    val medicineId = medicineRepository.create(medicine)
                    withContext(mainDispatcher) { navigateToMedicineId(medicineId) }
                }
            }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { dialog, _ -> dialog.dismiss() }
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
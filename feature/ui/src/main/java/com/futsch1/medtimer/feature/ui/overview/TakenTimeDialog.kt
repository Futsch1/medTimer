package com.futsch1.medtimer.feature.ui.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedTimerDatePickerDialog
import com.futsch1.medtimer.core.ui.component.MedTimerTimePickerDialog

/** Shows the Taken at picker pending in [viewModel]; shows nothing while none is pending. */
@Composable
fun TakenTimeDialog(viewModel: TakenTimeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    state?.let { pending ->
        // Every step starts a fresh picker instead of reusing the previous one's state.
        key(pending.revision) {
            when (pending.step) {
                TakenTimePickerState.Step.TIME -> MedTimerTimePickerDialog(
                    initialTime = pending.time,
                    onConfirm = viewModel::confirmTime,
                    onDismissRequest = viewModel::cancel,
                    title = if (pending.isRetry) {
                        stringResource(R.string.taken_time_in_future)
                    } else {
                        stringResource(R.string.taken_on_date, pending.dateText)
                    },
                    dismissLabel = R.string.change_date,
                    onDismissButtonClick = viewModel::changeDate,
                )

                TakenTimePickerState.Step.DATE -> MedTimerDatePickerDialog(
                    initialDate = pending.date,
                    onConfirm = viewModel::confirmDate,
                    onDismissRequest = viewModel::cancelDate,
                    maxDate = pending.today,
                )
            }
        }
    }
}

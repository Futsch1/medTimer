package com.futsch1.medtimer.feature.ui.symptoms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SymptomsViewModel @Inject constructor(private val repository: SymptomRepository) : ViewModel() {
    val history = repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SymptomHistory())

    fun save(symptom: Symptom, onSaved: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onSaved(repository.save(symptom)) }
    }

    fun log(symptom: Symptom, day: LocalDate, value: Int, onSaved: (Boolean) -> Unit) {
        viewModelScope.launch { onSaved(repository.log(symptom.id, day, Instant.now(), value)) }
    }
}

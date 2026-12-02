package com.futsch1.medtimer.feature.ui.symptoms

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SymptomLogRequests @Inject constructor() {
    private val days = Channel<LocalDate>(Channel.CONFLATED)
    val requests = days.receiveAsFlow()

    fun open(day: LocalDate) {
        days.trySend(day)
    }
}

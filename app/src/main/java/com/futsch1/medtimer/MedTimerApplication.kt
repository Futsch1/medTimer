package com.futsch1.medtimer

import android.app.Application
import com.futsch1.medtimer.symptoms.SymptomReminderScheduler
import javax.inject.Inject
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedTimerApplication : Application() {
    @Inject lateinit var symptomReminderScheduler: SymptomReminderScheduler

    override fun onCreate() {
        super.onCreate()
        symptomReminderScheduler.observeChanges()
    }
}

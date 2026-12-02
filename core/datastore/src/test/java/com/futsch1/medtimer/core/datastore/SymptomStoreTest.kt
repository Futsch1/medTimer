package com.futsch1.medtimer.core.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class SymptomStoreTest {
    @Test
    fun `daily logging replaces a same day entry and on demand records multiple entries`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SymptomStore(context, dispatcher)
        store.restore(SymptomHistory())
        assertTrue(store.save(Symptom(name = "Symptom A", minimum = 0, maximum = 10, reminderMinute = 540)))
        assertTrue(store.save(Symptom(name = "Symptom B", minimum = 0, maximum = 4)))
        val day = LocalDate.of(2026, 1, 25)
        val now = Instant.parse("2026-01-25T10:00:00Z")

        assertTrue(store.log(1, day, now, 3))
        assertTrue(store.log(1, day, now.plusSeconds(60), 5))
        assertTrue(store.log(2, day, now, 1))
        assertTrue(store.log(2, day, now.plusSeconds(60), 3))
        assertFalse(store.log(2, day, now, 5))
        assertFalse(store.save(store.read().symptoms.first().copy(maximum = 5)))

        val snapshot = store.read()
        assertEquals(listOf(5, 1, 3), snapshot.logs.map { it.value })
        assertEquals(snapshot, SymptomStore(context, dispatcher).read())
        assertTrue(store.save(snapshot.symptoms.first().copy(archived = true)))
        assertFalse(store.log(1, day, now, 5))
        assertEquals(3, store.read().logs.size)
    }
}

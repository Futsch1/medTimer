package com.futsch1.medtimer.feature.ui.medicine.medicineSettings

import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackingMode
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.mock
import kotlin.test.assertEquals

class MedicineDataStoreTest {
    @Test
    fun `refill uses the configured substance unit and stores physical units`() = runTest {
        val tracking = MedicineTracking(TrackingMode.DOSAGE, "pill", listOf(SubstanceStrength("X", 45.0, "mg")))
        val medicine = Medicine.default().copy(tracking = tracking, refillSize = 100.0)
        val store = MedicineDataStore(medicine, mock(), mock(), backgroundScope)

        assertEquals("4500", store.getString("stock_refill_size", null))
        store.putString("stock_refill_size", "90 mg")
        assertEquals(100.0, store.modelData.refillSize)

        store.putString("stock_refill_size", "90")
        assertEquals(2.0, store.modelData.refillSize)
        assertEquals("90", store.getString("stock_refill_size", null))
    }
}

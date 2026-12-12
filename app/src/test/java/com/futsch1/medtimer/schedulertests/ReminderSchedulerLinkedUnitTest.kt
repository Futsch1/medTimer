package com.futsch1.medtimer.schedulertests

import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.schedulertests.TestHelper.assertReminded
import com.futsch1.medtimer.schedulertests.TestHelper.assertRemindedAtIndex
import org.junit.Test
import kotlin.test.assertEquals

class ReminderSchedulerLinkedUnitTest {
    @Test
    fun sourceReminderNotRemindedYet() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(0)

        val medicineWithReminders = TestHelper.buildTestMedicine(1, "Test")
        val reminderSource = TestHelper.buildReminder(1, 1, "1", 480, 1)
        medicineWithReminders.reminders.add(reminderSource)
        val reminderLinked = TestHelper.buildReminder(1, 2, "2", 60, 1).copy(
            linkedReminderId = 1
        )
        medicineWithReminders.reminders.add(reminderLinked)

        val medicineList = mutableListOf(medicineWithReminders)

        val reminderEventList: List<ReminderEvent> = mutableListOf()

        val scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertEquals(1, scheduledReminders.size)
        assertEquals(1, scheduledReminders[0].reminder.id)
    }

    @Test
    fun scheduleLinkedReminder() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(0)

        val medicineWithReminders = TestHelper.buildTestMedicine(1, "Test")
        val reminderSource = TestHelper.buildReminder(1, 1, "1", 480, 1)
        medicineWithReminders.reminders.add(reminderSource)
        val reminderLinked = TestHelper.buildReminder(1, 2, "2", 60, 1).copy(linkedReminderId = 1)
        medicineWithReminders.reminders.add(reminderLinked)

        val medicineList = mutableListOf(medicineWithReminders)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()
        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 480)))
        // Reminder 1 only raised, but not processed
        var scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource
        )

        // Now it was also processed
        reminderEventList[0] = reminderEventList[0].copy(processedTimestamp = TestHelper.on(1, 481))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(1, 541),
            medicineWithReminders.toMedicine(),
            reminderLinked,
            0
        )
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource,
            1
        )

        val reminderEvent = TestHelper.buildReminderEvent(2, TestHelper.on(1, 541)).copy(processedTimestamp = TestHelper.on(1, 542))
        reminderEventList.add(reminderEvent)
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource
        )

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(2, 480)).copy(processedTimestamp = TestHelper.on(2, 484)))
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(2, 544),
            medicineWithReminders.toMedicine(),
            reminderLinked,
            0
        )
    }

    @Test
    fun scheduleLinkedReminderForAnotherMedicine() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(0)
        val sourceMedicine = TestHelper.buildTestMedicine(1, "Source")
        val targetMedicine = TestHelper.buildTestMedicine(2, "Target")
        val source = TestHelper.buildReminder(1, 1, "1", 480, 1)
        val linked = TestHelper.buildReminder(2, 2, "1", 60, 1).copy(linkedReminderId = source.id)
        sourceMedicine.reminders.add(source)
        targetMedicine.reminders.add(linked)
        val reminderEvent = TestHelper.buildReminderEvent(source.id, TestHelper.on(1, 480))
            .copy(processedTimestamp = TestHelper.on(1, 481))

        val scheduled = scheduler.schedule(
            listOf(sourceMedicine.toMedicine(), targetMedicine.toMedicine()),
            listOf(reminderEvent),
        )

        assertRemindedAtIndex(
            scheduled,
            TestHelper.on(1, 541),
            targetMedicine.toMedicine(),
            linked,
            0,
        )
    }

    @Test
    fun scheduleTwoLinkedReminders() {
        val scheduler = ReminderSchedulerUnitTest.getScheduler(1)

        val medicineWithReminders = TestHelper.buildTestMedicine(1, "Test")
        val reminderSource = TestHelper.buildReminder(1, 1, "1", 480, 1)
        medicineWithReminders.reminders.add(reminderSource)
        val reminderLinked1 = TestHelper.buildReminder(1, 2, "2", 60, 1).copy(linkedReminderId = 1)
        medicineWithReminders.reminders.add(reminderLinked1)
        val reminderLinked2 = TestHelper.buildReminder(1, 3, "2", 60, 1).copy(linkedReminderId = 2)
        medicineWithReminders.reminders.add(reminderLinked2)

        val medicineList = mutableListOf(medicineWithReminders)

        val reminderEventList: MutableList<ReminderEvent> = mutableListOf()
        var scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertReminded(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource
        )
        assertEquals(1, scheduledReminders.size)

        reminderEventList.add(TestHelper.buildReminderEvent(1, TestHelper.on(1, 480)).copy(processedTimestamp = TestHelper.on(1, 481)))

        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(1, 541),
            medicineWithReminders.toMedicine(),
            reminderLinked1,
            0
        )
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource,
            1
        )
        assertEquals(2, scheduledReminders.size)

        var reminderEvent = TestHelper.buildReminderEvent(2, TestHelper.on(1, 541))
        reminderEvent = reminderEvent.copy(processedTimestamp = TestHelper.on(1, 542))
        reminderEventList.add(reminderEvent)
        scheduledReminders = scheduler.schedule(medicineList.map { it.toMedicine() }, reminderEventList)
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(1, 602),
            medicineWithReminders.toMedicine(),
            reminderLinked2,
            0
        )
        assertRemindedAtIndex(
            scheduledReminders,
            TestHelper.on(2, 480),
            medicineWithReminders.toMedicine(),
            reminderSource,
            1
        )
    }
}

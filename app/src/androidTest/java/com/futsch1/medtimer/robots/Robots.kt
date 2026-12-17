package com.futsch1.medtimer.robots

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.ComposeTestRule

/**
 * Builds the robot graph. One construction site, so a robot that starts needing another is wired
 * here rather than by giving the test base another field.
 */
class Robots(rule: ComposeTestRule) {

    private val ui = ComposeUi(rule)

    val dialogs = DialogRobot(ui)
    val pickers = MaterialPickers()
    val composePickers = ComposePickers(ui)
    val preferences = PreferenceScreenRobot(ui, dialogs)
    val navigation = NavigationRobot(ui)
    val menus = MenuRobot(ui)

    private val calendarEvents = CalendarEventsRobot(ui)

    val overview = OverviewRobot(ui)
    val medicines = MedicinesRobot(ui, navigation)
    val statistics = StatisticsRobot(ui, calendarEvents)
    val settings = SettingsRobot(menus, preferences)
    val notifications = NotificationShadeRobot()
    val toast = ToastRobot()

    val reminderSettings = ReminderSettingsRobot(ui, preferences, pickers, composePickers, dialogs)
    val reminders = ReminderListRobot(ui, reminderSettings)
    private val iconPicker = IconColorPickerRobot()
    val medicineEditor = MedicineEditorRobot(ui, menus, preferences, composePickers, iconPicker)
    val medicineSettings = MedicineSettingsRobot(menus, preferences, iconPicker)
    val eventEditor = EventEditorRobot(ui, overview, composePickers)
    val manualDose = ManualDoseRobot(ui, overview, composePickers)
    val tags = TagsRobot(menus, dialogs)
    val notes = MedicineNotesRobot(menus, ui)
    val calendar = MedicineCalendarRobot(menus, calendarEvents)
    val appIntro = AppIntroRobot(ui, menus)
    val alarm = AlarmScreenRobot()
    val shareSheet = ShareSheetRobot()
    val export = ExportRobot(menus, shareSheet)

    fun getString(@StringRes textRes: Int): String = ui.getString(textRes)
}

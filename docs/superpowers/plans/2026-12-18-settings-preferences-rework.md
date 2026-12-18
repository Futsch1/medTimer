# Global Settings Rework — Implementation Plan

**Date:** 2026-12-18  
**Status:** Open presentation decisions resolved (see below); implementation in progress

## Goal

Make the global Settings screen easier to scan and understand by grouping preferences around user outcomes. Improve the layout and selected wording without changing what the preferences do or invalidating existing users' saved choices.

The [domain glossary](../../../CONTEXT.md) defines the settings terminology used below.

## Scope and constraints

- Cover only **Global settings**, opened from the main overflow menu. Per-medicine settings, per-reminder settings, and backup/restore actions are out of scope.
- Change grouping, layout, navigation, labels, and summaries only where agreed. Preserve every existing capability, preference key, default, and behavior.
- Do not add a dependency or a Room migration. In particular, keep `repeat_reminders` and the other stored keys unchanged so existing preferences and backups remain compatible.
- Keep the root as categories, with one intentional exception: a seventh direct link to **Notifications missing or late** help.
- Do not enable the currently disabled `app_authentication` preference or otherwise change permission, location, or conditional-visibility behavior as part of this reorganization.

## Current baseline

The current root in `feature/ui/src/main/res/xml/root_preferences.xml` has six destinations, in this order:

1. Notification and reminder settings
2. Alarm settings
3. Snooze settings
4. Display settings
5. Privacy settings
6. Weekend mode

The current distribution mixes different user goals:

- `feature/ui/src/main/res/xml/notification_settings.xml` contains Android notification-channel links, reminder scheduling and response rules, notification presentation, battery optimization, and the diagnostic Help link.
- `feature/ui/src/main/res/xml/display_settings.xml` contains notification presentation, Overview grouping/visibility, and general display preferences.
- `feature/ui/src/main/java/com/futsch1/medtimer/feature/ui/preferences/NotificationSettingsFragment.kt` owns the click/change listeners for channel links, DND, automatic repeats, dismissal/skip interaction, scheduling, battery optimization, and Help. Moving XML rows without moving or sharing these controllers would break behavior.
- `feature/ui/src/main/res/navigation/navigation.xml` currently wires the root destinations and the notification-to-repeat destination. `PreferencesFragment.kt` also contains theme-related setup that must be traced before moving the theme row.

## Agreed target structure

### Root order

1. **Reminder behavior**
2. **Notifications**
3. **Alarms & snooze**
4. **Overview**
5. **Privacy & security**
6. **General & system**
7. **Notifications missing or late** — a direct Help link, not another settings category

The direct link keeps its existing label and opens the existing `notifications-missing-or-late` Help topic. Remove the old link from the notification/settings detail screen when the root link is introduced.

### Category contents

| Category               | Agreed contents and layout                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| ---------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Reminder behavior**  | Two sections: **Scheduling** contains **Reminder scheduling** (`reminder_scheduling_mode`) and **Weekend mode** (`weekend_mode` destination). **After a reminder appears** contains **Automatic repeats** (`repeat_reminders_preferences` destination), **Action when dismissing notification** (`dismiss_notification_action`), and **Reminders cannot be skipped** (`cannot_skip_reminders`). Weekend mode is directly visible in Scheduling, not nested inside Automatic repeats.           |
| **Notifications**      | Notification presentation and interaction choices: **Big notification buttons** (`big_notifications`), **Combine same time notifications** (`combine_notifications`), **Persistent reminders on lock screen** (`sticky_on_lockscreen`), and **Always play notification sound** (`override_dnd`). The exact row order and whether this short list needs sections are still open.                                                                                                                |
| **Alarms & snooze**    | Keep one root category with two sections: **Full-screen alarms** contains the existing alarm sound, vibration, volume-ramp, and ringtone rows; **Snoozing** contains the existing snooze duration and location/home-location rows. Preserve flavor-specific location behavior and permission flows.                                                                                                                                                                                            |
| **Overview**           | Overview-specific grouping and visible event details: **Group entries by reminder time in overview** (`group_overview_events`), **Show taken time in overview** (`show_taken_time_in_overview`), **Show reminded time in overview** (`show_reminded_time_in_overview`), and **Show stock changes in overview** (`show_stock_changes_in_overview`).                                                                                                                                             |
| **Privacy & security** | One flat list, without internal sections: **Require authentication to open the app** (`app_authentication`), **Block screen capture** (`window_flag_secure`), **Hide medication name in notification** (`hide_med_name`), and **Disable home screen widgets** (`disable_widget`). Hide medication name remains in Privacy & security. Final row order is not yet agreed.                                                                                                                       |
| **General & system**   | Two sections: **Display** contains **Relative date/time** (`use_relative_date_time`), **Use system setting for date/time format** (`system_locale`), and **Theme** (`theme`). **Android configuration** contains the three existing notification-channel destinations (`notification_settings_default`, `notification_settings_high`, `notification_settings_out_of_stock`) and **Ignore battery optimization** (`ignore_battery_optimization`). Troubleshooting is not part of this category. |

### Approved wording change

Rename **Repeat reminders** to **Automatic repeats**, using the summary:

> Automatically show the reminder again until it is marked taken or skipped

Apply the name to the destination/screen title as well as the row where appropriate. Preserve the stored key `repeat_reminders`, the existing link key `repeat_reminders_preferences`, and the repeat behavior. This is distinct from a user-initiated **Snooze** and from a recurring reminder schedule.

## Resolved decisions

Resolved during implementation, per the plan's instruction to select the most appropriate approach:

- **Help link treatment:** the seventh row is a plain `Preference` row at the root bottom with the existing
  `question_circle` icon, like the other rows. No divider or extra separator; the visual distinction comes from its
  help-topic destination.
- **Root category icons:** reuse existing drawables — Reminder behavior `repeat`, Notifications `bell`, Alarms &
  snooze `alarm`, Overview `display`, Privacy & security `shield_lock`, General & system `gear`. No new root
  summaries; the old `weekend_mode` summary moves away with the weekend-mode row's old root position.
- **Row orders:** Notifications and Overview are flat lists in the order listed in the table above. Privacy &
  security is flat: authentication, block screen capture, hide medication name, disable widgets. General & system
  keeps the Display rows then the Android configuration rows, in the order listed.
- **Sections:** Notifications and Overview are flat; Privacy & security is flat; Reminder behavior, Alarms &
  snooze, and General & system use the sections listed above.
- **Fragment/destination refactor:** `NotificationSettingsFragment` is split by controller ownership:
  - new `ReminderBehaviorFragment` owns scheduling (`reminder_scheduling_mode`), the exact-alarm permission
    dialog, rescheduling, `cannot_skip_reminders`, and the weekend-mode and automatic-repeats link rows;
  - new `NotificationsFragment` owns `big_notifications`, `combine_notifications`, `sticky_on_lockscreen`, and
    `override_dnd` including the DND permission flow and sticky-row API-34 visibility;
  - `AlarmSettingsFragment` and `SnoozeSettingsFragment` merge into one `AlarmsAndSnoozeFragment` (alarm rows +
    ringtone dialog handling + all snooze/location logic), so one screen covers the two sections;
  - new `OverviewSettingsFragment` is a trivial data-store-only screen;
  - `PrivacyPreferencesFragment` is kept, with its XML rows reordered and the destination retitled;
  - new `GeneralSystemFragment` owns the theme row (including the theme-change activity restart previously wired
    in dead root code), the three notification-channel intents, and battery optimization;
  - `PreferencesFragment` stays the root: six category links plus the direct Help link; its dead `setupTheme()`
    (theme row no longer on root) is removed.
- **Labels:** new English strings for the six categories and the six section headers as spelled in the tables
  above. **Repeat reminders** is renamed to **Automatic repeats** with the approved summary, applied to the row,
  the destination label, and the detail-screen title. The old `notification_reminder_settings`, `alarm_settings`,
  `snooze_settings`, `display_settings`, and `privacy_settings` titles are removed from the default strings and
  all locale files, since nothing references them afterwards.

## Implementation tasks

1. **Resolve the open presentation choices.** ✅ Done — decisions recorded in [Resolved decisions](#resolved-decisions) above.
2. **Refactor preference resources and navigation.** Update `root_preferences.xml`, the existing detail XML files, and add/rename category resources only as needed for the agreed structure. Update `feature/ui/src/main/res/navigation/navigation.xml` and the relevant fragments in `feature/ui/src/main/java/com/futsch1/medtimer/feature/ui/preferences/`. Move each preference together with its controller: channel intents, DND permission handling, scheduling/rescheduling, battery optimization, repeat navigation, Help navigation, theme handling, and lock-screen visibility must continue to work from their new screens.
3. **Preserve preference contracts.** Review `core/datastore` and `core/domain` preference definitions before editing. Keep keys, defaults, dependencies, backup/restore behavior, and the dismissal/cannot-skip interaction unchanged. Verify both `full` and `foss` variants, especially location-based snooze and any flavor-specific visibility.
4. **Update user-facing text and Help.** Add/change strings using the project's localization conventions. Audit `docs/help/notification-options.md`, `docs/help/notifications-missing-or-late.md`, `docs/help/review-events.md`, and any other Help topic or contextual hint that names the old destinations or **Repeat reminders**. Update affected screenshots only when they become inaccurate, using synthetic medication data. Add a concise `CHANGELOG.md` entry under `[Unreleased]` when the user-visible change is implemented.
5. **Update focused tests.** Review `app/src/androidTest/java/com/futsch1/medtimer/robots/SettingsRobot.kt`, `PreferenceScreenRobot.kt`, `app/src/androidTest/java/com/futsch1/medtimer/NotificationTest.kt`, and the preference tests under `feature/ui/src/test/java/com/futsch1/medtimer/feature/ui/preferences/`. Add or adjust focused coverage for every new root destination, the direct Help link, moved preference controllers, and preserved conditional behavior; do not rely only on screenshot changes.

## Verification

- Run focused JVM tests for affected modules, then `./gradlew testFullDebugUnitTest` and `./gradlew testFossDebugUnitTest` as feasible.
- Run `./gradlew assembleDebug` and `./gradlew lint` before merging the eventual implementation.
- After Help changes, run `./gradlew :app:validateHelpGuide` following the debug build and review the affected Help topics and screenshots against the current UI.
- Run only added/changed instrumented tests individually on an emulator; do not run the full connected suite locally. Include navigation, permission cancellation/approval, preference persistence, and full/foss location-snooze checks where affected.
- Manually verify that existing values survive the reorganization, all rows remain reachable, Back/up navigation works, and no preference loses its listener or visibility rule.

## Scope and handover

Implementation is complete (see Task 1 status above). The settings root now shows seven entries; the old nested screens were removed and their preferences moved into the new category screens without changing preference keys, so existing user settings carry over. Bundled Help wording was updated to the new section names and `CHANGELOG.md` notes the reorganization. Instrumented UI tests and the help-guide validation were updated/run as part of the change.

# Changelog

## [Unreleased]

- Play an alarm ringtone preview when selecting a sound.
- Fixed restoring backups that contain only reminder events.

## [v1.26.11](https://github.com/Futsch1/medTimer/releases/tag/v1.26.11) — 2026-12-19

- Rename the location-based snooze notification action to “Remind at home” to distinguish it from “Snooze”.
- Reorganize settings into top-level categories (Reminder behavior, Notifications, Alarms & snooze, Overview, Privacy &
  security, General & system), rename "Repeat reminders" to "Automatic repeats", link the notification troubleshooting
  guide directly from settings, and remove redundant "in overview" wording from Overview preferences.
- Replace the exact-reminder switch with Standard, Exact, and Alarm scheduling modes, preserving existing preferences.
- Added a retrospective release history, linked it from the README, and documented how to maintain it.
- Fixed an app-not-responding issue in reminder scheduling.
- Unify calendar views and use modern calendar UI also in the medicine view

## [v1.26.10](https://github.com/Futsch1/medTimer/releases/tag/v1.26.10) — 2026-12-16

- Reminder editors now use adaptive date and time picker fields, including for interval start times.
- The manual-dose dialog separates custom medicine entry from the existing-medicine list; overview spacing is refined.
- The alarm screen now shows the reminders for the alarm that just fired, rather than stale reminders from the previous
  alarm.

## [v1.26.9](https://github.com/Futsch1/medTimer/releases/tag/v1.26.9) — 2026-12-14

- Add linked follow-up reminders for other medicines; linked reminders can be chained.
- Group doses due at the same time in Overview, with group actions such as confirming them together.
- Change the recorded taken time for already-taken reminders, and copy/paste date and time values in the event editor.

## [v1.26.8](https://github.com/Futsch1/medTimer/releases/tag/v1.26.8) — 2026-12-10

- Record a dose at its actual past time; linked reminders and stock history reflect that time. Manual dose logging can
  also reset an interval reminder.
- Set repeat reminders to 3 minutes, or configure notification dismissal to take no action.
- View medicine stock forecasts up to 365 days ahead.

## [v1.26.7](https://github.com/Futsch1/medTimer/releases/tag/v1.26.7) — 2026-12-03

- Fixed an app-not-responding issue in reminder scheduling.

## [v1.26.6](https://github.com/Futsch1/medTimer/releases/tag/v1.26.6) — 2026-12-01

- Added Compose time and date pickers that stay open across rotation.
- Added “Snooze until home” to the full-screen alarm.
- Fixed a possible ANR when editing an interval reminder’s reminded time.

## [v1.26.5](https://github.com/Futsch1/medTimer/releases/tag/v1.26.5) — 2026-11-12

- See how much stock a pending dose will use and get a clearer picture of remaining supply.
- Log doses faster with recent-dose shortcuts and more control over dose time and amount.
- Snooze now uses your configured default duration; fixes improve interval reminders after missed windows and
  last-taken-time edits.

## [v1.26.4](https://github.com/Futsch1/medTimer/releases/tag/v1.26.4) — 2026-10-29

- Fixed backup restoration on Android 10 when the document picker result was not delivered.
- Prevented a potential crash when drawing the overview filter row in very narrow layouts.

## [v1.26.3](https://github.com/Futsch1/medTimer/releases/tag/v1.26.3) — 2026-10-26

- Improved the manual-dose medicine picker so recent doses no longer obscure the medicine list.
- Fixed daily overview medicine swatches to show an icon or color when only one is set.

## [v1.26.2](https://github.com/Futsch1/medTimer/releases/tag/v1.26.2) — 2026-10-25

- Automatic backups no longer block the UI when the destination is unavailable; failed saves prompt you to choose a
  folder again.
- Fixed Alarm settings crashing on Android 11 and older.
- Added a “Filter” label to the Overview’s filter controls.

## [v1.26.1](https://github.com/Futsch1/medTimer/releases/tag/v1.26.1) — 2026-10-18

- Added in-app help and practical guidance for using MedTimer.
- Set a custom default snooze duration, pause stock or expiry reminders, and distinguish duplicate medicines with a “
  (copy)” label.
- Reminder notifications now open the relevant day and scroll to the reminder; grouped notifications exclude doses
  already taken.

## [v1.26.0](https://github.com/Futsch1/medTimer/releases/tag/v1.26.0) — 2026-10-09

- Added an Analysis chart estimating relative medicine levels over time; configure each medicine’s half-life and time to
  peak.
- Redesigned manual dose logging with search for existing medicines.
- The overview’s exact-reminder warning can enable the setting directly; editing a reminder’s dose or status now updates
  medicine stock.

## [v1.25.3](https://github.com/Futsch1/medTimer/releases/tag/v1.25.3) — 2026-09-15

- Reduce overview clutter by hiding scheduled reminder times or stock changes; day changes now animate.
- Automatic backups detect missing write access to the selected folder and prompt you to choose one again.
- Medicine and event CSV exports now use UTF-8.

## [v1.25.2](https://github.com/Futsch1/medTimer/releases/tag/v1.25.2) — 2026-08-15

- Swipe left or right in the Overview to switch days; spacing is tighter in the Overview and medicine cards.

## [v1.25.1](https://github.com/Futsch1/medTimer/releases/tag/v1.25.1) — 2026-08-12

- Added an explanation before requesting location access for location-based snoozing, including how location is used and
  that it isn’t shared.

## [v1.25.0](https://github.com/Futsch1/medTimer/releases/tag/v1.25.0) — 2026-08-09

- Redesigned the overview with week-based date navigation and filters for reminder states.
- Invalid reminder settings now fall back instead of causing number-format crashes; missing backup directories are
  handled as unset.
- Manual doses of tracked medicines now update stock and show the before-and-after amount in the overview.

## [v1.24.7](https://github.com/Futsch1/medTimer/releases/tag/v1.24.7) — 2026-08-04

- Improved notification restoration and reminder scheduling after a reboot or app update.
- Fixed crashes caused by corrupted saved data and notification preference handling.
- Fixed stock run-out date handling, including calendar entries for “Local” dates.

## [v1.24.6](https://github.com/Futsch1/medTimer/releases/tag/v1.24.6) — 2026-07-28

- Fixed repeating reminders when rescheduling them from the overview.
- Improved reminder scheduling reliability, including recalculating the next reminder after notifications.
- Fixed sample dosing instructions not appearing immediately after selection.

## [v1.24.5](https://github.com/Futsch1/medTimer/releases/tag/v1.24.5) — 2026-07-15

- Fixed interval reminders that could repeat while a due reminder was still unprocessed.
- Fixed reminder-time changes so existing events and upcoming notifications use the new time.

## [v1.24.4](https://github.com/Futsch1/medTimer/releases/tag/v1.24.4) — 2026-07-12

- Fixed next-reminder widget ordering by sorting simulated reminders by timestamp.
- Improved daily medicine chart reliability by building its model synchronously.
- Fixed interval reminders configured to start from processing, and rescheduling multiple reminders together. Interval
  timing now uses the latest processed event; bulk rescheduling updates selected events at a shared time.

## [v1.24.3](https://github.com/Futsch1/medTimer/releases/tag/v1.24.3) — 2026-07-06

- Backups now preserve reminder creation dates and stock changes recorded on dose events.
- Fixed the week selector obscuring part of the overview timeline.
- Fixed statistics charts using the saved analysis range on first load, preventing an incorrect bar count.

## [v1.24.2](https://github.com/Futsch1/medTimer/releases/tag/v1.24.2) — 2026-07-01

- Fixed medicine stock being incorrectly increased when re-raising a skipped reminder.
- Reduced memory use during reminder scheduling by caching the system time zone.

## [v1.24.1](https://github.com/Futsch1/medTimer/releases/tag/v1.24.1) — 2026-06-29

- Fixed skipping a future reminder, which could break scheduling or create duplicate events.
- Medicine-card tags now wrap onto additional lines instead of overflowing.
- Prevented crashes when a medicine or reminder disappears during navigation or preference loading.

## [v1.24.0](https://github.com/Futsch1/medTimer/releases/tag/v1.24.0) — 2026-06-28

- The medicine list shows remaining stock and an estimated run-out date; reminder entries show the stock change for a
  dose.
- The overview calendar supports navigating to previous and next weeks.
- Analysis brings charts, a table, and a calendar into one screen; charts arrange side-by-side on medium-width landscape
  displays.

## [v1.23.0](https://github.com/Futsch1/medTimer/releases/tag/v1.23.0) — 2026-06-03

- Choose a notification priority for each reminder, including alarm-style alerts.
- Pause reminders, set an active date range, and prevent a medicine’s reminders from being skipped.
- Backups now include app settings, so restoring also brings back your preferences.

## [v1.22.18](https://github.com/Futsch1/medTimer/releases/tag/v1.22.18) — 2026-05-22

- Decimal amount fields now follow your device’s locale.
- Fixed a crash when adjusting reminders with times beyond a day.
- Restoring backups now reuses existing tags instead of duplicating them.

## [v1.22.17](https://github.com/Futsch1/medTimer/releases/tag/v1.22.17) — 2026-05-15

- Fixed a potential crash when editing medicines with a reminder list inside a scrollable form.
- Improved handling of repeating timer reminders.
- Fixed view-reference leaks in the Overview, Reminder Table, and Statistics screens.

## [v1.22.16](https://github.com/Futsch1/medTimer/releases/tag/v1.22.16) — 2026-05-14

- Fixed the colors of the intro screen’s Done, Next, and Skip buttons.

## [v1.22.15](https://github.com/Futsch1/medTimer/releases/tag/v1.22.15) — 2026-05-13

- Fixed late and simultaneous reminders going missing by retrying scheduling until a future alarm is set.
- Fixed a hang while editing events by preventing MainActivity recreation on locale or layout-direction changes.
- Disabled spell-check suggestions on calendar day text fields.

## [v1.22.14](https://github.com/Futsch1/medTimer/releases/tag/v1.22.14) — 2026-05-09

- Improved alarm playback reliability by sequencing media-player setup, playback, and pausing to prevent conflicting
  state changes.

## [v1.22.13](https://github.com/Futsch1/medTimer/releases/tag/v1.22.13) — 2026-05-09

- Set reminder intervals in weeks, up to 365 days.
- Configure weekend mode with a start and end time; selected-day reminders within that window are delayed until the end
  time.
- Fixed repeating reminders that failed to repeat.

## [v1.22.12](https://github.com/Futsch1/medTimer/releases/tag/v1.22.12) — 2026-05-04

- Added a FOSS build variant without Google Play Services; location-based snooze isn’t available in that variant.
- Fixed location-based snooze setup so successful home-geofence registration no longer triggers a failure prompt.
- Fixed a startup crash after upgrades with legacy automatic-backup interval settings.

## [v1.22.11](https://github.com/Futsch1/medTimer/releases/tag/v1.22.11) — 2026-05-01

- Snooze a reminder until you arrive home.
- Disable home-screen widgets to keep medication information off your home screen.
- Fix a potential cause of duplicate notifications.

## [v1.22.10](https://github.com/Futsch1/medTimer/releases/tag/v1.22.10) — 2026-04-02

- Fixed medicine ordering after moving a medicine, including moves to the start or end of the list.
- Analysis calendar entries now show reminder states, including skipped doses; the overview refreshes its selected day
  when resumed after the date range becomes stale.
- Fixed stock resets when out-of-stock alerts are combined with regular reminders: those alerts are acknowledged before
  stock handling.

## [v1.22.9](https://github.com/Futsch1/medTimer/releases/tag/v1.22.9) — 2026-03-09

- Added automatic backups, with daily, weekly, or monthly schedules.
- Improved swipe detection in the overview.
- Fixed rescheduled-reminder interactions and windowed interval scheduling when the end time is earlier than the start.

## [v1.22.8](https://github.com/Futsch1/medTimer/releases/tag/v1.22.8) — 2026-03-01

- Duplicate medicines—with or without their reminders—and individual reminders.
- Edit older reminder-history entries, including their details and Taken/Skipped status.
- Fix Android 15 UI overlap, stale out-of-stock alert amounts, and crashes when selecting entries or restoring invalid
  backups.

## [v1.22.7](https://github.com/Futsch1/medTimer/releases/tag/v1.22.7) — 2026-02-22

- Prevented endless reminder rescheduling after a clock change and fixed repeat-reminder tracking when the latest event
  timestamps are in the future.
- Fixed crashes when exporting medicines or events with a tag filter active.
- Fixed saving medicine notes edited in the medicine editor, and kept stock/expiration notifications separate.

## [v1.22.6](https://github.com/Futsch1/medTimer/releases/tag/v1.22.6) — 2026-02-21

- Fixed reminder-widget refreshes and improved widget layouts on newer Android versions.
- Fixed crashes when editing linked reminders and updating variable-dose events.
- Made out-of-stock and expired-medicine warning icons more visible.

## [v1.22.5](https://github.com/Futsch1/medTimer/releases/tag/v1.22.5) — 2026-02-19

- Postpone an active reminder to a time you choose.
- Sort medicines by name or by creation date, ascending or descending.
- Create out-of-stock and expiration-date reminders directly from medicine stock settings.

## [v1.22.4](https://github.com/Futsch1/medTimer/releases/tag/v1.22.4) — 2026-02-15

- Fixed crashes when opening linked reminders in medicine details and in other reminder and overview flows.
- Fixed numeric input for cyclic reminder day fields.

## [v1.22.3](https://github.com/Futsch1/medTimer/releases/tag/v1.22.3) — 2026-02-15

- Combined reminder notifications now show icons for all included medicines and avoid applying one medicine’s color to
  the group.
- Fixed manual dose logging and reminder-event deletion.
- Fixed JSON backups so stock and expiration reminder settings are exported.

## [v1.22.2](https://github.com/Futsch1/medTimer/releases/tag/v1.22.2) — 2026-02-09

- Improved reminder reliability by processing fired reminders and scheduling the next reminder in the same receiver
  flow.

## [v1.22.1](https://github.com/Futsch1/medTimer/releases/tag/v1.22.1) — 2026-02-08

- Long-press to select multiple overview reminders and mark them taken, acknowledged, or skipped together; with combined
  notifications enabled, same-time reminders are selected as a group.
- Tap a scheduled or raised reminder to view medicine and reminder details in a sheet.
- Fixed “once” expiration reminders incorrectly repeating every day after the first alert.

## [v1.22.0](https://github.com/Futsch1/medTimer/releases/tag/v1.22.0) — 2026-02-04

- Record medicine production and expiration dates, with optional reminders on the expiration date or in advance.
- Set a stock threshold and choose low-stock reminder frequency, including once, after each reminder, or daily.
- Refill medicine directly from an out-of-stock notification.

## [v1.21.11](https://github.com/Futsch1/medTimer/releases/tag/v1.21.11) — 2026-01-25

- Fixed combined reminders not restoring together after a reboot or app update: raised events with the same notification
  ID are rebuilt as one notification.

## [v1.21.10](https://github.com/Futsch1/medTimer/releases/tag/v1.21.10) — 2026-01-21

- Fixed restoring active reminder notifications after restarting or updating the app.
- Improved sign-in so device credentials can be used when strong biometrics aren’t available.

## [v1.21.9](https://github.com/Futsch1/medTimer/releases/tag/v1.21.9) — 2026-01-17

- The overview can show when a dose was actually taken alongside its scheduled time; this can be turned off in Display
  settings.
- CSV and PDF exports follow the active tag filter. Medicine exports also include medicines with no active reminders.
- Widget height limits were restored to their previous values.

## [v1.21.8](https://github.com/Futsch1/medTimer/releases/tag/v1.21.8) — 2026-01-09

- Added Czech language support.
- Fixed an issue that could duplicate repeating reminders.
- Fixed lock-screen custom snooze and variable-dose actions, and notification dismissal after replies.

## [v1.21.7](https://github.com/Futsch1/medTimer/releases/tag/v1.21.7) — 2026-01-03

- Added compact, one-line layouts for the upcoming and recent-reminder widgets.
- Added localized weekday abbreviations to calendar headers.
- Fixed a crash after device biometric settings change and improved backup restore when records are missing fields.

## [v1.21.6](https://github.com/Futsch1/medTimer/releases/tag/v1.21.6) — 2026-01-01

- Fixed interval reminders to respect configured active dates, including windowed schedules.
- Fixed grouped reminders being scheduled again when an active notification already covers their reminder events.

## [v1.21.5](https://github.com/Futsch1/medTimer/releases/tag/v1.21.5) — 2025-12-23

- On Android 11+, reopening the app after a force-stop restores outstanding reminders.
- Reminder notifications show the original scheduled time, including after snoozing or repeating.
- Fixed tag filtering when logging additional doses for ad-hoc medicines, and corrected stock when changing a taken dose
  to skipped.

## [v1.21.4](https://github.com/Futsch1/medTimer/releases/tag/v1.21.4) — 2025-12-21

- Windowed interval reminders now limit intervals to 24 hours.
- Fixed duplicate reminders when the same medicine is scheduled at different times, and corrected stock counts when a
  taken dose is later skipped.
- Notifications show the originally scheduled time; logging an extra dose now supports tag filtering for ad-hoc
  medicines.

## [v1.21.3](https://github.com/Futsch1/medTimer/releases/tag/v1.21.3) — 2025-12-13

- Upcoming reminders can be postponed by a duration or until a chosen time.
- Fixed grouping of reminders with the same scheduled time in notifications.
- Manual doses logged from the overview now retain the selected date.

## [v1.21.2](https://github.com/Futsch1/medTimer/releases/tag/v1.21.2) — 2025-12-12

- Fixed a startup crash when checking battery-optimization status before its warning view was initialized.

## [v1.21.1](https://github.com/Futsch1/medTimer/releases/tag/v1.21.1) — 2025-12-11

- Fixed reminders appearing for doses that were automatically marked as taken.
- Added a battery-optimization warning and a shortcut to request an exemption, helping troubleshoot missed reminders.
- Added a note that persistent lock-screen reminders may stop some smartwatches from showing notifications.

## [v1.21.0](https://github.com/Futsch1/medTimer/releases/tag/v1.21.0) — 2025-12-07

- Reminder notifications no longer combine by default; combining is optional. When enabled, taking or skipping a dose
  updates that dose without losing the other reminders in the notification.
- Improved reminder scheduling by collecting recent reminder events more efficiently.
- Fixed calendar event ranges so future events appear when future months is set to 0, and past events are counted
  correctly.

## [v1.20.3](https://github.com/Futsch1/medTimer/releases/tag/v1.20.3) — 2025-11-30

- Process multiple medicines from a grouped reminder at once; variable-dose prompts now show the medicine name.
- Calendar history now uses a calendar-aligned three-month range.
- Fixed scheduling for reminders with future cycle start dates; reminders due in the same minute are now grouped
  together.

## [v1.20.2](https://github.com/Futsch1/medTimer/releases/tag/v1.20.2) — 2025-11-13

- The estimated stock run-out date is read-only. If no calendar app is installed, exporting the date shows a message
  instead of crashing.
- Manually logged doses no longer show the Re-raise action, avoiding the bug that deleted their log entry.
- Raised and Scheduled overview filters now have accessibility labels; reminder action popups are positioned correctly
  in landscape.

## [v1.20.1](https://github.com/Futsch1/medTimer/releases/tag/v1.20.1) — 2025-11-03

- Customize the alarm ringtone and choose whether to suppress sound or vibration when the phone is silent.
- Choose whether date and time formats follow system settings or the app’s language.
- Fixed stock tracking when using **All taken** on a reminder notification.

## [v1.20.0](https://github.com/Futsch1/medTimer/releases/tag/v1.20.0) — 2025-10-21

- Reminder creation now offers scheduled-time, continuous-interval, and daily-window interval types.
- Daily-window intervals run at a chosen cadence between configured start and end times, then restart the next day.
- Calendar event days are bolded, the overview day strip shows weekday labels, and Finnish and Hungarian translations
  were added.

## [v1.19.2](https://github.com/Futsch1/medTimer/releases/tag/v1.19.2) — 2025-10-16

- Fixed a crash when the alarm screen paused before vibration was initialized.

## [v1.19.1](https://github.com/Futsch1/medTimer/releases/tag/v1.19.1) — 2025-10-11

- Added Danish and Traditional Chinese translations.
- Fixed manually logged doses for disabled reminders duplicating the dosage in the medicine name.
- Improved alarm startup to prevent it from causing an ANR.

## [v1.19.0](https://github.com/Futsch1/medTimer/releases/tag/v1.19.0) — 2025-09-18

- Add personal notes to medicines.
- Choose alarm-style reminders, with a full-screen interface, sound, and vibration.
- Add Bulgarian language support and fix duplicate events when marking a dose taken as its reminder fires.

## [v1.18.2](https://github.com/Futsch1/medTimer/releases/tag/v1.18.2) — 2025-08-24

- Fixed medicine amounts with thousands separators being rounded down.
- Fixed a crash when leaving the stock screen before its run-out estimate finishes.
- Prevented a crash from accessing the navigation host before the activity layout is inflated; menu setup now follows
  view inflation.

## [v1.18.1](https://github.com/Futsch1/medTimer/releases/tag/v1.18.1) — 2025-08-19

- The Overview now restores your selected day after you switch away, and returns to today when you tap Overview again.

## [v1.18.0](https://github.com/Futsch1/medTimer/releases/tag/v1.18.0) — 2025-08-18

- Export medicine schedules as PDF or CSV.
- Add notes to individual reminder events.
- Automatically mark selected reminders as taken, and reduce repeated alert sounds when several medicines are due
  together.

## [v1.17.11](https://github.com/Futsch1/medTimer/releases/tag/v1.17.11) — 2025-08-06

- Fixed a possible crash when tapping an overview row recycled for a non-editable event.

## [v1.17.10](https://github.com/Futsch1/medTimer/releases/tag/v1.17.10) — 2025-07-31

- Fixed a potential crash when changing device orientation.
- Prevented notification-triggered pop-ups from appearing again when reopening the app.

## [v1.17.9](https://github.com/Futsch1/medTimer/releases/tag/v1.17.9) — 2025-07-31

- Reworked the overview to show scheduled and recent reminders, with day selection and swipe navigation.
- Filter reminders by status; filter choices are remembered.
- Log an extra dose, mark reminders taken or skipped, and edit or delete reminder events from the overview.

## [v1.17.8](https://github.com/Futsch1/medTimer/releases/tag/v1.17.8) — 2025-07-15

- Add a calendar entry for a medicine’s estimated stock run-out date.
- Handle locale-specific decimal separators in medicine stock amounts.
- Fix potential crashes in medicine and reminder editing flows.

## [v1.17.7](https://github.com/Futsch1/medTimer/releases/tag/v1.17.7) — 2025-07-12

- See an estimated medication run-out date in the stock editor; it updates when the stock amount changes.
- Edit dates for reminder events, including events whose dates were previously unavailable to edit.
- Fix enabling notification sounds through Do Not Disturb: the permission prompt now opens the system access settings.

## [v1.17.6](https://github.com/Futsch1/medTimer/releases/tag/v1.17.6) — 2025-06-30

- Prevented a potential crash when entering a variable dose amount.
- Deleting a tag no longer leaves the medicine list stuck with a tag filter that cannot be cleared.
- “All taken” no longer sweeps in inactive, linked/interval, or prior-day other reminders.

## [v1.17.5](https://github.com/Futsch1/medTimer/releases/tag/v1.17.5) — 2025-06-09

- Notifications offer an “All taken” action for reminders due at the same time, and show the reminder time.
- Made the interval-based reminder setup dialog scrollable on small screens.

## [v1.17.4](https://github.com/Futsch1/medTimer/releases/tag/v1.17.4) — 2025-06-07

- The overview now shows the time between taken interval doses; CSV exports include an interval column.
- Interval reminders now count from when the previous dose was actually taken, not when it was scheduled. Skipped
  reminders don’t reset the interval.
- Reminder history clarifies its columns and labels a skipped event’s time as “Skipped.”

## [v1.17.3](https://github.com/Futsch1/medTimer/releases/tag/v1.17.3) — 2025-05-28

- Added Arabic language support.
- Fixed medicine amount parsing for locales that use spaces as thousands separators.
- Made back and settings navigation more resilient when the navigation controller is unavailable.

## [v1.17.2](https://github.com/Futsch1/medTimer/releases/tag/v1.17.2) — 2025-05-17

- Trims leading and trailing whitespace from medicine names and reminder amounts when saved.
- Improves parsing of large stock quantities using locale-aware number formatting.
- Adds a Brazilian Portuguese app translation.

## [v1.17.1](https://github.com/Futsch1/medTimer/releases/tag/v1.17.1) — 2025-05-10

- Fixed a database migration issue on older Android versions.

## [v1.17.0](https://github.com/Futsch1/medTimer/releases/tag/v1.17.0) — 2025-05-05

- Reorder medicines by dragging them; the custom order is saved.
- Medicine choices when logging an additional dose now show their configured color and icon.
- Manual dose logging remembers the last custom medicine and dose for quick repeat.

## [v1.16.13](https://github.com/Futsch1/medTimer/releases/tag/v1.16.13) — 2025-05-01

- Fixed the custom snooze duration field to open a numeric keyboard.

## [v1.16.12](https://github.com/Futsch1/medTimer/releases/tag/v1.16.12) — 2025-04-26

- Added progress dialogs for exports and backup/restore.
- You can now mark tomorrow’s reminders as taken.
- Fixed the reminder-threshold field getting squeezed while editing.

## [v1.16.11](https://github.com/Futsch1/medTimer/releases/tag/v1.16.11) — 2025-04-20

- Fixed the warning-threshold field shrinking while the cursor is inside it.
- Reminder, widget, and notification text no longer shows empty parentheses when no dose amount is set.
- Fixed medicine-name normalization for cyclic reminders with multi-digit cycle counts.

## [v1.16.10](https://github.com/Futsch1/medTimer/releases/tag/v1.16.10) — 2025-04-16

- Optionally keep reminders on the lock screen until dismissed from the notification drawer (Android 14+).
- Large-notification mode adds a prominent **Taken** button; reminder notifications also show medicine tags, which are
  included in CSV exports.
- Fixed date handling when logging an extra dose.

## [v1.16.9](https://github.com/Futsch1/medTimer/releases/tag/v1.16.9) — 2025-04-07

- Fixed incorrect notification times for repeating reminders by considering a longer reminder history when scheduling.

## [v1.16.8](https://github.com/Futsch1/medTimer/releases/tag/v1.16.8) — 2025-04-03

- Fixed notification floods when updating interval reminders without processed doses.
- Reminder-event timestamps now use the time-zone offset for the scheduled date and time.

## [v1.16.7](https://github.com/Futsch1/medTimer/releases/tag/v1.16.7) — 2025-03-31

- Added an optional relative date/time display for recent and upcoming reminders.
- Reminder editors now flag amounts that prevent medicine stock tracking.
- Fixed interval reminders being shifted incorrectly when their timing starts from a processed reminder.

## [v1.16.6](https://github.com/Futsch1/medTimer/releases/tag/v1.16.6) — 2025-03-19

- Keep the biometric login prompt open and retry after an unsuccessful scan.
- Added Polish translations.

## [v1.16.5](https://github.com/Futsch1/medTimer/releases/tag/v1.16.5) — 2025-03-15

- Backup restore now clears existing tags and medicine–tag links before importing, fixing restore issues across devices.
- Improved layouts for large text: action buttons can wrap onto two lines, and the Overview’s “Recent events” heading
  can wrap beside its filters.

## [v1.16.4](https://github.com/Futsch1/medTimer/releases/tag/v1.16.4) — 2025-03-13

- Tap a recent reminder in Overview to edit it, including its recorded taken date and time.
- Set medicine colors using hexadecimal or RGB values.
- Hiding medication names in notifications no longer hides them in the Medicine tab.

## [v1.16.3](https://github.com/Futsch1/medTimer/releases/tag/v1.16.3) — 2025-03-08

- Add an optional app lock using biometrics or device credentials.
- Mask medicine names in notifications for added privacy.
- Prevent a crash when opening reminder settings from an outdated screen state.

## [v1.16.2](https://github.com/Futsch1/medTimer/releases/tag/v1.16.2) — 2025-03-01

- Add a custom unit to medication stock and show it with stock amounts.
- Set reminder notifications to repeat without a limit.
- Optionally play reminder sounds while the phone is muted or Do Not Disturb is on (requires Do Not Disturb access).

## [v1.16.1](https://github.com/Futsch1/medTimer/releases/tag/v1.16.1) — 2025-02-19

- The overview now shows all upcoming reminders and lets you drag the divider to resize the reminders and recent events
  panes.
- Log an additional dose from the overview’s floating button.
- Fixed an issue when reopening the charts screen.

## [v1.16.0](https://github.com/Futsch1/medTimer/releases/tag/v1.16.0) — 2025-02-16

- Add tags to medicines and filter the medicine list, upcoming reminders, and dose history by tag.
- Edit the scheduled and taken times and dates on reminder entries; fix timestamp handling when correcting older
  entries.
- Fix skipping variable-dose reminders when dose insertion is enabled: skipping no longer prompts for an amount.

## [v1.15.3](https://github.com/Futsch1/medTimer/releases/tag/v1.15.3) — 2025-02-05

- Fixed a crash when changing interval units while the value field is empty.
- Prevented time formatting from crashing on out-of-range values.
- Improved the medicine-edit layout so controls remain visible.

## [v1.15.2](https://github.com/Futsch1/medTimer/releases/tag/v1.15.2) — 2025-01-22

- Fixed saving selected weekdays and days of the month for cyclic reminders.

## [v1.15.1](https://github.com/Futsch1/medTimer/releases/tag/v1.15.1) — 2025-01-20

- Fixed crashes when exporting reminders as PDF.
- Fixed a crash when leaving medicine stock settings with the refill size blank, and improved preferences navigation
  stability.
- Corrected popup menu styling.

## [v1.15.0](https://github.com/Futsch1/medTimer/releases/tag/v1.15.0) — 2025-01-20

- Set reminders to ask for the dose taken, supporting variable-dose medicines.
- Choose a custom snooze duration from a reminder notification.
- Track fractional medicine stock and refill amounts, with improved stock tracking for additional doses.

## [v1.14.0](https://github.com/Futsch1/medTimer/releases/tag/v1.14.0) — 2024-12-29

- Track medicine quantities and see remaining stock in the medicine list; recorded doses reduce the count.
- Set a low-stock threshold and choose to be reminded once or whenever stock stays below it.
- Set a refill size and add it to your stock with **Refill now**.

## [v1.13.1](https://github.com/Futsch1/medTimer/releases/tag/v1.13.1) — 2024-12-24

- Fixed crashes when editing an event and when navigating back from Statistics to Overview.
- Added support for devices running Android 8.0 and later.

## [v1.13.0](https://github.com/Futsch1/medTimer/releases/tag/v1.13.0) — 2024-12-20

- Now supports Android 9 and later.
- Set recurring reminders at minute-, hour-, or day-based intervals, anchored to reminder time or when a dose is taken
  or skipped.
- Analysis remembers your last view, with improved chart layouts.

## [v1.12.3](https://github.com/Futsch1/medTimer/releases/tag/v1.12.3) — 2024-12-10

- Fixed an intermittent crash in the medicine view.
- Updated the calendar component.

## [v1.12.2](https://github.com/Futsch1/medTimer/releases/tag/v1.12.2) — 2024-12-07

- Added home-screen widgets for upcoming reminders and recent reminder events.
- Fixed cycle start dates shifting back by a day because of time-zone handling.

## [v1.12.1](https://github.com/Futsch1/medTimer/releases/tag/v1.12.1) — 2024-11-23

- You can now re-trigger a reminder notification from the Overview by tapping its selected Taken or Skipped status and
  confirming.

## [v1.12.0](https://github.com/Futsch1/medTimer/releases/tag/v1.12.0) — 2024-11-18

- Add follow-up dose reminders that trigger after a previous dose is marked taken or skipped; chain reminders with
  delays of up to 24 hours.

## [v1.11.0](https://github.com/Futsch1/medTimer/releases/tag/v1.11.0) — 2024-11-09

- Optionally repeat medication reminders until marked taken or skipped; choose 1–5 repeats, spaced 1–60 minutes apart.

## [v1.10.5](https://github.com/Futsch1/medTimer/releases/tag/v1.10.5) — 2024-11-02

- Improved the calendar, medicine editor, and overview layouts in landscape mode.
- Fixed missing icons in reminder notifications.

## [v1.10.4](https://github.com/Futsch1/medTimer/releases/tag/v1.10.4) — 2024-10-30

- Reminder notifications now show the corresponding medicine icon.
- Added guidance on using Android notification settings for more flexible snoozing.

## [v1.10.3](https://github.com/Futsch1/medTimer/releases/tag/v1.10.3) — 2024-10-20

- Fixed a crash when editing a reminder with an invalid time.
- The “Show only open” filter now remembers your selection.
- Improved accessibility with screen-reader labels and larger touch targets.

## [v1.10.2](https://github.com/Futsch1/medTimer/releases/tag/v1.10.2) — 2024-10-10

- Reminder notifications no longer show medicine icons, avoiding crashes when reminders load icon resources.

## [v1.10.1](https://github.com/Futsch1/medTimer/releases/tag/v1.10.1) — 2024-10-10

- Edit reminders directly from the tabular view.
- Added Simplified Chinese translation and corrected two Dutch strings.

## [v1.10.0](https://github.com/Futsch1/medTimer/releases/tag/v1.10.0) — 2024-09-29

- Schedule reminders for selected days of the month, alongside weekday options.
- Choose an icon for each medicine; icons appear in medicine views and reminder notifications.
- Fixed medicine icon colors in dark mode.

## [v1.9.5](https://github.com/Futsch1/medTimer/releases/tag/v1.9.5) — 2024-09-15

- Create one backup with medicine data, reminder events, or both; existing backups remain restorable.
- Optionally block screenshots and hide app content from recent-apps previews.
- Fix Dutch translations.

## [v1.9.4](https://github.com/Futsch1/medTimer/releases/tag/v1.9.4) — 2024-09-07

- Browse calendar months with previous/next controls; day numbers follow your locale.
- Fixed bottom navigation when switching tabs or returning to a tab with a subpage open.

## [v1.9.3](https://github.com/Futsch1/medTimer/releases/tag/v1.9.3) — 2024-08-14

- Activate or deactivate all reminders for a medicine at once.

## [v1.9.2](https://github.com/Futsch1/medTimer/releases/tag/v1.9.2) — 2024-08-06

- Reminder scheduling now respects active-period dates and excludes inactive reminders.

## [v1.9.1](https://github.com/Futsch1/medTimer/releases/tag/v1.9.1) — 2024-08-06

- Set start and end dates to control when a reminder is active.
- Fixed notification wording when the dose quantity is blank.
- Improved Russian translations.

## [v1.9.0](https://github.com/Futsch1/medTimer/releases/tag/v1.9.0) — 2024-07-31

- Turn off individual reminders in advanced settings; inactive reminders are marked and no longer scheduled.
- Inactive reminders remain available in manual dose logging with their configured amount.

## [v1.8.16](https://github.com/Futsch1/medTimer/releases/tag/v1.8.16) — 2024-07-28

- You can now edit the date of manually recorded events.
- Fixed an issue where doses recorded after midnight could affect the next day’s dose.

## [v1.8.15](https://github.com/Futsch1/medTimer/releases/tag/v1.8.15) — 2024-07-24

- Fixed a crash when opening Analytics and corrected a broken chart caption.
- Added bottom padding to lists so the floating action button doesn’t cover content.
- Added Russian translation.

## [v1.8.14](https://github.com/Futsch1/medTimer/releases/tag/v1.8.14) — 2024-07-22

- Restores recently raised reminders after a reboot or app update.
- Fixes medicine settings not being applied when leaving the editor.
- Improves Android 15 compatibility and prevents background reminder-service start errors.

## [v1.8.13](https://github.com/Futsch1/medTimer/releases/tag/v1.8.13) — 2024-07-14

- Choose whether dismissing a reminder marks it skipped, snoozes it, or records it as taken.
- Fixed late-night doses incorrectly consuming the next day’s dose.
- Reminder times now follow your device’s time format.

## [v1.8.12](https://github.com/Futsch1/medTimer/releases/tag/v1.8.12) — 2024-07-07

- Added a calendar view to Statistics to browse reminder activity by date; days with events are marked.
- Added an option to filter recent reminders to show only open reminders.
- Improved reminder table sizing to better fit its content.

## [v1.8.11](https://github.com/Futsch1/medTimer/releases/tag/v1.8.11) — 2024-07-03

- Improved compatibility with F-Droid builds.

## [v1.8.10](https://github.com/Futsch1/medTimer/releases/tag/v1.8.10) — 2024-07-01

- View a medicine’s past and upcoming reminder events in a calendar, organized by day.

## [v1.8.9](https://github.com/Futsch1/medTimer/releases/tag/v1.8.9) — 2024-06-15

- Choose default or high notification priority for each medicine, with separate Android notification settings for each.
- Fixed a crash when opening the app with notifications disabled.

## [v1.8.8](https://github.com/Futsch1/medTimer/releases/tag/v1.8.8) — 2024-06-02

- Added an introductory tour to help new users explore the app.
- You can now edit the recorded time for a taken pill.
- You can now delete reminder events.

## [v1.8.7](https://github.com/Futsch1/medTimer/releases/tag/v1.8.7) — 2024-05-29

- Prevented null-related crashes when medicine and reminder screens are destroyed before initialization completes.

## [v1.8.6](https://github.com/Futsch1/medTimer/releases/tag/v1.8.6) — 2024-05-29

- Fixed the next-reminder list so changes to reminder times or amounts appear correctly.
- Hid the expand button when there are no upcoming reminders, and returned the list to the top when it changes.

## [v1.8.5](https://github.com/Futsch1/medTimer/releases/tag/v1.8.5) — 2024-05-27

- See upcoming reminders in the Overview, and expand the list to view them all.
- Mark today’s upcoming reminders as taken or skipped directly from the Overview.
- Long chart legend labels are shortened to fit.

## [v1.8.4](https://github.com/Futsch1/medTimer/releases/tag/v1.8.4) — 2024-05-21

- Added Turkish language support.
- Fixed medicine backups for reminders with no instructions set.

## [v1.8.3](https://github.com/Futsch1/medTimer/releases/tag/v1.8.3) — 2024-05-19

- CSV/PDF exports and the dose table show when a dose was taken instead of a generic “x” or checkmark.

## [v1.8.2](https://github.com/Futsch1/medTimer/releases/tag/v1.8.2) — 2024-05-11

- Log medication doses manually.
- Trigger the next reminder immediately.
- Edit reminder events.

## [v1.8.1](https://github.com/Futsch1/medTimer/releases/tag/v1.8.1) — 2024-05-05

- Added JSON backup and restore for reminder events, separate from medicine settings.
- Added bottom navigation for Overview, Medicine, and Analysis.

## [v1.8.0](https://github.com/Futsch1/medTimer/releases/tag/v1.8.0) — 2024-05-05

- Added a filterable, sortable reminder table showing times, medicines, doses, and status.
- Overview can now show reminders from up to seven days earlier.
- Added statistics charts for daily doses by medicine and taken versus skipped reminders.

## [v1.7.5](https://github.com/Futsch1/medTimer/releases/tag/v1.7.5) — 2024-04-27

- Fixed reminder notifications when no instructions are set.

## [v1.7.4](https://github.com/Futsch1/medTimer/releases/tag/v1.7.4) — 2024-04-25

- Reminder cycle start dates can now be updated and saved reliably in advanced settings.
- Reminder times entered in settings are parsed and saved correctly.
- Improved manual-dose loading in the overview and fixed a potential crash when closing the screen.

## [v1.7.3](https://github.com/Futsch1/medTimer/releases/tag/v1.7.3) — 2024-04-24

- Fixed a crash when adding reminders.
- Corrected Dutch wording for reminders and event-related actions.

## [v1.7.2](https://github.com/Futsch1/medTimer/releases/tag/v1.7.2) — 2024-04-22

- Reminder rows now summarize advanced settings, including weekday limits, cycles, and instructions.
- Updated Dutch translations.

## [v1.7.1](https://github.com/Futsch1/medTimer/releases/tag/v1.7.1) — 2024-04-21

- Reminder editors now use Material 3 text fields and date/time pickers.
- Configure reminder cycles with active days, pause days, and a start date; notifications show cycle progress.
- Added Dutch translation.

## [v1.7.0](https://github.com/Futsch1/medTimer/releases/tag/v1.7.0) — 2024-04-12

- Added advanced reminder schedules with selectable weekdays and repeating on/off-day cycles.
- Fixed issues with advanced reminders.
- Improved Spanish translations.

## [v1.6.1](https://github.com/Futsch1/medTimer/releases/tag/v1.6.1) — 2024-04-07

- Added French translations.
- Fixed a crash when adding a reminder.

## [v1.6.0](https://github.com/Futsch1/medTimer/releases/tag/v1.6.0) — 2024-04-06

- Snooze reminders from notifications for a configurable 5–60 minutes, and choose what dismissing a notification does.
- Delay reminders on selected days until a set time with weekend mode.
- Log a manual dose for an unlisted medicine by entering its name and amount.

## [v1.5.2](https://github.com/Futsch1/medTimer/releases/tag/v1.5.2) — 2024-04-03

- Fixed background reminder rescheduling by initializing WorkManager when needed.

## [v1.5.1](https://github.com/Futsch1/medTimer/releases/tag/v1.5.1) — 2024-03-31

- Fixed a daylight-saving-time issue that could cause reminders to be scheduled indefinitely.

## [v1.5.0](https://github.com/Futsch1/medTimer/releases/tag/v1.5.0) — 2024-03-30

- Log doses manually from the overview.
- Back up and restore your medicine list as a JSON file.

## [v1.4.2](https://github.com/Futsch1/medTimer/releases/tag/v1.4.2) — 2024-03-24

- Added a Spanish-language Google Play listing.
- Improved the reminder editor’s instructions layout, adding an “Additional instructions” label with an example.

## [v1.4.1](https://github.com/Futsch1/medTimer/releases/tag/v1.4.1) — 2024-03-24

- Improved reminder instruction templates with clearer examples and a dedicated button.
- Fixed duplicate reminders.
- Refined the overview, reminder, and medicine-edit layouts.

## [v1.4.0](https://github.com/Futsch1/medTimer/releases/tag/v1.4.0) — 2024-03-23

- Add per-reminder instructions, including quick suggestions, and show them in reminder notifications.
- Fix scheduling for reminders with longer intervals and overlapping reschedule requests.
- Correct German and Spanish text.

## [v1.3.0](https://github.com/Futsch1/medTimer/releases/tag/v1.3.0) — 2024-03-20

- Set reminders to repeat every N days.
- Choose an alternative app theme.
- Added Spanish support and Android per-app language selection.

## [v1.2.2](https://github.com/Futsch1/medTimer/releases/tag/v1.2.2) — 2024-03-16

- Standardized release APK/AAB naming and updated signing and upload handling.
- Removed unnecessary internet and network-state permissions.

## [v1.2.1](https://github.com/Futsch1/medTimer/releases/tag/v1.2.1) — 2024-03-13

- Updated switches to Material Design 3 styling and added support for Android themed icons.
- Added signed APK downloads to tagged releases.

## [v1.2.0](https://github.com/Futsch1/medTimer/releases/tag/v1.2.0) — 2024-03-07

- Export your reminder history as a PDF, alongside the existing CSV option.
- Choose an export format; files include the reminder time, medicine, dosage, and taken status.

## [v1.1.1](https://github.com/Futsch1/medTimer/releases/tag/v1.1.1) — 2024-03-02

- Added icons to the Taken and Skipped options in the overview.

## [v1.1.0](https://github.com/Futsch1/medTimer/releases/tag/v1.1.0) — 2024-02-26

- Choose a custom sound for medication reminder notifications in Settings.

## [v1.0.2](https://github.com/Futsch1/medTimer/releases/tag/v1.0.2) — 2024-02-24

- Improved medicine card backgrounds and text contrast.

## [v1.0.1](https://github.com/Futsch1/medTimer/releases/tag/v1.0.1) — 2024-02-23

- Improved text contrast on medicine cards with custom colors.
- Renamed reminder “Amount” to “Dosage” and clarified the prompt when adding a reminder.
- Color-change feedback now appears only when a color is selected.

## [v1.0.0](https://github.com/Futsch1/medTimer/releases/tag/v1.0.0) — 2024-02-19

- Added an **Exact reminders** setting to schedule reminders at their set times; this may use more battery and requires
  Android exact-alarm access.
- Improved text contrast on custom-colored medicine and reminder cards.
- Adjusted CSV date/time formatting for better Excel import.

## [v0.9.1](https://github.com/Futsch1/medTimer/releases/tag/v0.9.1) — 2024-02-18 (pre-release)

- CSV exports now use local, locale-formatted reminder times and a more readable filename.
- Improved spacing and layout on the medicine list, medicine editor, and overview.

## [v0.9.0](https://github.com/Futsch1/medTimer/releases/tag/v0.9.0) — 2024-02-17 (pre-release)

- Medicine colors now appear on list cards and carry through to future reminder notifications.
- Improved notification-permission handling: reminders are only posted when permission is granted, and the notification
  setting is disabled when it isn’t.

## [v0.1.8](https://github.com/Futsch1/medTimer/releases/tag/v0.1.8) — 2024-02-14 (pre-release)

- Choose medicine colors in an in-app dialog.
- Reminders are rescheduled after updating the app.
- Fixed notification text and recent-reminder display issues.

## [v0.1.7](https://github.com/Futsch1/medTimer/releases/tag/v0.1.7) — 2024-02-12 (pre-release)

- Internal test release.
- No significant user-facing changes; exact reminder scheduling was not yet implemented.

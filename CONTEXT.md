# medTimer

medTimer is an Android medication-reminder app. This glossary fixes the language used across the
codebase and UI so code symbols, strings, and conversations stay aligned.

## Language

### Settings

**Global settings**:
App-wide configuration opened from the main overflow menu, distinct from settings for an individual medicine or reminder and from backup/restore actions.

**General & system**:
App-wide display preferences and Android configuration destinations, grouped into Display and Android configuration sections.

**Troubleshooting**:
Diagnostic help for reminders that are late or do not work, distinct from persisted preferences and Android configuration.

**Overview**:
The screen where the user reviews and acts on reminders for a selected day; its settings control grouping and visible event details, distinct from general display preferences.

**Privacy & security**:
Protection against unauthorized app access and exposure of medication information through screen capture, notifications, and home-screen widgets.

**Reminder behavior**:
App-owned rules for repeating, dismissing, skipping, and scheduling reminders, distinct from Android's presentation of notifications.

**Automatic repeats**:
Automatically showing a reminder again after a configured delay until it is marked taken or skipped, distinct from a user-initiated snooze and from a recurring reminder schedule.

**Notifications**:
Android presentation and interaction choices for reminder alerts, distinct from reminder scheduling rules and full-screen alarm settings.

**Weekend mode**:
A recurring scheduling rule that delays notifications on selected days within a configured time range, distinct from a one-off snooze of an individual reminder.

**Full-screen alarm**:
A reminder presentation with its own sound, vibration, ringtone, and volume-ramp choices, distinct from a standard notification.

**Snooze**:
Postponement of an individual reminder for a configured duration or until arriving home, available from both notifications and full-screen alarms.

### Statistics feature

**Statistics**:
The screen where the user reviews their medication-adherence history. The feature's **code** keeps the
`Statistics*` naming — `StatisticsFragment`, `StatisticsProvider`, the `StatisticFragment` enum, the
`…feature.ui.statistics` package, and the `active_statistics_fragment` preference key. The **tab is
labeled "Analysis" in the UI** (the pre-existing `@string/analysis` string); this code-vs-UI split is
intentional and is **not** being unified. _Note_: an earlier plan to rename `Statistic*` code symbols to `Analysis*` was
**cancelled**
(2026-05-29) — do not rename these symbols or their translations.

**Statistics screen state** (`StatisticsScreenState`):
The read-only state contract the Statistics screen draws from. `StatisticsScreenViewModel` owns its
mutable implementation (`MutableStatisticsScreenState`), collects repository flows, and writes the
results into Compose snapshot state; the screen reads that state directly, without collecting a
`StateFlow` at the Compose edge. It holds the persisted active view and Analysis range, plus the
render-ready Charts, Levels, Reminder Table rows, and Calendar day events. The table's raw rows and
debounced search query are internal inputs to its background filter.

**Charts**:
One of the four Statistics views — pie charts (taken vs. skipped) plus a per-day stacked bar chart of
medicines. `StatisticsProvider` folds a single reminder-event read into the **Charts data** —
the per-day series plus the windowed and all-time taken/skipped tallies. The **Charts presenter**
(`ChartsPresenter`) then turns that data into the render-ready `ChartsState`: it formats per-day
labels and delegates per-series coloring to **Chart series colors** (`ChartSeriesColors`) — a pure
rule where a medicine's opted-in custom color wins, otherwise a fixed fallback palette cycles in
order. The ViewModel supplies the medicines' custom colors; both modules are pure and JVM-testable.

**Levels**:
One of the four Statistics views — an estimated relative medication-level chart for medicines with
half-life and time-to-peak values configured. It uses taken-dose history and shares the Analysis range
with Charts; the user can scroll through dose history and the projected decay.

**Calendar events provider** (`CalendarEventsProvider`):
The shared data pipeline for the Statistics and medicine calendars. `entriesFlow` combines a Room flow
of past reminder events, the simulated-reminders flow, and a medicine lookup, then buckets past
`ReminderEvent`s and future `SimulatedReminder`s by day as `CalendarEntry`s. `structuredEventsFlow`
maps those entries to typed `CalendarDayEvent`s for the shared Compose calendar (`CalendarContent` in
`feature.ui.calendar`). Both `StatisticsScreenViewModel` and `CalendarScreenViewModel` collect this
flow. Event and simulation updates re-bucket both calendars; changes to the selected medicine also
refresh the medicine calendar. Statistics passes the all-medicines ID; the medicine calendar passes
its selected medicine ID. The Statistics-only XML calendar was removed; the medicine `CalendarFragment`
now hosts Compose. There is no longer a `CalendarEventsViewModel` or `Spanned` renderer.

**Reminder Table**:
One of the four Statistics views — a sortable, filterable table of reminder events. The **Reminder
Table presenter** (`ReminderTablePresenter`) owns the row contract — the cell order (taken timestamp,
medicine name, amount, reminded timestamp) and the timestamp formatting — turning filtered reminder
events into render-ready rows. Pure and JVM-testable, mirroring the Charts presenter; the ViewModel
applies the tag filter before handing the events to it. _Avoid_: Table (when ambiguous), grid.

**Calendar**:
One of the four Statistics views — a month calendar marking reminder events per day, with a
read-only detail panel for the selected day. Statistics shows events for all medicines; the medicine
details calendar uses the same Compose UI but shows the selected medicine's events.

**Analysis range**:
The look-back window the Charts and Levels use. The actual options are **1 / 2 / 3 / 7 / 14 / 30 days**
(`R.array.analysis_days_values`). Persisted across sessions. The Reminder Table is not range-limited,
and the Statistics Calendar uses a month window rather than this range. The range and active view are
persisted selections held in `StatisticsScreenState`; `StatisticsScreenViewModel` seeds them from
persistence and writes changes through to `PersistentDataDataSource`, skipping unchanged values. _Avoid_: days, time
span (in user-facing text "Analysis" owns this; the underlying setting key is
`analysisDays`).

### Reminder events

**Reminder Event**:
A record that a scheduled reminder reached a terminal state for a given medicine at a given time.

**Taken / Skipped**:
The two Reminder Event states the Analysis feature aggregates and visualizes. _Avoid_: done/dismissed, completed/missed.

**Reminder group**:
The reminder events of one day that share one reminder timestamp. The Overview shows a reminder group as one card. A
group of two or more events has a time header with `Confirm all` and an overflow menu for the whole group. A one-event
group has no header. “Same time” means an identical timestamp, through `groupBySameTime`; there is no tolerance window.
Grouping follows the `group_overview_events` setting, not `combine_notifications`. With the setting off, every event
forms its own group. In code the type is `OverviewGroup`, and the events stay `ReminderEvent` and `ReminderEventBase`.
_Avoid_: task, batch, slot.

**Taken time**:
The `processedTimestamp` of a Taken reminder event: the time the dose was really taken. It can differ from the time the
dose was logged. `Taken at...` records a picked time, and never a time in the future. Without a picked time, the event
records the time of logging. _Avoid_: processed time (in user-facing text), log time.

**Tag filter**:
A global filter on medicines by tag. The Reminder Table respects it; Charts and Levels do not. The
Statistics Calendar shows all medicines without applying this filter; the medicine details calendar
shows only its selected medicine.

### Reminder schedules

**Linked reminder**:
A follow-up reminder scheduled relative to a preceding reminder being processed. It can belong to a different medicine
than its trigger, and linked reminders can be chained. _Avoid_: same-medicine-only reminder.

### Manual dosing

**Recent dose**:
A distinct combination of medicine name, linked medicine (if any), and amount from a previously logged additional dose.
The medicine name is required; the amount may be blank.

**Interval-reset target**:
The single interval reminder a manually logged dose is explicitly associated with when that dose should restart the
reminder's interval. A manual dose without a target does not reset an interval.

### Stock and simulation

**Dose amount**:
The quantity recorded for a medicine dose, expressed in the user's chosen unit (for example, mg or capsules). For a
given medicine, stock is tracked in that same unit and reduced by the dose amount; the app does not convert between
units or track physical packaging separately. A missing unit is unspecified, not interchangeable with a named unit. When
a dose includes an explanatory amount, only its primary quantity affects the stock decrement.

**Stock**:
The remaining dose-equivalent quantity of a medicine, expressed in the same unit as its dose amounts. It is not
inherently a count of tablets, capsules, or packages; users may choose one of those as the dose unit when that matches
how they record doses.

**Stock run-out date**:
The predicted date a medicine's remaining stock reaches zero, derived from the scheduling simulation.
Exposed as `SimulatedRemindersRepository.stockRunOutDates: StateFlow<Map<Int, LocalDate?>>`. A `null`
value means the stock does not run out within the active simulation window; the UI renders this as
"After [simulatedThrough date]". Medicine-list display is deferred to the Compose migration; stock
settings consumes this signal today. _Avoid_: expiry date (that is the physical expiration, a separate field), depletion
date.

**Simulation window**:
The time horizon, in days from today, that `SimulatedRemindersRepository` simulates into the future.
Dynamic: each UI consumer registers its required number of days via `requestWindow(consumerId, days)`;
the repository uses the maximum of all active registrations, falling back to `DEFAULT_SIMULATION_DAYS`
(28) when no consumer is registered. A consumer releases its claim via `releaseWindow(consumerId)`.
The window grows immediately on a new maximum; it shrinks on the next natural trigger (alarm or DB
change), not immediately on release. _Avoid_: forecast horizon, lookahead period.

## Flagged ambiguities

- **Statistics vs. Analysis** — resolved (2026-05-29): code keeps the `Statistics*` naming; the UI
  tab keeps its existing "Analysis" label (`@string/analysis`). The earlier Statistics→Analysis code
  rename was **cancelled**, so no Kotlin symbols, SharedPreferences keys, or translations change. The
  two terms coexist by design: "Statistics" in code, "Analysis" on the tab.

## Example dialogue

> **Dev:** When the user opens Analysis, which view shows first?
> **Expert:** Charts by default, unless they last left it on the Reminder Table, Calendar, or Levels —
> the active view is remembered.
> **Dev:** And the 30-day setting — does that affect the Calendar too?
> **Expert:** No. The Analysis range drives Charts and Levels. The Reminder Table is not date-range
> limited, though tag and text filters can narrow its rows. The Statistics Calendar pages by month and
> shows all medicines; the medicine details calendar shows one selected medicine. Neither calendar
> uses the Analysis range.
> **Dev:** So a tag filter set elsewhere only changes the Reminder Table?
> **Expert:** Right — Charts and Levels ignore tags, the Statistics Calendar shows all medicines, and
> the medicine details calendar shows its selected medicine.

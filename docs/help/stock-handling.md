# Stock tracking and reminders

## How stock tracking works

Set a medicine's **Remaining stock** in its stock settings. When you mark a dose as taken, MedTimer subtracts the dose
amount from the stock; skipped doses do not use stock. Stock cannot fall below zero. You can change the remaining stock
or use **Refill now** to add the configured refill amount. Set the refill amount to the quantity you want added each
time you refill. A stock reminder can also be enabled without entering an initial stock amount.

## Choose what to track

In **Medicine**, select a medicine and open **Medicine stock → Tracking mode**. Set the **Medicine unit** to the
form you count, such as a pill, capsule, or drop. Enter each substance, its strength per medicine unit, and its
**Measurement unit**, such as mg.

- **Medicine mode** counts pills, capsules, drops, or other medicine units in Overview and Stocks.
- **Substance mode** uses the measured amount of the substance. For medicines with one substance, switching
  modes preserves the physical stock and the quantities set in reminders.
- For a compound medicine, choose **Add substance** for each additional ingredient. Compound medicines use
  **Medicine mode**.

A **dose** is the quantity you log for one intake. When a dose has a known unit, enter just the number. The fixed
label beside the field shows which unit applies. This applies to scheduled and linked reminders, additional doses,
variable-dose notifications, and edits to past events. Enter just the number for remaining stock, refill size, and
low-stock thresholds, too. To change a medicine's configured unit, open **Tracking mode**.

For example, configure one pill as 45 mg of substance X. In **Medicine mode**, refill with 20 pills and log a dose of 1.
Stocks shows 19 pills. In **Analysis**, the Table shows 45 mg of X for the dose, and the medication timing chart includes it in
**Substance totals** for the selected period. Totals group identical substance names and measurement units across
medicines. The amount recorded for a dose is based on the formulation saved with it. Compound doses are reported
ingredient by ingredient in the Table and Charts.

Existing medicines keep their previous stock tracking until you configure them. On first setup, MedTimer uses a
consistent unit in existing reminders when available. Amounts without a unit use the selected mode if there is no
explicit basis. If the existing units conflict, correct the affected reminders before saving the configuration.
Older logs keep their original amounts. Substance totals begin with doses recorded with a formulation.

For medicines using the original tracking, MedTimer reads the first number using your phone's number format. For
example, `1 capsule (25 mg)` deducts one capsule, with the amount in parentheses treated as a note. Keep the units
consistent between doses when using the original tracking. When you edit an older dose with a recorded unit, the
editor uses that unit. An unconfigured medicine can use a text dose when there is no known unit.

MedTimer estimates when stock may run out from the remaining amount and scheduled doses. The estimate is a projection,
not a guarantee. When an estimated run-out date is available, use **Add estimated run-out date to calendar** to create a
calendar entry for it.

## Compare medicines in Stocks

Open **Stocks** to see all medicines in one table. Each row shows the remaining quantity, estimated daily use, and
estimated time until the quantity reaches zero. The chart draws a line for each available projection, using a share of
each medicine's current stock so quantities in different units can be viewed together.

The daily estimate uses upcoming dose reminders from the next 28 calendar days. It uses each active
reminder’s configured amount. For a variable-dose reminder without a usable amount, it uses the average readable
amount logged as taken for that reminder during the previous 28 days. It excludes skipped doses,
stock and expiration alerts, and additional doses without a reminder link. **Unknown** means a projection is unavailable,
for example when there are no upcoming doses, a variable dose has no usable history, or projected dose units conflict.

Stocks shows estimated daily use with up to two decimal places and time left rounded to whole days. The
projection divides the remaining stock by the estimated daily use. The lines assume that average use continues and
that no refills occur. The estimate can differ from the run-out date in a medicine's stock settings, which follows
the timing of individual scheduled doses.

## Refill or enable a reminder from Stocks

Tap a medicine in **Stocks** to open its actions. Tap **Refill** to add the amount shown in the action. If you have not
set an amount, choose **Refill amount** to open the medicine's stock settings.

Tap **Create out of stock reminder** to set a threshold and notification frequency. If the medicine already has a
disabled stock reminder, choose **Enable** to resume it with its saved settings. An active reminder is shown as
**Active**.

## Stock reminders

Add an **Out of stock reminder** to a medicine's reminders and set the stock threshold and frequency. The reminder is
eligible when the remaining stock reaches or falls below its threshold. Choose whether to notify once when stock first
reaches the threshold, after every dose while below it, or once per day. Disable the reminder to stop these alerts.

Stock reminders are separate from dose reminders: they notify you about low stock and do not themselves deduct stock.

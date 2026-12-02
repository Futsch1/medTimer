# Stock tracking and reminders

## How stock tracking works

Set a medicine's **Remaining stock** in its stock settings. When you mark a dose as taken, MedTimer subtracts the dose
amount from the stock; skipped doses do not use stock. Stock cannot fall below zero. You can change the remaining stock
or use **Refill now** to add the configured refill amount. Set the refill amount to the quantity you want added each
time you refill. A stock reminder can also be enabled without entering an initial stock amount.

Stock is stored as a number; its display unit is inferred from the medicine's active dose reminders. Some recognized
singular and plural forms, such as `tablet` and `tablets`, are treated as the same unit. Other mixed or missing units
can make the stock unit unclear. Keep units consistent between doses; MedTimer does not convert units. When units
conflict, stock changes and run-out estimates still calculate, but their numbers may be unreliable and MedTimer omits
the stock unit rather than showing a potentially misleading one. A dose without a readable number cannot be deducted
from stock.

For dose amounts, MedTimer reads the first number using your phone's number format. For example, `1 capsule (25 mg)`
uses `1` as the amount and `capsule` as the unit; `25 mg` is explanatory and is not included. Use your phone's decimal
separator when entering amounts. The dose amount editor previews the number MedTimer will subtract. This is not a unit
conversion: the dose amount and stock need to use the same unit.

MedTimer estimates when stock may run out from the remaining amount and scheduled doses. The estimate is a projection,
not a guarantee. When an estimated run-out date is available, use **Add estimated run-out date to calendar** to create a
calendar entry for it.

## Compare medicines in Stocks

Open **Stocks** to see all medicines in one table. Each row shows the remaining quantity, estimated daily use, and
estimated time until the quantity reaches zero. The chart draws a line for each available projection, using a share of
each medicine's current stock so quantities in different units can be viewed together.

The daily estimate uses upcoming dose reminders from the next 28 calendar days. For variable-dose reminders, it uses
the average readable amount logged as taken for that reminder during the previous 28 days. It excludes skipped doses,
stock and expiration alerts, and additional doses without a reminder link. **Unknown** means a projection is unavailable,
for example when there are no upcoming doses, a variable dose has no usable history, or projected dose units conflict.

Time left divides the remaining stock by the estimated daily use. The lines assume that average use continues and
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

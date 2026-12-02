package com.futsch1.medtimer.feature.ui.stocks

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.R

@Composable
internal fun StockActionsDialog(
    medicine: Medicine,
    onRefill: () -> Unit,
    onConfigureRefill: () -> Unit,
    onCreateReminder: () -> Unit,
    onEnableReminder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canRefill = medicine.refillSize.isFinite() && medicine.refillSize > 0
    val reminders = medicine.reminders.filter { it.reminderType == ReminderType.OUT_OF_STOCK }
    val hasEnabledReminder = reminders.any { it.active }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(medicine.name) },
        text = {
            Column {
                if (canRefill) {
                    StockAction(
                        title = stringResource(R.string.refill_amount, MedicineHelper.formatAmount(medicine.refillSize, medicine)),
                        icon = R.drawable.cart2,
                        onClick = onRefill,
                    )
                } else {
                    StockAction(
                        title = stringResource(R.string.refill_size),
                        icon = R.drawable.cart2,
                        summary = stringResource(R.string.medicine_stock_settings),
                        onClick = onConfigureRefill,
                    )
                }

                when {
                    hasEnabledReminder -> StockAction(
                        title = stringResource(R.string.out_of_stock_reminder),
                        icon = R.drawable.alarm,
                        summary = stringResource(R.string.active),
                    )
                    reminders.isNotEmpty() -> StockAction(
                        title = stringResource(R.string.out_of_stock_reminder),
                        icon = R.drawable.alarm,
                        summary = stringResource(R.string.enable),
                        onClick = onEnableReminder,
                    )
                    else -> StockAction(
                        title = stringResource(R.string.create_out_of_stock_reminder),
                        icon = R.drawable.alarm,
                        onClick = onCreateReminder,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun StockAction(
    title: String,
    @DrawableRes icon: Int,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        supportingContent = summary?.let { { Text(it) } },
        modifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

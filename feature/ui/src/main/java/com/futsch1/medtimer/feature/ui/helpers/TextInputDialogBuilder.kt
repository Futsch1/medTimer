package com.futsch1.medtimer.feature.ui.helpers

import android.content.Context
import android.content.DialogInterface
import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.view.setPadding
import com.futsch1.medtimer.core.common.helpers.dpToPx
import com.futsch1.medtimer.core.common.helpers.isNumericQuantityInput
import com.futsch1.medtimer.core.common.helpers.showSoftKeyboard
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.ui.BuildConfig
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale
import kotlin.math.roundToInt

class TextInputDialogBuilder(
    private val context: Context
) {
    private var titleString: String? = null
    private var hasBeenShown = false

    @StringRes
    private var hint: Int? = null
    private var initialText: String? = null
    private var textSink: TextSink? = null
    private var cancelCallback: CancelCallback? = null
    private var inputType: Int? = null
    private var quantityUnit: String? = null
    private var validator: ((String) -> Int?)? = null

    fun interface TextSink {
        fun consumeText(text: String)
    }

    fun interface CancelCallback {
        fun cancel()
    }

    fun title(@StringRes title: Int) = apply { this.titleString = context.resources.getString(title) }

    fun title(title: String) = apply { this.titleString = title }

    fun hint(@StringRes hint: Int) = apply { this.hint = hint }

    fun initialText(initialText: String?) = apply { this.initialText = initialText }

    fun textSink(textSink: TextSink) = apply { this.textSink = textSink }

    fun cancelCallback(cancelCallback: CancelCallback) =
        apply { this.cancelCallback = cancelCallback }

    fun inputType(inputType: Int) = apply { this.inputType = inputType }

    fun decimalQuantity(unit: String) = apply { quantityUnit = unit }

    fun validate(validator: (String) -> Int?) = apply { this.validator = validator }

    fun show() {
        create().show()
    }

    /** Builds the dialog without showing it, for hosting in a [androidx.fragment.app.DialogFragment]. */
    fun create(): AlertDialog {
        check(!hasBeenShown) { "TextInputDialogBuilder can only be used once" }

        hasBeenShown = true

        val editText = TextInputEditText(context).apply {
            setSingleLine()
            showSoftInputOnFocus = true
            minimumHeight = context.resources.dpToPx(48f).roundToInt()
            id = android.R.id.input
            this@TextInputDialogBuilder.hint?.let { setHint(it) }
            this@TextInputDialogBuilder.initialText?.let { setText(it) }
            this@TextInputDialogBuilder.inputType?.let { inputType = it }
            if (quantityUnit != null) useDecimalInput()

            if (!BuildConfig.DEBUG) {
                postDelayed({
                    this.showSoftKeyboard()
                }, 200)
            }
        }

        val textInputLayout = createTextInputLayout(context).apply {
            addView(editText)
            if (quantityUnit != null) suffixText = quantityUnit
        }

        return MaterialAlertDialogBuilder(context)
            .setView(textInputLayout)
            .setPositiveButton(R.string.ok) { _: DialogInterface?, _: Int ->
                editText.text?.let { textSink?.consumeText(it.toString()) }
            }
            .setNegativeButton(R.string.cancel) { dialog: DialogInterface, _: Int ->
                cancelCallback?.cancel()
                dialog.dismiss()
            }
            .apply {
                titleString?.let { setTitle(it) }
            }.create().apply {
                val validateText = validator ?: return@apply
                setOnShowListener {
                    getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                        val input = editText.text?.toString().orEmpty()
                        val error = validateText(input)
                        if (error == null) {
                            textSink?.consumeText(input)
                            dismiss()
                        } else {
                            textInputLayout.error = context.getString(error)
                        }
                    }
                }
            }
    }

    private fun createTextInputLayout(context: Context): TextInputLayout {
        val layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val padding = context.resources.dpToPx(16f).toInt()
        return TextInputLayout(context).apply {
            this.layoutParams = layoutParams
            setPadding(padding)
        }
    }
}

private val numericQuantityFilter = InputFilter { source, start, end, destination, selectionStart, selectionEnd ->
    val edited = buildString {
        append(destination, 0, selectionStart)
        append(source, start, end)
        append(destination, selectionEnd, destination.length)
    }
    // Reject a pasted amount with a unit instead of silently turning it into a quantity in the fixed unit.
    if (isNumericQuantityInput(edited)) null else destination.subSequence(selectionStart, selectionEnd)
}

internal fun EditText.useDecimalInput() {
    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    keyListener = DigitsKeyListener.getInstance(Locale.getDefault(), false, true)
    if (numericQuantityFilter !in filters) filters += numericQuantityFilter
}

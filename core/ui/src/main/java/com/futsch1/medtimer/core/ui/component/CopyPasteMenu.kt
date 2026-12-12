package com.futsch1.medtimer.core.ui.component

import android.content.ClipData
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.nativeClipboardManager
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.time.normalizeSpaces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.WeakHashMap

/**
 * The platform Copy/Paste text toolbar for the value of a read-only field.
 * Put [modifier] on the field, call [show] with the anchor of the toolbar on a long press of the field and [dismiss] on a tap of the field.
 * A move of the field, such as a scroll, hides the toolbar of the field.
 */
internal class CopyPasteMenu<T : Any>(
    private val context: Context,
    private val textToolbar: TextToolbar,
    private val clipboard: Clipboard,
    private val scope: CoroutineScope,
    private val clipLabel: State<String>,
    private val text: State<String>,
    private val parse: State<(Context, String) -> T?>,
    private val onPaste: State<(T) -> Unit>,
    @param:StringRes private val pasteFailedMessage: Int,
) {
    private var bounds = Rect.Zero

    val modifier: Modifier = Modifier.onGloballyPositioned {
        val newBounds = it.boundsInRoot()
        if (newBounds != bounds) {
            bounds = newBounds
            hide()
        }
    }

    // The toolbar of a window is shared by all its fields, so a menu hides it only while the menu owns it.
    private val ownsToolbar: Boolean
        get() = owners[textToolbar] === this && textToolbar.status == TextToolbarStatus.Shown

    fun show(anchor: Rect) {
        // An open toolbar only refreshes its items on showMenu and keeps its old position.
        dismiss()
        owners[textToolbar] = this
        textToolbar.showMenu(
            rect = anchor,
            onCopyRequested = ::copy,
            onPasteRequested = if (clipboardHasText()) ::paste else null,
        )
    }

    /** Hides the toolbar, whichever field it belongs to. */
    fun dismiss() {
        owners.remove(textToolbar)
        if (textToolbar.status == TextToolbarStatus.Shown) textToolbar.hide()
    }

    /** Hides the toolbar if it belongs to this field. */
    fun hide() {
        if (ownsToolbar) dismiss()
    }

    // Reads only the clip description: reading the clip itself would show Android 12's "pasted from clipboard" notice on every long press.
    private fun clipboardHasText(): Boolean = clipboard.nativeClipboardManager.primaryClipDescription?.hasMimeType("text/*") == true

    private fun copy() {
        dismiss()
        val clip = ClipData.newPlainText(clipLabel.value, normalizeSpaces(text.value))
        scope.launch { clipboard.setClipEntry(ClipEntry(clip)) }
        // Android 13 and later confirm a copy themselves.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun paste() {
        dismiss()
        scope.launch {
            val clip = clipboard.getClipEntry()?.clipData
            val item = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            // coerceToText may read a content URI, so it is only the fallback.
            val pastedText = (item?.text ?: item?.coerceToText(context))?.toString()
            val value = pastedText?.let { parse.value(context, it) }
            if (value != null) {
                onPaste.value(value)
            } else {
                Toast.makeText(context, pasteFailedMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private companion object {
        val owners = WeakHashMap<TextToolbar, CopyPasteMenu<*>>()
    }
}

/**
 * A [CopyPasteMenu] that copies [text] and pastes the value that [parse] finds in the clipboard text into [onPaste].
 * Paste shows only while the clipboard holds text; text without a value shows [pasteFailedMessage] instead.
 * [clipLabel] describes the copied text to the system.
 */
@Composable
internal fun <T : Any> rememberCopyPasteMenu(
    clipLabel: String,
    text: String,
    parse: (Context, String) -> T?,
    onPaste: (T) -> Unit,
    @StringRes pasteFailedMessage: Int,
): CopyPasteMenu<T> {
    val context = LocalContext.current
    val textToolbar = LocalTextToolbar.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val currentClipLabel = rememberUpdatedState(clipLabel)
    val currentText = rememberUpdatedState(text)
    val currentParse = rememberUpdatedState(parse)
    val currentOnPaste = rememberUpdatedState(onPaste)
    val menu = remember(context, textToolbar, clipboard, scope, pasteFailedMessage) {
        CopyPasteMenu(context, textToolbar, clipboard, scope, currentClipLabel, currentText, currentParse, currentOnPaste, pasteFailedMessage)
    }
    DisposableEffect(menu) { onDispose { menu.hide() } }
    return menu
}

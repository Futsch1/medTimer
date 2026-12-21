package com.futsch1.medtimer.feature.ui.preferences

import android.app.Dialog
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment

class RingtonePreferenceDialogFragment : DialogFragment() {
    private var selectedIndex = -1
    private var ringtoneUris = emptyList<Uri?>()
    private var previewRingtone: Ringtone? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ringtoneType = requireArguments().getInt(KEY_TYPE)
        val showDefault = requireArguments().getBoolean(KEY_SHOW_DEFAULT)
        val showSilent = requireArguments().getBoolean(KEY_SHOW_SILENT)
        val defaultUri = RingtoneManager.getDefaultUri(ringtoneType)
        val currentUri = requireArguments().getString(KEY_URI)?.let(Uri::parse)
        val manager = RingtoneManager(requireContext()).apply {
            setType(ringtoneType)
        }
        val names = mutableListOf<String>()
        ringtoneUris = buildUris(defaultUri, names, showSilent, showDefault, manager)
        selectedIndex = calculateSelectedIndex(currentUri, defaultUri, showSilent, showDefault, manager)

        return AlertDialog.Builder(requireContext())
            .setTitle(requireArguments().getCharSequence(KEY_TITLE))
            .setSingleChoiceItems(names.toTypedArray(), selectedIndex) { _, which ->
                selectedIndex = which
                playPreview(ringtoneUris.getOrNull(which))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                parentFragmentManager.setFragmentResult(
                    RESULT,
                    Bundle().apply {
                        putString(KEY_PREFERENCE, requireArguments().getString(KEY_PREFERENCE))
                        putString(KEY_URI, ringtoneUris.getOrNull(selectedIndex)?.toString())
                    }
                )
            }
            .create()
    }

    private fun calculateSelectedIndex(
        currentUri: Uri?,
        defaultUri: Uri,
        showSilent: Boolean,
        showDefault: Boolean,
        manager: RingtoneManager
    ): Int {
        var index = ringtoneUris.indexOfFirst { it == currentUri }
        if (index < 0 && currentUri != null) {
            val managerPosition = try {
                manager.getRingtonePosition(currentUri)
            } catch (_: NumberFormatException) {
                -1
            }
            if (managerPosition >= 0) {
                index = managerPosition +
                        (if (showDefault) 1 else 0) +
                        (if (showSilent) 1 else 0)
            } else if (currentUri == defaultUri && showDefault) {
                index = 0
            }
        }
        return index
    }

    private fun buildUris(
        defaultUri: Uri?,
        names: MutableList<String>,
        showSilent: Boolean,
        showDefault: Boolean,
        manager: RingtoneManager
    ): List<Uri?> = buildList {
        if (showDefault) {
            add(defaultUri)
            names += RingtoneManager.getRingtone(requireContext(), defaultUri)?.getTitle(requireContext())
                ?: getString(android.R.string.untitled)
        }
        if (showSilent) {
            add(null)
            names += getString(android.R.string.untitled)
        }
        manager.cursor.use { cursor ->
            while (cursor.moveToNext()) {
                add(manager.getRingtoneUri(cursor.position))
                names += cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)
            }
        }
    }

    override fun onStop() {
        previewRingtone?.stop()
        previewRingtone = null
        super.onStop()
    }

    private fun playPreview(uri: Uri?) {
        previewRingtone?.stop()
        previewRingtone = null
        if (uri == null) return

        previewRingtone = runCatching {
            RingtoneManager.getRingtone(requireContext(), uri)?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                play()
            }
        }.getOrNull()
    }

    companion object {
        const val RESULT = "ringtone_preference_result"
        const val KEY_PREFERENCE = "preference_key"
        const val KEY_URI = "uri"
        private const val KEY_TYPE = "type"
        private const val KEY_SHOW_DEFAULT = "show_default"
        private const val KEY_SHOW_SILENT = "show_silent"
        private const val KEY_TITLE = "title"

        fun newInstance(preference: RingtonePreference) = RingtonePreferenceDialogFragment().apply {
            arguments = Bundle().apply {
                putString(KEY_PREFERENCE, preference.key)
                putString(KEY_URI, preference.ringtone?.toString())
                putInt(KEY_TYPE, preference.ringtoneType)
                putBoolean(KEY_SHOW_DEFAULT, preference.showDefault)
                putBoolean(KEY_SHOW_SILENT, preference.showSilent)
                putCharSequence(KEY_TITLE, preference.dialogTitle)
            }
        }
    }
}

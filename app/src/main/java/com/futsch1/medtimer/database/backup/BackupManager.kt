package com.futsch1.medtimer.database.backup

import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.FileHelper
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.BackupInterval
import com.futsch1.medtimer.core.domain.repository.BackupRepository
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import com.futsch1.medtimer.core.ui.ProgressDialogFragment
import com.futsch1.medtimer.feature.ui.exporters.ExportBackupPath
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

class BackupManager @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val lifecycleOwner: LifecycleOwner,
    @Assisted("openFile") private val openFileLauncher: ActivityResultLauncher<Intent>?,
    @Assisted("openDirectory") private val openDirectoryLauncher: ActivityResultLauncher<Intent>?,
    @Assisted private val fragmentManager: FragmentManager? = null,
    private val preferencesDataSource: PreferencesDataSource,
    private val persistentDataDataSource: PersistentDataDataSource,
    private val backupRepository: BackupRepository,
    private val symptomRepository: SymptomRepository,
    @param:Dispatcher(MedTimerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    @param:Dispatcher(MedTimerDispatchers.Main) private val mainDispatcher: CoroutineDispatcher
) {
    private var directorySelectionHandled = false
    private var automaticBackupJob: Job? = null

    @AssistedFactory
    fun interface Factory {
        fun create(
            context: Context,
            lifecycleOwner: LifecycleOwner,
            @Assisted("openFile") openFileLauncher: ActivityResultLauncher<Intent>?,
            @Assisted("openDirectory") openDirectoryLauncher: ActivityResultLauncher<Intent>?,
            fragmentManager: FragmentManager?
        ): BackupManager
    }

    fun createBackup() = selectBackupType()

    fun configureAutomaticBackup() = selectAutomaticBackupInterval()

    fun restoreBackup() {
        MaterialAlertDialogBuilder(context)
            .setTitle(com.futsch1.medtimer.core.ui.R.string.restore)
            .setMessage(
                context.getString(com.futsch1.medtimer.core.ui.R.string.restore_start),
            )
            .setCancelable(true)
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ -> openBackup() }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { _, _ -> }.show()
    }

    private fun selectBackupType() {
        val alertDialogBuilder = MaterialAlertDialogBuilder(context)
        alertDialogBuilder.setTitle(com.futsch1.medtimer.core.ui.R.string.backup)
        val checkedItems = booleanArrayOf(true, true, true)
        alertDialogBuilder.setMultiChoiceItems(
            com.futsch1.medtimer.core.ui.R.array.backup_types,
            checkedItems
        ) { _: DialogInterface?, which: Int, isChecked: Boolean -> checkedItems[which] = isChecked }
        alertDialogBuilder.setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
            lifecycleOwner.lifecycleScope.launch {
                performBackup(checkedItems)
            }
        }
        alertDialogBuilder.show()
    }

    private fun selectAutomaticBackupInterval() {
        directorySelectionHandled = false
        val currentInterval = preferencesDataSource.preferences.value.automaticBackupInterval
        val options = context.resources.getStringArray(com.futsch1.medtimer.core.ui.R.array.automatic_backup_options)
        val checkedItem = currentInterval.ordinal

        MaterialAlertDialogBuilder(context)
            .setTitle(com.futsch1.medtimer.core.ui.R.string.automatic_backup)
            .setSingleChoiceItems(options, checkedItem) { dialog, which ->
                val selectedValue = BackupInterval.entries[which]
                preferencesDataSource.setAutomaticBackupInterval(selectedValue)
                if (selectedValue != BackupInterval.NEVER) {
                    requestDirectorySelection()
                }
                dialog.dismiss()
            }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel, null)
            .show()
    }

    fun directorySelected(uri: Uri?) {
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            preferencesDataSource.setAutomaticBackupDirectory(uri)
        }
    }

    fun directorySelectionFinished(uri: Uri?) {
        if (uri == null) return

        directorySelectionHandled = false
        directorySelected(uri)
    }

    private fun openBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "application/json"
        openFileLauncher?.launch(intent)
    }

    private suspend fun performBackup(checkedItems: BooleanArray) {
        val progressDialogFragment = ProgressDialogFragment()
        lifecycleOwner.lifecycleScope.launch(mainDispatcher) {
            fragmentManager?.let { progressDialogFragment.show(it, "backup") }
        }

        val gson = GsonBuilder().setPrettyPrinting().create()
        val jsonObject = JsonObject()
        if (checkedItems[0]) {
            jsonObject.add(
                MEDICINE_KEY, createBackup(
                    JSONMedicineBackup(backupRepository),
                    backupRepository.getMedicineBackup()
                )
            )
        }
        if (checkedItems[1]) {
            jsonObject.add(
                EVENT_KEY, createBackup(
                    JSONReminderEventBackup(backupRepository),
                    backupRepository.getReminderEventBackup()
                )
            )
        }
        if (checkedItems[2]) {
            jsonObject.add(SYMPTOMS_KEY, createBackup(JSONSymptomsBackup(symptomRepository), listOf(symptomRepository.read())))
        }
        if (checkedItems.any { it }) {
            jsonObject.add(SETTINGS_KEY, JSONSettingsBackup(preferencesDataSource).createBackup())
            createAndSave(gson.toJson(jsonObject))
        }
        lifecycleOwner.lifecycleScope.launch(mainDispatcher) {
            if (fragmentManager != null) {
                progressDialogFragment.dismiss()
            }
        }
    }

    private fun <T> createBackup(jsonBackup: JSONBackup<T>, backupData: List<T>): JsonElement {
        return jsonBackup.createBackup(
            backupRepository.databaseVersion,
            backupData
        )
    }

    private fun createAndSave(fileContent: String?) {
        val file = File(context.cacheDir, ExportBackupPath.backupFilename)
        if (FileHelper.saveToFile(file, fileContent)) {
            FileHelper.shareFile(context, file)
        } else {
            lifecycleOwner.lifecycleScope.launch(mainDispatcher) {
                Toast.makeText(context, com.futsch1.medtimer.core.ui.R.string.backup_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun fileSelected(data: Uri) {
        lifecycleOwner.lifecycleScope.launch(ioDispatcher) {
            val json = FileHelper.readFromUri(data, context.contentResolver)

            val progressDialogFragment = ProgressDialogFragment()
            withContext(mainDispatcher) {
                fragmentManager?.let { progressDialogFragment.show(it, "restore") }
            }
            var restoreSuccessful = false
            if (json != null) {
                Log.d(LogTags.BACKUP, "Starting backup restore: $data")
                restoreSuccessful = restoreCombinedBackup(json)
            }

            if (!restoreSuccessful && json != null) {
                // Try legacy backup formats
                restoreSuccessful = restoreBackup(json, JSONMedicineBackup(backupRepository)) || restoreBackup(
                    json,
                    JSONReminderEventBackup(backupRepository)
                )
            }
            Log.d(LogTags.BACKUP, "Backup restore finished")
            withContext(mainDispatcher) {
                if (fragmentManager != null) {
                    progressDialogFragment.dismiss()
                }

                MaterialAlertDialogBuilder(context)
                    .setMessage(if (restoreSuccessful) com.futsch1.medtimer.core.ui.R.string.restore_successful else com.futsch1.medtimer.core.ui.R.string.restore_failed)
                    .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ -> }
                    .show()
            }
        }
    }

    internal suspend fun restoreCombinedBackup(json: String): Boolean {
        try {
            val rootElement = JsonParser.parseString(json)
            if (!rootElement.isJsonObject) return false
            val root = rootElement.asJsonObject
            val medicineBackup = JSONMedicineBackup(backupRepository)
            val medicines = root[MEDICINE_KEY]?.let { medicineBackup.parseBackup(it.toString()) ?: return false }
            val events = root[EVENT_KEY]?.let { JSONReminderEventBackup(backupRepository).parseBackup(it.toString()) ?: return false }
            val symptomBackup = JSONSymptomsBackup(symptomRepository)
            val symptoms = root[SYMPTOMS_KEY]?.let {
                symptomBackup.parseSection(it) ?: return false
            }
            if (medicines == null && events == null && symptoms == null) return false

            val restoredMedicineIds = medicines?.let { medicineBackup.restoreMedicines(it) }.orEmpty()
            if (events != null) {
                JSONReminderEventBackup(backupRepository, restoredMedicineIds).applyBackup(events)
            }
            symptoms?.let { symptomBackup.applyBackup(it) }
            root[SETTINGS_KEY]?.let { JSONSettingsBackup(preferencesDataSource).applyBackup(it.toString()) }
            return true
        } catch (_: JsonSyntaxException) {
            return false
        } catch (_: IOException) {
            return false
        }
    }

    private suspend fun <T> restoreBackup(json: String, backup: JSONBackup<T>): Boolean {
        val backupData: List<T>? = backup.parseBackup(json)
        if (backupData != null) {
            backup.applyBackup(backupData)
            return true
        }
        return false
    }

    fun autoBackup() {
        val interval = preferencesDataSource.preferences.value.automaticBackupInterval
        if (interval == BackupInterval.NEVER) return

        val lastBackup = persistentDataDataSource.data.value.lastAutomaticBackup
        val now = LocalDate.now()

        val shouldBackup = when (interval) {
            BackupInterval.DAILY -> lastBackup.plusDays(1) <= now
            BackupInterval.WEEKLY -> lastBackup.plusDays(7) <= now
            BackupInterval.MONTHLY -> lastBackup.plusDays(30) <= now
        }

        if (shouldBackup) {
            Log.d(LogTags.BACKUP, "Starting auto backup, last was at $lastBackup")
            val directoryUri = preferencesDataSource.preferences.value.automaticBackupDirectory
            if (directoryUri == null) {
                requestDirectorySelection()
                return
            }

            if (!hasWritePermission(directoryUri)) {
                requestDirectorySelection()
                return
            }

            if (automaticBackupJob?.isActive == true) return

            automaticBackupJob = lifecycleOwner.lifecycleScope.launch {
                val success = performAutoBackup(directoryUri)
                withContext(mainDispatcher) {
                    if (success) {
                        Toast.makeText(
                            context,
                            context.getString(
                                com.futsch1.medtimer.core.ui.R.string.backup_successful_to,
                                ExportBackupPath.backupFilename
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        requestDirectorySelection()
                    }
                }
            }
        }
    }

    private suspend fun performAutoBackup(directoryUri: Uri): Boolean = withContext(ioDispatcher) {
        try {
            val gson = GsonBuilder().setPrettyPrinting().create()
            val jsonObject = JsonObject()
            jsonObject.add(
                MEDICINE_KEY, createBackup(
                    JSONMedicineBackup(backupRepository),
                    backupRepository.getMedicineBackup()
                )
            )
            jsonObject.add(
                EVENT_KEY, createBackup(
                    JSONReminderEventBackup(backupRepository),
                    backupRepository.getReminderEventBackup()
                )
            )
            jsonObject.add(SYMPTOMS_KEY, createBackup(JSONSymptomsBackup(symptomRepository), listOf(symptomRepository.read())))
            jsonObject.add(SETTINGS_KEY, JSONSettingsBackup(preferencesDataSource).createBackup())

            val success = saveToDirectory(directoryUri, ExportBackupPath.backupFilename, gson.toJson(jsonObject))
            if (success) {
                persistentDataDataSource.setLastAutomaticBackup(LocalDate.now())
            }
            success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(LogTags.BACKUP, "Auto backup failed", e)
            false
        }
    }

    private fun hasWritePermission(uri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == uri && permission.isWritePermission
        }
    }

    private fun requestDirectorySelection() {
        if (directorySelectionHandled) return
        directorySelectionHandled = true

        if (openDirectoryLauncher != null) {
            MaterialAlertDialogBuilder(context)
                .setTitle(com.futsch1.medtimer.core.ui.R.string.automatic_backup)
                .setMessage(com.futsch1.medtimer.core.ui.R.string.automatic_backup_directory_required)
                .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ -> openDirectorySelection() }
                .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel, null)
                .show()
        } else {
            MaterialAlertDialogBuilder(context)
                .setMessage(com.futsch1.medtimer.core.ui.R.string.backup_failed)
                .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ -> }
                .show()
        }
    }

    private fun openDirectorySelection() {
        openDirectoryLauncher?.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
    }

    private fun saveToDirectory(directoryUri: Uri, filename: String, content: String): Boolean {
        return try {
            val root = DocumentFile.fromTreeUri(context, directoryUri)
            val file = root?.createFile("application/json", filename)
            if (file != null) {
                val outputStream = context.contentResolver.openOutputStream(file.uri) ?: return false
                outputStream.use { it.write(content.toByteArray()) }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(LogTags.BACKUP, "Auto backup failed", e)
            false
        }
    }

    companion object {
        private const val MEDICINE_KEY = "medicines"
        private const val EVENT_KEY = "events"
        private const val SYMPTOMS_KEY = "symptoms"
        private const val SETTINGS_KEY = "settings"
    }
}

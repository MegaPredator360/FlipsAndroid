package com.megapredator360.floatingips

import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.tabs.TabLayout
import com.megapredator360.floatingips.databinding.ActivityMainBinding
import java.io.IOException

class MainActivity : AppCompatActivity() {

    private enum class Mode { APPLY, CREATE }
    private enum class Format(val label: String, val extension: String) {
        BPS("BPS", "bps"), IPS("IPS", "ips"), UPS("UPS", "ups")
    }

    private lateinit var binding: ActivityMainBinding

    private var firstUri: Uri? = null
    private var secondUri: Uri? = null
    private var outputUri: Uri? = null
    private var detectedApplyFormat: Format? = null
    private var createFormat: Format = Format.BPS

    private val pickFirst = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (currentMode() == Mode.APPLY && detectFormat(uri) != null) {
                AlertDialog.Builder(this)
                    .setTitle(R.string.error_rom_is_patch_title)
                    .setMessage(R.string.error_rom_is_patch_message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                return@registerForActivityResult
            }
            firstUri = uri
            binding.tvFirstFile.text = displayName(uri)
            binding.cardSelectFirst.isChecked = true
            updateOutputCardEnabled()
        }
    }

    private val pickSecond = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            secondUri = uri
            binding.tvSecondFile.text = displayName(uri)
            binding.cardSelectSecond.isChecked = true
            if (currentMode() == Mode.APPLY) {
                updateDetectedFormat(uri)
            }
            updateOutputCardEnabled()
        }
    }

    private val pickOutputLocation = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            outputUri = uri
            binding.tvOutputName.text = displayName(uri)
            binding.cardOutputName.isChecked = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout) { view, insets ->
            val statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            view.setPadding(0, statusBarInset.top, 0, 0)
            insets
        }

        binding.tabLayoutMode.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = onModeChanged()
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        binding.cardSelectFirst.setOnClickListener { pickFirst.launch(arrayOf("*/*")) }
        binding.cardSelectSecond.setOnClickListener { pickSecond.launch(arrayOf("*/*")) }
        binding.cardOutputName.setOnClickListener { pickOutputLocation.launch(outputFileName(currentMode())) }
        binding.btnRun.setOnClickListener { runPatchOperation() }

        binding.cardSelectFirst.setOnCheckedChangeListener { _, isChecked ->
            binding.ivCheckFirst.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }
        binding.cardSelectSecond.setOnCheckedChangeListener { _, isChecked ->
            binding.ivCheckSecond.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }
        binding.cardOutputName.setOnCheckedChangeListener { _, isChecked ->
            binding.ivCheckOutput.visibility = if (isChecked) View.VISIBLE else View.INVISIBLE
        }

        val formatAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            Format.values().map { it.label }
        )
        binding.actvFormat.setAdapter(formatAdapter)
        binding.actvFormat.setText(createFormat.label, false)
        binding.actvFormat.setOnItemClickListener { _, _, position, _ ->
            createFormat = Format.values()[position]
            onCreateFormatChanged()
        }

        onModeChanged()
    }

    private fun currentMode(): Mode =
        if (binding.tabLayoutMode.selectedTabPosition == 0) Mode.APPLY else Mode.CREATE

    private fun currentFormat(): Format = when (currentMode()) {
        Mode.APPLY -> detectedApplyFormat
            ?: throw IllegalStateException(getString(R.string.error_format_unknown))
        Mode.CREATE -> createFormat
    }

    private fun outputFileName(mode: Mode): String = when (mode) {
        Mode.APPLY -> applyOutputFileName()
        Mode.CREATE -> createOutputFileName()
    }

    private fun applyOutputFileName(): String {
        val patchName = secondUri?.let { displayName(it) } ?: return "patched.bin"
        val patchBaseName = patchName.substringBeforeLast('.', patchName)
        val romExtension = firstUri?.let { displayName(it) }?.substringAfterLast('.', "")
        return if (!romExtension.isNullOrEmpty()) "$patchBaseName.$romExtension" else patchBaseName
    }

    private fun createOutputFileName(): String {
        val targetName = secondUri?.let { displayName(it) } ?: return "patch.${createFormat.extension}"
        val targetBaseName = targetName.substringBeforeLast('.', targetName)
        return "$targetBaseName.${createFormat.extension}"
    }

    private fun resetOutputSelection() {
        outputUri = null
        binding.cardOutputName.isChecked = false
        binding.tvOutputName.setText(R.string.no_output_selected)
    }

    private fun onCreateFormatChanged() {
        val uri = outputUri ?: return
        val newName = createOutputFileName()
        if (displayName(uri) == newName) return

        val renamedUri = try {
            DocumentsContract.renameDocument(contentResolver, uri, newName)
        } catch (e: Exception) {
            null
        }

        if (renamedUri != null) {
            outputUri = renamedUri
            binding.tvOutputName.text = displayName(renamedUri)
        } else {
            resetOutputSelection()
            showErrorDialog(getString(R.string.status_rename_failed))
        }
    }

    private fun updateOutputCardEnabled() {
        val enabled = firstUri != null && secondUri != null
        binding.cardOutputName.isEnabled = enabled
        binding.dividerOutput.isEnabled = enabled
        binding.tilFormat.isEnabled = enabled
        binding.actvFormat.isEnabled = enabled
    }

    private fun detectFormat(uri: Uri): Format? {
        val header = ByteArray(5)
        val bytesRead = contentResolver.openInputStream(uri)?.use { it.read(header) } ?: return null
        if (bytesRead <= 0) return null
        val signature = String(header, 0, bytesRead, Charsets.US_ASCII)
        return when {
            signature.startsWith("BPS1") -> Format.BPS
            signature.startsWith("UPS1") -> Format.UPS
            signature.startsWith("PATCH") -> Format.IPS
            else -> null
        }
    }

    private fun updateDetectedFormat(uri: Uri) {
        val detected = detectFormat(uri)
        detectedApplyFormat = detected
        if (detected == null) {
            secondUri = null
            binding.tvSecondFile.setText(R.string.no_file_selected)
            binding.cardSelectSecond.isChecked = false
            updateOutputCardEnabled()
            AlertDialog.Builder(this)
                .setTitle(R.string.error_invalid_patch_title)
                .setMessage(R.string.error_invalid_patch_message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun showErrorDialog(message: String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.error_generic_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun onModeChanged() {
        val isApply = currentMode() == Mode.APPLY
        binding.tvSelectFirstLabel.setText(if (isApply) R.string.select_rom else R.string.select_source)
        binding.ivSelectFirstIcon.setImageResource(if (isApply) R.drawable.ic_file else R.drawable.ic_broom)
        binding.tvSelectSecondLabel.setText(if (isApply) R.string.select_patch else R.string.select_target)
        binding.ivSelectSecondIcon.setImageResource(if (isApply) R.drawable.ic_stamp else R.drawable.ic_construction)
        binding.btnRun.setText(if (isApply) R.string.action_apply else R.string.action_create)

        binding.tilFormat.visibility = if (isApply) View.GONE else View.VISIBLE
        detectedApplyFormat = null

        firstUri = null
        secondUri = null
        binding.tvFirstFile.setText(R.string.no_file_selected)
        binding.tvSecondFile.setText(R.string.no_file_selected)
        binding.cardSelectFirst.isChecked = false
        binding.cardSelectSecond.isChecked = false
        resetOutputSelection()
        updateOutputCardEnabled()
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
        return uri.lastPathSegment ?: uri.toString()
    }

    private fun setBusy(busy: Boolean) {
        binding.progressBar.visibility = if (busy) View.VISIBLE else View.GONE
        binding.btnRun.isEnabled = !busy
        binding.cardSelectFirst.isEnabled = !busy
        binding.dividerFirst.isEnabled = !busy
        binding.cardSelectSecond.isEnabled = !busy
        binding.dividerSecond.isEnabled = !busy
        val outputEnabled = !busy && firstUri != null && secondUri != null
        binding.cardOutputName.isEnabled = outputEnabled
        binding.dividerOutput.isEnabled = outputEnabled
        binding.tilFormat.isEnabled = outputEnabled
        binding.actvFormat.isEnabled = outputEnabled
        binding.tabLayoutMode.isEnabled = !busy
    }

    private fun runPatchOperation() {
        val a = firstUri
        val b = secondUri
        if (a == null || b == null) {
            showErrorDialog(getString(R.string.status_missing_files))
            return
        }

        val out = outputUri
        if (out == null) {
            showErrorDialog(getString(R.string.status_missing_output))
            return
        }

        val mode = currentMode()
        val format = try {
            currentFormat()
        } catch (e: IllegalStateException) {
            showErrorDialog(e.message ?: getString(R.string.error_format_unknown))
            return
        }

        setBusy(true)

        Thread {
            try {
                val aBytes = readBytes(a)
                val bBytes = readBytes(b)

                val result = when (mode) {
                    Mode.APPLY -> when (format) {
                        Format.BPS -> NativeBridge.applyBpsPatch(patch = bBytes, input = aBytes)
                        Format.IPS -> NativeBridge.applyIpsPatch(patch = bBytes, input = aBytes)
                        Format.UPS -> NativeBridge.applyUpsPatch(patch = bBytes, input = aBytes)
                    }
                    Mode.CREATE -> when (format) {
                        Format.BPS -> NativeBridge.createBpsPatch(source = aBytes, target = bBytes)
                        Format.IPS -> NativeBridge.createIpsPatch(source = aBytes, target = bBytes)
                        Format.UPS -> throw UnsupportedOperationException(getString(R.string.error_ups_create))
                    }
                }

                contentResolver.openOutputStream(out)?.use { it.write(result) }
                    ?: throw IOException(getString(R.string.error_cannot_open_output))

                runOnUiThread {
                    setBusy(false)
                    Toast.makeText(this, R.string.status_saved, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setBusy(false)
                    showErrorDialog(getString(R.string.status_error, e.message))
                }
            }
        }.start()
    }

    private fun readBytes(uri: Uri): ByteArray {
        return contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException(getString(R.string.error_cannot_read_file, uri))
    }
}

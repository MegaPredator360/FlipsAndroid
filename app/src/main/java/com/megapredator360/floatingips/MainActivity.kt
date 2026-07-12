package com.megapredator360.floatingips

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
    private var pendingResult: ByteArray? = null

    private val pickFirst = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            firstUri = uri
            binding.tvFirstFile.text = displayName(uri)
        }
    }

    private val pickSecond = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            secondUri = uri
            binding.tvSecondFile.text = displayName(uri)
        }
    }

    private val saveResult = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val data = pendingResult
        if (uri != null && data != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { it.write(data) }
                    ?: throw IOException("No se pudo abrir el destino para escritura")
                binding.tvStatus.text = getString(R.string.status_saved)
            } catch (e: Exception) {
                binding.tvStatus.text = getString(R.string.status_error, e.message)
            }
        }
        pendingResult = null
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
        binding.btnSelectFirst.setOnClickListener { pickFirst.launch(arrayOf("*/*")) }
        binding.btnSelectSecond.setOnClickListener { pickSecond.launch(arrayOf("*/*")) }
        binding.btnRun.setOnClickListener { runPatchOperation() }

        onModeChanged()
    }

    private fun currentMode(): Mode =
        if (binding.tabLayoutMode.selectedTabPosition == 0) Mode.APPLY else Mode.CREATE

    private fun currentFormat(): Format = when {
        binding.rbFormatIps.isChecked -> Format.IPS
        binding.rbFormatUps.isChecked -> Format.UPS
        else -> Format.BPS
    }

    private fun onModeChanged() {
        val isApply = currentMode() == Mode.APPLY
        binding.btnSelectFirst.setText(if (isApply) R.string.select_rom else R.string.select_source)
        binding.btnSelectSecond.setText(if (isApply) R.string.select_patch else R.string.select_target)
        binding.btnRun.setText(if (isApply) R.string.action_apply else R.string.action_create)

        firstUri = null
        secondUri = null
        binding.tvFirstFile.setText(R.string.no_file_selected)
        binding.tvSecondFile.setText(R.string.no_file_selected)
        binding.tvStatus.setText(R.string.status_ready)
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
        binding.btnSelectFirst.isEnabled = !busy
        binding.btnSelectSecond.isEnabled = !busy
        binding.tabLayoutMode.isEnabled = !busy
        binding.radioGroupFormat.isEnabled = !busy
    }

    private fun runPatchOperation() {
        val a = firstUri
        val b = secondUri
        if (a == null || b == null) {
            binding.tvStatus.setText(R.string.status_missing_files)
            return
        }

        val mode = currentMode()
        val format = currentFormat()

        setBusy(true)
        binding.tvStatus.setText(R.string.status_processing)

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

                val suggestedName = when (mode) {
                    Mode.APPLY -> "patched.bin"
                    Mode.CREATE -> "patch.${format.extension}"
                }

                runOnUiThread {
                    setBusy(false)
                    pendingResult = result
                    saveResult.launch(suggestedName)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setBusy(false)
                    binding.tvStatus.text = getString(R.string.status_error, e.message)
                }
            }
        }.start()
    }

    private fun readBytes(uri: Uri): ByteArray {
        return contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("No se pudo leer $uri")
    }
}

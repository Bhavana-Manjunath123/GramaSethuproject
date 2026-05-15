package com.gramasethu.app.ui

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.ValueEventListener
import com.gramasethu.app.data.Bridge
import com.gramasethu.app.data.BridgeRepository
import com.gramasethu.app.databinding.ActivityReportBinding

class ReportActivity : AppCompatActivity() {
    private lateinit var binding: ActivityReportBinding
    private val repository = BridgeRepository()
    private var listener: ValueEventListener? = null
    private var bridges = emptyList<Bridge>()
    private var selectedBridge: Bridge? = null
    private var selectedImageUri: Uri? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        binding.previewImage.setImageURI(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.selectImageButton.setOnClickListener { pickImage.launch("image/*") }
        binding.submitReportButton.setOnClickListener { submitReport() }
        loadBridges()
    }

    override fun onDestroy() {
        listener?.let(repository::removeBridgeListener)
        super.onDestroy()
    }

    private fun loadBridges() {
        binding.progressBar.visibility = View.VISIBLE
        listener = repository.observeBridges(
            onResult = { result ->
                binding.progressBar.visibility = View.GONE
                bridges = result
                renderSpinner()
            },
            onError = { Toast.makeText(this, "Using sample bridge data: $it", Toast.LENGTH_LONG).show() }
        )
    }

    private fun renderSpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            bridges.map { it.displayName }
        )
        binding.bridgeSpinner.adapter = adapter
        binding.bridgeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedBridge = bridges.getOrNull(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedBridge = null
            }
        }

        val requestedId = intent.getStringExtra(EXTRA_BRIDGE_ID)
        val index = bridges.indexOfFirst { it.id == requestedId }.takeIf { it >= 0 } ?: 0
        if (bridges.isNotEmpty()) {
            binding.bridgeSpinner.setSelection(index)
            selectedBridge = bridges[index]
        }
    }

    private fun submitReport() {
        val bridge = selectedBridge
        val issue = binding.issueInput.text?.toString()?.trim().orEmpty()

        if (bridge == null) {
            toast("Select a bridge.")
            return
        }
        if (issue.length < 8) {
            toast("Describe the issue in a little more detail.")
            return
        }

        setLoading(true)
        repository.submitReport(bridge, issue, selectedImageUri) { success, error ->
            setLoading(false)
            if (success) {
                toast("Report submitted. Thank you for helping keep the route safe.")
                finish()
            } else {
                toast(error ?: "Could not submit report.")
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.submitReportButton.isEnabled = !loading
        binding.selectImageButton.isEnabled = !loading
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        const val EXTRA_BRIDGE_ID = "extra_bridge_id"
    }
}

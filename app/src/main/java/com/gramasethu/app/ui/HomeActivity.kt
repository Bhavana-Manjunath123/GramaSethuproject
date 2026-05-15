package com.gramasethu.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.gms.location.LocationServices
import com.google.firebase.database.ValueEventListener
import com.gramasethu.app.R
import com.gramasethu.app.data.Bridge
import com.gramasethu.app.data.BridgeRepository
import com.gramasethu.app.data.BridgeStatus
import com.gramasethu.app.data.GoogleBridgeSearchClient
import com.gramasethu.app.databinding.ActivityHomeBinding
import kotlin.concurrent.thread

class HomeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHomeBinding
    private val repository = BridgeRepository()
    private var listener: ValueEventListener? = null
    private var allBridges = emptyList<Bridge>()
    private var visibleBridges = emptyList<Bridge>()
    private var googleBridges = emptyList<Bridge>()
    private var selectedBridge: Bridge? = null
    private var bridgeSelectionWasTouched = false
    private var searchVersion = 0
    private var nearbyVersion = 0
    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadNearbyGoogleBridges()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.searchInput.doAfterTextChanged { filterBridges(it?.toString().orEmpty(), searchGoogle = true) }
        binding.openMapButton.setOnClickListener { openMap() }
        binding.quickReportButton.setOnClickListener { openReport() }
        binding.refreshButton.setOnClickListener { loadBridges() }
        binding.bridgeSpinner.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                bridgeSelectionWasTouched = true
            }
            false
        }

        loadBridges()
    }

    override fun onDestroy() {
        listener?.let(repository::removeBridgeListener)
        super.onDestroy()
    }

    private fun loadBridges() {
        listener?.let(repository::removeBridgeListener)
        binding.progressBar.visibility = View.VISIBLE
        listener = repository.observeBridges(
            onResult = { bridges ->
                binding.progressBar.visibility = View.GONE
                allBridges = bridges
                filterBridges(binding.searchInput.text?.toString().orEmpty(), searchGoogle = false)
                if (binding.searchInput.text.isNullOrBlank()) {
                    searchGoogleMaps(DEFAULT_GOOGLE_BRIDGE_QUERY)
                    loadNearbyGoogleBridges()
                }
            },
            onError = { Toast.makeText(this, "Using sample bridge data: $it", Toast.LENGTH_LONG).show() }
        )
    }

    private fun filterBridges(query: String, searchGoogle: Boolean) {
        val localMatches = if (query.isBlank()) {
            allBridges
        } else {
            allBridges.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.village.contains(query, ignoreCase = true) ||
                    it.district.contains(query, ignoreCase = true)
            }
        }
        visibleBridges = mergeBridges(localMatches, googleBridges)
        renderSpinner()

        if (searchGoogle && query.length >= 3) {
            searchGoogleMaps(query)
        } else if (query.length < 3) {
            googleBridges = emptyList()
            visibleBridges = localMatches
            renderSpinner()
        }
    }

    private fun renderSpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            visibleBridges.map { it.displayName }
        )
        binding.bridgeSpinner.adapter = adapter
        binding.bridgeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedBridge = visibleBridges.getOrNull(position)
                renderSelection()
                if (bridgeSelectionWasTouched) {
                    bridgeSelectionWasTouched = false
                    openMap()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedBridge = null
                renderSelection()
            }
        }
        selectedBridge = visibleBridges.firstOrNull()
        renderSelection()
    }

    private fun searchGoogleMaps(query: String) {
        val version = ++searchVersion
        binding.progressBar.visibility = View.VISIBLE
        thread {
            val results = runCatching {
                GoogleBridgeSearchClient(getString(R.string.maps_api_key)).search(query)
            }.getOrDefault(emptyList())

            runOnUiThread {
                if (version != searchVersion) return@runOnUiThread
                binding.progressBar.visibility = View.GONE
                googleBridges = results.map { googleBridge ->
                    val known = allBridges.firstOrNull {
                        it.name.equals(googleBridge.name, ignoreCase = true) ||
                            googleBridge.name.contains(it.name, ignoreCase = true) ||
                            it.name.contains(googleBridge.name, ignoreCase = true)
                    }
                    known?.copy(
                        id = googleBridge.id,
                        name = googleBridge.name,
                        village = googleBridge.village.ifBlank { known.village },
                        district = googleBridge.district.ifBlank { known.district },
                        latitude = googleBridge.latitude,
                        longitude = googleBridge.longitude
                    ) ?: googleBridge
                }
                val currentQuery = binding.searchInput.text?.toString().orEmpty()
                val localMatches = allBridges.filter {
                    currentQuery.isBlank() ||
                        it.name.contains(currentQuery, ignoreCase = true) ||
                        it.village.contains(currentQuery, ignoreCase = true) ||
                        it.district.contains(currentQuery, ignoreCase = true)
                }
                visibleBridges = mergeBridges(localMatches, googleBridges)
                renderSpinner()
            }
        }
    }

    private fun loadNearbyGoogleBridges() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }

        LocationServices.getFusedLocationProviderClient(this).lastLocation
            .addOnSuccessListener { location ->
                if (location == null) return@addOnSuccessListener
                val version = ++nearbyVersion
                binding.progressBar.visibility = View.VISIBLE
                thread {
                    val nearby = runCatching {
                        GoogleBridgeSearchClient(getString(R.string.maps_api_key))
                            .nearby(location.latitude, location.longitude)
                    }.getOrDefault(emptyList())

                    runOnUiThread {
                        if (version != nearbyVersion) return@runOnUiThread
                        binding.progressBar.visibility = View.GONE
                        googleBridges = mergeBridges(googleBridges, nearby)
                        val currentQuery = binding.searchInput.text?.toString().orEmpty()
                        val localMatches = allBridges.filter {
                            currentQuery.isBlank() ||
                                it.name.contains(currentQuery, ignoreCase = true) ||
                                it.village.contains(currentQuery, ignoreCase = true) ||
                                it.district.contains(currentQuery, ignoreCase = true)
                        }
                        visibleBridges = mergeBridges(localMatches, googleBridges)
                        renderSpinner()
                    }
                }
            }
    }

    private fun mergeBridges(local: List<Bridge>, google: List<Bridge>): List<Bridge> {
        return (local + google).distinctBy { it.name.lowercase().trim() }
    }

    private fun renderSelection() {
        val bridge = selectedBridge
        if (bridge == null) {
            binding.statusChip.text = "No bridges found"
            binding.bridgeDetailsText.text = ""
            return
        }

        binding.statusChip.text = "Status: ${bridge.status.label}"
        binding.statusChip.setBackgroundResource(
            when (bridge.status) {
                BridgeStatus.SAFE -> R.drawable.bg_status_safe
                BridgeStatus.DAMAGED -> R.drawable.bg_status_danger
                BridgeStatus.HEAVY_WATER_FLOW -> R.drawable.bg_status_warning
            }
        )
        binding.bridgeDetailsText.text =
            "${bridge.name}\nVillage: ${bridge.village}\nDistrict: ${bridge.district}\nLocation: ${bridge.latitude}, ${bridge.longitude}\n${visibleBridges.size} bridge(s) available in dropdown"
    }

    private fun openMap() {
        val bridge = selectedBridge ?: return
        startActivity(bridge.putInto(Intent(this, MapActivity::class.java).putExtra(MapActivity.EXTRA_BRIDGE_ID, bridge.id)))
    }

    private fun openReport() {
        startActivity(Intent(this, ReportActivity::class.java).putExtra(ReportActivity.EXTRA_BRIDGE_ID, selectedBridge?.id))
    }

    private companion object {
        const val DEFAULT_GOOGLE_BRIDGE_QUERY = "bridges in Karnataka India"
    }
}

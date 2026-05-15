package com.gramasethu.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.google.firebase.database.ValueEventListener
import com.gramasethu.app.R
import com.gramasethu.app.data.Bridge
import com.gramasethu.app.data.BridgeRepository
import com.gramasethu.app.data.BridgeStatus
import com.gramasethu.app.data.DirectionsClient
import com.gramasethu.app.databinding.ActivityMapBinding
import kotlin.concurrent.thread

class MapActivity : AppCompatActivity(), OnMapReadyCallback {
    private lateinit var binding: ActivityMapBinding
    private val repository = BridgeRepository()
    private var listener: ValueEventListener? = null
    private var map: GoogleMap? = null
    private var selectedBridge: Bridge? = null

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) drawBridgeRoute() else drawBridgeOnly()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)
        binding.openGoogleMapsButton.setOnClickListener { openGoogleMaps(useAlternative = false) }
        binding.openAlternativeButton.setOnClickListener { openGoogleMaps(useAlternative = true) }

        listener = repository.observeBridges(
            onResult = { bridges ->
                selectedBridge = bridges.firstOrNull { it.id == intent.getStringExtra(EXTRA_BRIDGE_ID) }
                    ?: Bridge.fromIntent(intent)
                    ?: bridges.firstOrNull()
                renderPanel()
                drawBridgeRoute()
            },
            onError = { Toast.makeText(this, "Using sample bridge data: $it", Toast.LENGTH_LONG).show() }
        )
    }

    override fun onDestroy() {
        listener?.let(repository::removeBridgeListener)
        super.onDestroy()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap.apply {
            uiSettings.isZoomControlsEnabled = true
            uiSettings.isMyLocationButtonEnabled = true
        }
        drawBridgeRoute()
    }

    private fun renderPanel() {
        val bridge = selectedBridge ?: return
        binding.bridgeNameText.text = bridge.displayName
        binding.mapStatusText.text = if (bridge.status.isUnsafe) {
            "Unsafe: ${bridge.status.label}. Alternate safe route is suggested."
        } else {
            "Safe: route can be used with normal caution."
        }
        binding.mapStatusText.setBackgroundResource(
            when (bridge.status) {
                BridgeStatus.SAFE -> R.drawable.bg_status_safe
                BridgeStatus.DAMAGED -> R.drawable.bg_status_danger
                BridgeStatus.HEAVY_WATER_FLOW -> R.drawable.bg_status_warning
            }
        )
        binding.openAlternativeButton.visibility = if (bridge.status.isUnsafe) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun drawBridgeRoute() {
        val googleMap = map ?: return
        val bridge = selectedBridge ?: return

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            drawBridgeOnly()
            return
        }

        try {
            googleMap.isMyLocationEnabled = true
        } catch (_: SecurityException) {
            drawBridgeOnly()
            return
        }

        LocationServices.getFusedLocationProviderClient(this).lastLocation
            .addOnSuccessListener { location ->
                if (location == null) {
                    drawBridgeOnly()
                    return@addOnSuccessListener
                }
                val origin = LatLng(location.latitude, location.longitude)
        val destination = if (bridge.status.isUnsafe && bridge.hasAlternative) {
            LatLng(bridge.alternativeLatitude!!, bridge.alternativeLongitude!!)
        } else {
            LatLng(bridge.latitude, bridge.longitude)
        }
        val unsafeBridgePoint = LatLng(bridge.latitude, bridge.longitude)
        drawRoute(origin, destination, unsafeBridgePoint, bridge)
            }
            .addOnFailureListener { drawBridgeOnly() }
    }

    private fun drawBridgeOnly() {
        val googleMap = map ?: return
        val bridge = selectedBridge ?: return
        val bridgePoint = LatLng(bridge.latitude, bridge.longitude)

        googleMap.clear()
        googleMap.addMarker(
            MarkerOptions()
                .position(bridgePoint)
                .title(bridge.name)
                .snippet(bridge.status.label)
                .icon(BitmapDescriptorFactory.defaultMarker(markerHue(bridge.status)))
        )

        addAlternativeMarkerIfNeeded(googleMap, bridge)
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(bridgePoint, 14f))
        binding.routeInfoText.text = "Location permission or Directions API is unavailable. Showing bridge status marker."
    }

    private fun drawRoute(origin: LatLng, destination: LatLng, unsafeBridgePoint: LatLng, bridge: Bridge) {
        binding.routeInfoText.text = "Calculating route..."
        val key = getString(R.string.maps_api_key)
        val color = routeColor(bridge.status)

        thread {
            val route = runCatching { DirectionsClient(key).fetchRoute(origin, destination) }.getOrNull()
            runOnUiThread {
                val googleMap = map ?: return@runOnUiThread
                googleMap.clear()
                val routePoints = route?.points?.takeIf { it.isNotEmpty() } ?: listOf(origin, destination)
                googleMap.addPolyline(
                    PolylineOptions()
                        .addAll(routePoints)
                        .color(if (bridge.status.isUnsafe && bridge.hasAlternative) ContextCompat.getColor(this, R.color.primary) else color)
                        .width(12f)
                )
                googleMap.addMarker(MarkerOptions().position(origin).title("Your location"))
                if (bridge.status.isUnsafe) {
                    googleMap.addPolyline(
                        PolylineOptions()
                            .add(origin, unsafeBridgePoint)
                            .color(color)
                            .width(8f)
                            .geodesic(true)
                    )
                }
                googleMap.addMarker(
                    MarkerOptions()
                        .position(unsafeBridgePoint)
                        .title(bridge.name)
                        .snippet(bridge.status.label)
                        .icon(BitmapDescriptorFactory.defaultMarker(markerHue(bridge.status)))
                )
                addAlternativeMarkerIfNeeded(googleMap, bridge)
                zoomTo(routePoints + destination)

                binding.routeInfoText.text = when {
                    route != null && bridge.status.isUnsafe -> "${route.distance} • ${route.duration}. Alternative safe route shown in green. Unsafe bridge is marked ${bridge.status.label}."
                    route != null -> "${route.distance} • ${route.duration}. Route is marked safe."
                    bridge.status.isUnsafe -> "Alternative safe route shown. Unsafe bridge is marked ${bridge.status.label}."
                    else -> "Direct line shown. Add a Directions API key for road navigation."
                }
            }
        }
    }

    private fun addAlternativeMarkerIfNeeded(googleMap: GoogleMap, bridge: Bridge) {
        val altLat = bridge.alternativeLatitude
        val altLng = bridge.alternativeLongitude
        if (!bridge.status.isUnsafe || altLat == null || altLng == null) return

        googleMap.addMarker(
            MarkerOptions()
                .position(LatLng(altLat, altLng))
                .title("Suggested safe route point")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )
    }

    private fun zoomTo(points: List<LatLng>) {
        if (points.isEmpty()) return
        val bounds = LatLngBounds.builder().apply { points.forEach(::include) }.build()
        map?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 110))
    }

    private fun routeColor(status: BridgeStatus): Int {
        return ContextCompat.getColor(
            this,
            when (status) {
                BridgeStatus.SAFE -> R.color.primary
                BridgeStatus.DAMAGED -> R.color.danger
                BridgeStatus.HEAVY_WATER_FLOW -> R.color.accent
            }
        )
    }

    private fun markerHue(status: BridgeStatus): Float {
        return when (status) {
            BridgeStatus.SAFE -> BitmapDescriptorFactory.HUE_GREEN
            BridgeStatus.DAMAGED -> BitmapDescriptorFactory.HUE_RED
            BridgeStatus.HEAVY_WATER_FLOW -> BitmapDescriptorFactory.HUE_YELLOW
        }
    }

    private fun openGoogleMaps(useAlternative: Boolean) {
        val bridge = selectedBridge ?: return
        val destination = "${bridge.latitude},${bridge.longitude}"
        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1" +
                "&destination=${Uri.encode(destination)}" +
                "&travelmode=driving" +
                "&dir_action=navigate"
        )
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps")
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }

    companion object {
        const val EXTRA_BRIDGE_ID = "extra_bridge_id"
    }
}

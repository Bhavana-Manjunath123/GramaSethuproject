package com.gramasethu.app.data

import com.google.android.gms.maps.model.LatLng
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class DirectionsClient(private val apiKey: String) {
    fun fetchRoute(origin: LatLng, destination: LatLng): RouteResult? {
        if (apiKey.isBlank()) return null

        val originParam = "${origin.latitude},${origin.longitude}"
        val destinationParam = "${destination.latitude},${destination.longitude}"
        val url = URL(
            "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=${originParam.encode()}" +
                "&destination=${destinationParam.encode()}" +
                "&mode=driving" +
                "&key=${apiKey.encode()}"
        )

        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 12000
        }

        return try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val route = root.getJSONArray("routes").optJSONObject(0) ?: return null
            val leg = route.getJSONArray("legs").optJSONObject(0)
            val overview = route.getJSONObject("overview_polyline").getString("points")
            RouteResult(
                points = decodePolyline(overview),
                distance = leg?.getJSONObject("distance")?.optString("text").orEmpty(),
                duration = leg?.getJSONObject("duration")?.optString("text").orEmpty()
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun String.encode(): String = URLEncoder.encode(this, Charsets.UTF_8.name())

    private fun decodePolyline(encoded: String): List<LatLng> {
        val polyline = mutableListOf<LatLng>()
        var index = 0
        var latitude = 0
        var longitude = 0

        while (index < encoded.length) {
            var result = 0
            var shift = 0
            var b: Int
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            latitude += if ((result and 1) != 0) (result shr 1).inv() else result shr 1

            result = 0
            shift = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            longitude += if ((result and 1) != 0) (result shr 1).inv() else result shr 1

            polyline += LatLng(latitude / 1E5, longitude / 1E5)
        }

        return polyline
    }
}

data class RouteResult(
    val points: List<LatLng>,
    val distance: String,
    val duration: String
)

package com.gramasethu.app.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GoogleBridgeSearchClient(private val apiKey: String) {
    fun search(query: String): List<Bridge> {
        if (apiKey.isBlank() || query.length < 3) return emptyList()

        val searchText = if (query.contains("bridge", ignoreCase = true)) {
            query
        } else {
            "$query bridge"
        }

        val url = URL(
            "https://maps.googleapis.com/maps/api/place/textsearch/json" +
                "?query=${searchText.encode()}" +
                "&type=point_of_interest" +
                "&key=${apiKey.encode()}"
        )

        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 12000
        }

        return try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            buildList {
                for (index in 0 until minOf(results.length(), MAX_RESULTS)) {
                    val place = results.optJSONObject(index) ?: continue
                    val geometry = place.optJSONObject("geometry") ?: continue
                    val location = geometry.optJSONObject("location") ?: continue
                    val name = place.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val address = place.optString("formatted_address")
                    val parts = address.split(",").map { it.trim() }.filter { it.isNotBlank() }

                    add(
                        Bridge(
                            id = "google_${place.optString("place_id", name).hashCode()}",
                            name = name,
                            village = parts.firstOrNull().orEmpty(),
                            district = parts.drop(1).firstOrNull().orEmpty(),
                            status = BridgeStatus.SAFE,
                            latitude = location.optDouble("lat"),
                            longitude = location.optDouble("lng")
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    fun nearby(latitude: Double, longitude: Double): List<Bridge> {
        if (apiKey.isBlank()) return emptyList()

        val url = URL(
            "https://maps.googleapis.com/maps/api/place/nearbysearch/json" +
                "?location=$latitude,$longitude" +
                "&radius=50000" +
                "&keyword=${"bridge".encode()}" +
                "&key=${apiKey.encode()}"
        )

        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 12000
        }

        return try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            buildList {
                for (index in 0 until minOf(results.length(), MAX_RESULTS)) {
                    val place = results.optJSONObject(index) ?: continue
                    val geometry = place.optJSONObject("geometry") ?: continue
                    val location = geometry.optJSONObject("location") ?: continue
                    val name = place.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val vicinity = place.optString("vicinity")
                    val parts = vicinity.split(",").map { it.trim() }.filter { it.isNotBlank() }

                    add(
                        Bridge(
                            id = "google_${place.optString("place_id", name).hashCode()}",
                            name = name,
                            village = parts.firstOrNull().orEmpty(),
                            district = parts.drop(1).firstOrNull().orEmpty(),
                            status = BridgeStatus.SAFE,
                            latitude = location.optDouble("lat"),
                            longitude = location.optDouble("lng")
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun String.encode(): String = URLEncoder.encode(this, Charsets.UTF_8.name())

    private companion object {
        const val MAX_RESULTS = 20
    }
}

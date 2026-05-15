package com.gramasethu.app.data

import android.content.Intent
import com.google.firebase.database.DataSnapshot

data class Bridge(
    val id: String,
    val name: String,
    val village: String,
    val district: String,
    val status: BridgeStatus,
    val latitude: Double,
    val longitude: Double,
    val alternativeLatitude: Double? = null,
    val alternativeLongitude: Double? = null
) {
    val displayName: String
        get() = "$name, $village"

    val hasAlternative: Boolean
        get() = alternativeLatitude != null && alternativeLongitude != null

    fun putInto(intent: Intent): Intent {
        intent
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_NAME, name)
            .putExtra(EXTRA_VILLAGE, village)
            .putExtra(EXTRA_DISTRICT, district)
            .putExtra(EXTRA_STATUS, status.name)
            .putExtra(EXTRA_LATITUDE, latitude)
            .putExtra(EXTRA_LONGITUDE, longitude)
        alternativeLatitude?.let { intent.putExtra(EXTRA_ALT_LATITUDE, it) }
        alternativeLongitude?.let { intent.putExtra(EXTRA_ALT_LONGITUDE, it) }
        return intent
    }

    companion object {
        private const val EXTRA_ID = "bridge_id"
        private const val EXTRA_NAME = "bridge_name"
        private const val EXTRA_VILLAGE = "bridge_village"
        private const val EXTRA_DISTRICT = "bridge_district"
        private const val EXTRA_STATUS = "bridge_status"
        private const val EXTRA_LATITUDE = "bridge_latitude"
        private const val EXTRA_LONGITUDE = "bridge_longitude"
        private const val EXTRA_ALT_LATITUDE = "bridge_alt_latitude"
        private const val EXTRA_ALT_LONGITUDE = "bridge_alt_longitude"

        fun fromSnapshot(snapshot: DataSnapshot): Bridge? {
            val name = snapshot.child("name").getValue(String::class.java) ?: return null
            val latitude = snapshot.child("latitude").getValue(Double::class.java) ?: return null
            val longitude = snapshot.child("longitude").getValue(Double::class.java) ?: return null

            return Bridge(
                id = snapshot.key.orEmpty(),
                name = name,
                village = snapshot.child("village").getValue(String::class.java).orEmpty(),
                district = snapshot.child("district").getValue(String::class.java).orEmpty(),
                status = BridgeStatus.from(snapshot.child("status").getValue(String::class.java)),
                latitude = latitude,
                longitude = longitude,
                alternativeLatitude = snapshot.child("alternativeLatitude").getValue(Double::class.java),
                alternativeLongitude = snapshot.child("alternativeLongitude").getValue(Double::class.java)
            )
        }

        fun fromIntent(intent: Intent): Bridge? {
            val id = intent.getStringExtra(EXTRA_ID) ?: return null
            val name = intent.getStringExtra(EXTRA_NAME) ?: return null
            if (!intent.hasExtra(EXTRA_LATITUDE) || !intent.hasExtra(EXTRA_LONGITUDE)) return null

            return Bridge(
                id = id,
                name = name,
                village = intent.getStringExtra(EXTRA_VILLAGE).orEmpty(),
                district = intent.getStringExtra(EXTRA_DISTRICT).orEmpty(),
                status = runCatching {
                    BridgeStatus.valueOf(intent.getStringExtra(EXTRA_STATUS).orEmpty())
                }.getOrDefault(BridgeStatus.SAFE),
                latitude = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0),
                longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0),
                alternativeLatitude = intent.takeIf { it.hasExtra(EXTRA_ALT_LATITUDE) }
                    ?.getDoubleExtra(EXTRA_ALT_LATITUDE, 0.0),
                alternativeLongitude = intent.takeIf { it.hasExtra(EXTRA_ALT_LONGITUDE) }
                    ?.getDoubleExtra(EXTRA_ALT_LONGITUDE, 0.0)
            )
        }
    }
}

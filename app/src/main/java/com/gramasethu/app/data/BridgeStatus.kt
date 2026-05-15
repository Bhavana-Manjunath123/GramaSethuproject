package com.gramasethu.app.data

enum class BridgeStatus(val label: String) {
    SAFE("Safe"),
    DAMAGED("Damaged"),
    HEAVY_WATER_FLOW("Heavy Water Flow");

    val isUnsafe: Boolean
        get() = this != SAFE

    companion object {
        fun from(value: String?): BridgeStatus {
            return when (value?.trim()?.lowercase()) {
                "damaged" -> DAMAGED
                "heavy water flow", "heavy_water_flow", "flooded", "water overflow" -> HEAVY_WATER_FLOW
                else -> SAFE
            }
        }
    }
}

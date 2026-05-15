package com.gramasethu.app.data

data class Report(
    val bridgeId: String,
    val bridgeName: String,
    val issue: String,
    val imageUrl: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val userId: String?
)

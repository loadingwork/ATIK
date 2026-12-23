package com.kelompok7.atik.eo

import org.json.JSONObject

internal data class EoGeoPoint(
    val latitude: Double,
    val longitude: Double
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Latitude tidak valid."
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Longitude tidak valid."
        }
    }
}

internal fun putOperationalCoordinates(
    payload: JSONObject,
    point: EoGeoPoint?
) {
    payload.put("latitude", point?.latitude ?: JSONObject.NULL)
    payload.put("longitude", point?.longitude ?: JSONObject.NULL)
}

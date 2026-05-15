# Grama Sethu

Grama Sethu is a Kotlin Android app for smart bridge monitoring and safe navigation.
It includes Firebase email authentication, realtime bridge status, Google Maps route display,
alternate-route warnings for unsafe bridges, quick photo reports, and Firebase Cloud Messaging hooks.

## Setup

1. Open this folder in Android Studio.
2. Add your Google Maps API key in `gradle.properties`:
   `GOOGLE_MAPS_API_KEY=your_key_here`
   Enable Maps SDK for Android, Directions API, and Places API for this key.
3. Replace the Firebase placeholder values in `app/src/main/res/values/firebase_config.xml`.
   You can also add the official `google-services.json` later if you choose to apply the Google Services Gradle plugin.
4. Enable these Firebase products in your Firebase project:
   Authentication, Realtime Database, Storage, and Cloud Messaging.
5. Run the `app` configuration on an Android device or emulator.

## Firebase Realtime Database Shape

```json
{
  "bridges": {
    "bridge_001": {
      "name": "Old River Bridge",
      "village": "Kaveri Nagar",
      "district": "Mandya",
      "status": "Safe",
      "latitude": 12.5211,
      "longitude": 76.8950,
      "alternativeLatitude": 12.5265,
      "alternativeLongitude": 76.9044
    }
  },
  "reports": {
    "generated_id": {
      "bridgeId": "bridge_001",
      "bridgeName": "Old River Bridge",
      "issue": "Heavy water flow",
      "imageUrl": "https://...",
      "latitude": 12.5211,
      "longitude": 76.8950,
      "timestamp": 1778740000000,
      "userId": "firebase_uid"
    }
  }
}
```

## Notes

- Route color is green for safe, red for damaged, and yellow for heavy water flow.
- Unsafe bridge statuses show an alternate safe point when one is available.
- The Directions API and Google Places bridge search are implemented directly in Kotlin and use the same API key configured for Maps.
- Google Maps provides bridge names and coordinates. Safety status must come from Firebase/admin data because Google Maps does not provide live bridge condition data.

# SMART TAILOR

Native Android application project for offline tailoring-shop management.

## Stack
- Kotlin, Jetpack Compose, Material 3
- Room database
- Android Gradle Plugin 8.7.3
- Minimum Android 8.0 (API 26)

## Build APK
Open this repository in Android Studio (JDK 17), sync Gradle, then run:
`gradle :app:assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

A GitHub Actions workflow builds a debug APK on every push to main. Download it from the workflow run's Artifacts section.

## Current implementation status
This is the first working foundation, not the complete SMART TAILOR specification. Implemented: native app shell, offline Room persistence for customer records, add/search/delete customers, customer count dashboard, and initial English/Urdu labels.

Not yet implemented: full Urdu translation/RTL and saved language preference; measurements; orders and order items; payments/refunds; PDF receipts; delivery calendar and notifications; inventory; expenses; reports; backup/restore; PIN/biometric security; release signing; and emulator QA. Do not rely on this initial version as the complete business-management system.


## Firebase Google sign-in and cloud backup setup

The Android client now includes Google sign-in and owner-UID-scoped cloud backup/restore controls. After Google sign-in and Firebase Storage setup, record changes trigger an owner-scoped cloud backup automatically. Manual backup and restore buttons are also available under **More**.

1. In Firebase Console → Project settings → Your apps → Android app, add this debug SHA-1:
   `12:4A:15:32:39:A4:C5:DB:6F:D8:50:4C:E4:09:64:6C:F6:0A:EC:13`
2. Enable Google in Authentication → Sign-in method.
3. Download the refreshed `google-services.json` after adding the fingerprint and replace `app/google-services.json` in this repository. It must contain the web OAuth client (client type 3) used for ID-token sign-in.
4. In Firebase Console → Storage, create/enable the default bucket.
5. Deploy the included Storage rules from the repository root with Firebase CLI: `firebase deploy --only storage`. The rules restrict each signed-in account to its own `owners/{uid}/smart-tailor-backup.json` file.
6. Build and install the debug APK. Sign in from More, then tap **Back up to Google Cloud**. On a new install, sign in with the same Google account and tap **Restore from Google Cloud**.

Important:
- The debug SHA-1 above is for this GitHub Actions debug build. A separately signed release APK has a different SHA-1 and needs its own fingerprint added in Firebase.
- Cloud restore replaces the local app records after validating customer/order references. Keep an additional local JSON export before restoring.
- Cloud backup uploads after record changes while signed in; if offline or Firebase is not configured, records remain on the phone and the status message reports the cloud failure. It is not a continuously running background sync service.
- Biometric/PIN lock, delivery notifications, full Urdu localization, and complete real-device QA are still not implemented.
- Never commit private service-account keys, passwords, or real customer records.

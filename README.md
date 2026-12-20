# FantOne – app Android

Wrapper Android (Trusted Web Activity) del sito https://fantone.base44.app. Non contiene dati né logica: apre il sito, quindi non serve aggiornarla quando cambia l'app.

- Codice: `android/`
- Build: Actions → **Build APK** → Run workflow (oppure tag `apk-*`). Pubblica `fantone.apk` nelle Releases.
- Secret richiesti: `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`.
- Download diretto: https://github.com/Signorken/fantone-app/releases/latest/download/fantone.apk

## Tipo di app
App nativa Android con WebView sul sito + notifiche push native (Firebase Cloud Messaging).
Per attivare le notifiche: secret `GOOGLE_SERVICES_JSON_B64` (google-services.json in base64) in questo repo e segreto `FCM_SERVICE_ACCOUNT` (JSON account di servizio) nelle impostazioni dell'app Base44.

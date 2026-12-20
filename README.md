# FantOne – app Android

Wrapper Android (Trusted Web Activity) del sito https://fantone.base44.app. Non contiene dati né logica: apre il sito, quindi non serve aggiornarla quando cambia l'app.

- Codice: `android/`
- Build: Actions → **Build APK** → Run workflow (oppure tag `apk-*`). Pubblica `fantone.apk` nelle Releases.
- Secret richiesti: `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`.
- Download diretto: https://github.com/Signorken/fantone-app/releases/latest/download/fantone.apk

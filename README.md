# NitterDroid

App Android (Jetpack Compose) per onboarding su X tramite WebView, alias email di verifica e tunnel **WireGuard** opzionale se incorporato in build. Pensata anche per distribuzione **F-Droid**: nessun Firebase/Google Mobile Services nell’app; il link di verifica arriva tramite **polling** periodico (WorkManager) verso il verification-server.

---

## Requisiti di sviluppo

- **JDK 17**
- **Android SDK** (Android Studio o solo command-line tools); `compileSdk` / `targetSdk` 35, `minSdk` 26
- Gradle wrapper incluso nel repo (`./gradlew`)

---

## Build

Dalla root del progetto:

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

APK in `app/build/outputs/apk/`.

Su **Windows**, se è presente il submodule `wireguard-android/`, la build usa di default l’**AAR WireGuard da Maven** (il tunnel nativo dal sorgente richiede host Unix / NDK). Su Linux/macOS può essere incluso `:wireguard-tunnel` dal submodule. Dettagli: `settings.gradle.kts` e proprietà `nitterdroid.wireguard.useLocalSubmodule` in `gradle.properties`.

---

## URL del verification-server (mailbox)

L’utente finale **non** inserisce l’URL a mano nell’app. L’APK deve poter risolvere un URL **HTTPS** in produzione (o HTTP solo in sviluppo, vedi sotto).

### Ordine di risoluzione (Gradle → app)

1. Variabile d’ambiente **`VERIFICATION_MAILBOX_API_BASE`** (consigliata in CI)
2. Stessa chiave in **`local.properties`** (file locale, non in git)
3. Proprietà opzionale **`VERIFICATION_MAILBOX_API_BASE`** in `gradle.properties`
4. Se Gradle resta vuoto: stringa **`default_verification_mailbox_api_base_url`** in `app/src/main/res/values/config.xml`

Il valore letto da Gradle finisce in **`BuildConfig.DEFAULT_VERIFICATION_MAILBOX_API_BASE`**. Se è vuoto, il codice usa il fallback da `config.xml`.

**Prima di pubblicare** (F-Droid o store): imposta in CI la variabile d’ambiente oppure aggiorna `config.xml` con il dominio HTTPS reale del tuo verification-server (nessuno slash finale).

### CI / segreti (es. GitHub Actions)

Imposta `VERIFICATION_MAILBOX_API_BASE` nel job prima di Gradle:

```yaml
env:
  VERIFICATION_MAILBOX_API_BASE: ${{ secrets.VERIFICATION_MAILBOX_API_BASE }}
```

Non committare URL o credenziali segrete nel repository.

### Sviluppo locale

- **Emulatore** con server Node sulla macchina host: in `local.properties`  
  `VERIFICATION_MAILBOX_API_BASE=http://10.0.2.2:8787`  
  (porta di default del server: `8787`, configurabile con `PORT` sul server).
- **Telefono fisico**: stesso Wi‑Fi del PC — in build **debug** con impostazioni avanzate attive, l’app può usare la **discovery UDP** (vedi `verification-server/README.md`). In alternativa, imposta l’URL del PC in `local.properties` (IPv4 LAN + porta).
- **Release**: niente discovery verso LAN; serve URL **HTTPS** (CI o `config.xml`).

API HTTP attesa dall’app: `app/src/main/java/.../onboarding/VerificationMailboxApi.kt`. Backend di riferimento: cartella **`verification-server/`**.

---

## WireGuard incorporato

A build time il task `embedWireGuardConfig` genera `assets/wireguard_embedded.conf` a partire da (in ordine):

1. Variabile d’ambiente **`WIREGUARD_EMBEDDED_CONFIG_FILE`** (path assoluto al file `.conf`)
2. Variabile **`WIREGUARD_EMBEDDED_CONFIG`** (testo inline; scomodo su Windows per config lunghe)
3. File **`wireguard.embedded.conf`** nella root del repo (tipicamente solo in locale, gitignored)
4. Chiave **`wireguard.embedded.config`** in `local.properties` (path al file)

**Non committare** chiavi private. Esempio: `wireguard.embedded.conf.example`.

Se il file incorporato è vuoto, l’onboarding può proseguire senza tunnel WireGuard (comportamento previsto dall’app).

---

## Rete, HTTPS e notifiche

- Manifest: **`usesCleartextTraffic="false"`**; configurazione in `app/src/main/res/xml/network_security_config.xml`: cleartext consentito solo per host locali/emulatore (`10.0.2.2`, `localhost`, …) e, in build **debug**, override per HTTP su LAN durante lo sviluppo.
- L’app **non** usa Firebase Cloud Messaging: registrazione push lato server (es. endpoint `fcm-token` nel verification-server) è opzionale per altri client; questa build si affida al **poll** WorkManager.

---

## Build debug vs release

- **`SHOW_ADVANCED_SETTINGS`**: `true` in **debug**, `false` in **release** (`app/build.gradle.kts`). In release sono nascosti molti controlli “da sviluppatore” (URL manuali avanzati, sezioni WireGuard/server in UI dove applicabile).
- **Discovery UDP** sulla LAN: solo quando `SHOW_ADVANCED_SETTINGS` è true (tipicamente debug).

---

## Struttura del repository

| Percorso | Contenuto |
|----------|-----------|
| `app/` | Modulo Android principale |
| `verification-server/` | Server Node (API mailbox, webhook posta, discovery UDP) |
| `wireguard-android/` | Submodule opzionale per compilare il tunnel da sorgente |
| `local.properties.example` | Esempio di override locali |
| `gradle.properties` | JVM, note su URL mailbox e WireGuard |

---

## Verification server (backend)

Istruzioni di avvio, variabili d’ambiente, Docker e test: **[verification-server/README.md](verification-server/README.md)**.

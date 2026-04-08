# Verification server (mailbox alias per NitterDroid)

HTTP API attesa dall’app ([`VerificationMailboxApi.kt`](../app/src/main/java/dev/privater/nitterdroid/onboarding/VerificationMailboxApi.kt)). L’URL base **non** è digitato dall’utente finale: in **release** arriva da CI o da `config.xml` (HTTPS); in **debug** si può usare `local.properties`, oppure — con impostazioni avanzate attive — **discovery UDP** sulla stessa Wi‑Fi (questo server risponde con l’URL `http://<IP-LAN>:PORT`). Panoramica: [README.md](../README.md).

## Endpoint

| Metodo | Path | Note |
|--------|------|------|
| `POST` | `/v1/mailboxes` | Body JSON `{"localPart":"mario82"}`. Risposta `{"id","email","secret"}`. `409` se il nome è già usato. |
| `GET` | `/v1/mailboxes/:id/pending` | Header `X-Mailbox-Secret`. `204` se nessun link; altrimenti `200` + `{"verifyUrl":"https://…"}`. |
| `POST` | `/v1/mailboxes/:id/fcm-token` | Header `X-Mailbox-Secret`, body `{"token":"<FCM>"}`. Opzionale (server); l’app F-Droid non lo usa. |
| `POST` | `/v1/mailboxes/:id/inject` | Test: body grezzo o `{"body":"…testo email…"}`; estrae link x.com/twitter.com e aggiorna `pending`. |
| `POST` | `/v1/inbound/mailgun` | Webhook Mailgun (`recipient`, `stripped-text` / `body-plain`). |

## Avvio locale

```bash
cd verification-server
npm install
set MAIL_DOMAIN=verify.localhost
set PORT=8787
npm start
```

- **Emulatore:** in `local.properties` imposta `VERIFICATION_MAILBOX_API_BASE=http://10.0.2.2:8787`.
- **Telefono fisico (stesso Wi‑Fi del PC), build debug:** con impostazioni avanzate, l’app può inviare broadcast UDP; il server risponde con `http://<IP-LAN-del-PC>:PORT` (discovery UDP default **8788**, variabile `DISCOVERY_UDP_PORT`). Su Windows Firewall consenti **UDP 8788** in ingresso (rete privata) se la ricerca fallisce.
- **Manuale (fallback):** `VERIFICATION_MAILBOX_API_BASE` in `local.properties` o in CI (vedi [README.md](../README.md)).
- **Produzione:** URL HTTPS e variabile d’ambiente in CI.

## Variabili d’ambiente

| Variabile | Descrizione |
|-----------|-------------|
| `PORT` | Porta HTTP (default `8787`). |
| `DISCOVERY_UDP_PORT` | Porta UDP per risposta broadcast discovery (default `8788`). |
| `MAIL_DOMAIN` | Dominio degli alias (`nome@MAIL_DOMAIN`). Deve avere **MX** che inoltra a Mailgun/simile in produzione. |
| `GOOGLE_APPLICATION_CREDENTIALS` | Path al JSON service account Firebase: abilita push FCM quando arriva il link (opzionale). |

## Posta in ingresso (produzione)

1. DNS **MX** sul dominio `MAIL_DOMAIN` → provider (Mailgun, SendGrid Inbound, ecc.).
2. Configura il webhook verso `https://<tuo-host>/v1/inbound/mailgun` (adatta il parser se usi un provider diverso).
3. Il server estrae il primo URL `https://x.com/...` o `https://twitter.com/...` dal corpo e lo espone via `GET .../pending` e opzionalmente FCM.

## Docker (opzionale)

```bash
docker build -t nitterdroid-verify .
docker run -e MAIL_DOMAIN=verify.example.com -e PORT=8787 -p 8787:8787 nitterdroid-verify
```

## Test senza email

1. Crea mailbox dall’app (o `curl` `POST /v1/mailboxes`).
2. `curl -X POST http://localhost:8787/v1/mailboxes/<id>/inject -H "X-Mailbox-Secret: <secret>" -H "Content-Type: application/json" -d "{\"body\":\"confirm https://x.com/i/flow/...\"}"`
3. L’app riceve il link via poll (build F-Droid); FCM resta opzionale lato server per altri client.

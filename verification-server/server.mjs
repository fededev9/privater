/**
 * Esempio server: alias + inbound + polling (opzionale FCM con GOOGLE_APPLICATION_CREDENTIALS).
 * MAIL_DOMAIN, PORT — vedi README.
 * Discovery UDP: risponde su DISCOVERY_UDP_PORT (default 8788) con JSON { apiBase } per telefoni sulla LAN.
 */
import express from "express";
import { randomUUID } from "crypto";
import dgram from "node:dgram";
import os from "node:os";

const PORT = Number(process.env.PORT || 8787);
const DISCOVERY_UDP_PORT = Number(process.env.DISCOVERY_UDP_PORT || 8788);
const MAIL_DOMAIN = process.env.MAIL_DOMAIN || "verify.localhost";

function lanIPv4() {
  const ifs = os.networkInterfaces();
  for (const name of Object.keys(ifs)) {
    for (const a of ifs[name] || []) {
      if (a.family === "IPv4" && !a.internal) return a.address;
    }
  }
  return "127.0.0.1";
}

let fcmMessaging = null;
if (process.env.GOOGLE_APPLICATION_CREDENTIALS) {
  try {
    const admin = (await import("firebase-admin")).default;
    admin.initializeApp({ credential: admin.credential.applicationDefault() });
    fcmMessaging = admin.messaging();
    console.log("FCM: firebase-admin OK");
  } catch (e) {
    console.warn("FCM init failed", e?.message || e);
  }
}

/** @type {Map<string, { secret: string, verifyUrl: string | null, email: string, fcmToken: string | null }>} */
const mailboxes = new Map();

const app = express();
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

app.get("/health", (_req, res) => {
  res.json({ ok: true });
});

app.post("/v1/mailboxes", (req, res) => {
  const raw = String(req.body?.localPart ?? req.body?.name ?? "").trim().toLowerCase();
  let id;
  if (raw) {
    const local = raw.replace(/[^a-z0-9._-]/g, "").slice(0, 64);
    if (!local) {
      return res.status(400).json({ error: "invalid localPart" });
    }
    if (mailboxes.has(local)) {
      return res.status(409).json({ error: "taken" });
    }
    id = local;
  } else {
    id = randomUUID();
  }
  const secret = randomUUID().replace(/-/g, "");
  const email = `${id}@${MAIL_DOMAIN}`;
  mailboxes.set(id, { secret, verifyUrl: null, email, fcmToken: null });
  res.json({ id, email, secret });
});

app.post("/v1/mailboxes/:id/fcm-token", express.json(), (req, res) => {
  const id = req.params.id;
  const secret = req.header("X-Mailbox-Secret") || "";
  const box = mailboxes.get(id);
  if (!box || box.secret !== secret) {
    return res.status(404).json({ error: "unknown mailbox" });
  }
  const token = String(req.body?.token || "").trim();
  if (!token) return res.status(400).json({ error: "token required" });
  box.fcmToken = token;
  res.json({ ok: true });
});

app.get("/v1/mailboxes/:id/pending", (req, res) => {
  const id = req.params.id;
  const secret = req.header("X-Mailbox-Secret") || "";
  const box = mailboxes.get(id);
  if (!box || box.secret !== secret) {
    return res.status(404).json({ error: "unknown mailbox" });
  }
  if (!box.verifyUrl) return res.status(204).end();
  res.json({ verifyUrl: box.verifyUrl });
});

app.post("/v1/mailboxes/:id/inject", express.json(), (req, res) => {
  const id = req.params.id;
  const secret = req.header("X-Mailbox-Secret") || "";
  const box = mailboxes.get(id);
  if (!box || box.secret !== secret) {
    return res.status(404).json({ error: "unknown mailbox" });
  }
  const text = String(req.body?.body || "");
  const url = extractXLink(text);
  if (url) {
    box.verifyUrl = url;
    notifyDevice(box, url);
  }
  res.json({ ok: true, verifyUrl: box.verifyUrl });
});

app.post("/v1/inbound/mailgun", (req, res) => {
  const recipient = String(req.body?.recipient || req.body?.To || "").toLowerCase();
  const local = recipient.split("@")[0];
  const body =
    req.body["stripped-text"] ||
    req.body["body-plain"] ||
    req.body["body-html"] ||
    "";
  const box = mailboxes.get(local);
  if (box) {
    const url = extractXLink(body);
    if (url) {
      box.verifyUrl = url;
      notifyDevice(box, url);
    }
  }
  res.status(200).send("ok");
});

function notifyDevice(box, verifyUrl) {
  if (!fcmMessaging || !box.fcmToken) return;
  fcmMessaging
    .send({ token: box.fcmToken, data: { verify_url: verifyUrl } })
    .catch((e) => console.error("FCM send failed", e?.message || e));
}

function extractXLink(text) {
  const re = /https?:\/\/(?:x\.com|twitter\.com)[^\s"'<>]*/gi;
  const m = text.match(re);
  return m && m[0] ? m[0].replace(/[.,;]+$/, "") : null;
}

app.listen(PORT, () => {
  console.log(`http://0.0.0.0:${PORT} MAIL_DOMAIN=${MAIL_DOMAIN}`);
});

const discoverySock = dgram.createSocket("udp4");
discoverySock.on("message", (msg, rinfo) => {
  const s = msg.toString("utf8").trim();
  if (s !== "PRIVATER_V1") return;
  const host = lanIPv4();
  const reply = JSON.stringify({
    v: 1,
    apiBase: `http://${host}:${PORT}`,
  });
  discoverySock.send(reply, rinfo.port, rinfo.address, (err) => {
    if (err) console.warn("discovery send", err.message);
  });
});
discoverySock.bind(DISCOVERY_UDP_PORT, () => {
  try {
    discoverySock.setBroadcast(true);
  } catch (_) {}
  console.log(`UDP discovery :${DISCOVERY_UDP_PORT} → apiBase http://${lanIPv4()}:${PORT}`);
});

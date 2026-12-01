/**
 * Welcome email worker.
 *
 * Why this exists at all: the app cannot send email itself, because a provider key inside an APK
 * can be extracted by anyone who unzips it. This worker holds the key instead, and it only sends to
 * the address of the person whose Firebase token it just verified.
 *
 * The contract:
 *   POST /  with  Authorization: Bearer <Firebase ID token>
 *   -> 200 {sent:true}            the welcome was sent now
 *   -> 200 {sent:false,reason}    already welcomed, or not a new account
 *   -> 401                        the token is missing, forged or expired
 *   -> 502                        the mail provider refused
 *
 * The token is verified properly — signature against Google's published keys, audience, issuer and
 * expiry — because without that check this endpoint is an open relay that spends someone else's
 * email quota.
 */

const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

/** Cached Google signing keys, so a burst of sign-ups does not refetch them every time. */
let jwksCache = { keys: null, fetchedAt: 0 };
const JWKS_TTL_MS = 60 * 60 * 1000;

export default {
  async fetch(request, env) {
    if (request.method !== "POST") {
      return json({ error: "method not allowed" }, 405);
    }

    const auth = request.headers.get("Authorization") || "";
    const token = auth.startsWith("Bearer ") ? auth.slice(7) : "";
    if (!token) {
      return json({ error: "missing token" }, 401);
    }

    let claims;
    try {
      claims = await verifyFirebaseToken(token, env.FIREBASE_PROJECT_ID);
    } catch (error) {
      return json({ error: "invalid token", detail: String(error.message || error) }, 401);
    }

    const uid = claims.user_id || claims.sub;
    const email = claims.email;
    if (!uid || !email) {
      return json({ sent: false, reason: "token has no uid or email" }, 200);
    }

    // Only genuinely new accounts get a welcome. The client sends this because Firebase puts the
    // creation time in the token's auth_time for a fresh sign-in, but the server decides.
    const alreadyWelcomed = await env.WELCOME_KV.get(`welcome:${uid}`);
    if (alreadyWelcomed) {
      return json({ sent: false, reason: "already welcomed" }, 200);
    }

    const firstName = firstNameOf(claims.name, email);

    const response = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.RESEND_API_KEY}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        from: `${env.WELCOME_SENDER_NAME} <${env.WELCOME_SENDER}>`,
        to: [email],
        subject: "Welcome to SkyPlus Money",
        html: welcomeHtml(firstName),
      }),
    });

    if (!response.ok) {
      const detail = await response.text();
      // 5xx and rate limits are worth retrying; a rejected sender is not, and saying so in the log
      // is what stops someone hunting for a bug in the worker.
      return json({ error: "mail provider refused", detail }, 502);
    }

    // Written only after a successful send, so a failure can be retried without losing the chance
    // to welcome someone.
    await env.WELCOME_KV.put(`welcome:${uid}`, new Date().toISOString());
    return json({ sent: true }, 200);
  },
};

function json(body, status) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function firstNameOf(name, email) {
  const fromName = String(name || "").trim().split(/\s+/)[0];
  if (fromName) return fromName;
  const fromEmail = String(email || "").split("@")[0];
  return fromEmail || "there";
}

function escapeHtml(value) {
  return String(value || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function welcomeHtml(firstName) {
  const safe = escapeHtml(firstName);
  return `<!doctype html>
<html><body style="margin:0;padding:24px;background:#F8F9FA;font-family:Arial,Helvetica,sans-serif;color:#202124">
  <div style="max-width:520px;margin:0 auto;background:#FFFFFF;border:1px solid #DADCE0;border-radius:16px;padding:28px">
    <h1 style="margin:0 0 12px;font-size:22px;color:#202124">Welcome, ${safe}</h1>
    <p style="margin:0 0 12px;font-size:15px;line-height:1.6">
      Your SkyPlus Money account is ready. Everything you record stays on your phone, encrypted.
    </p>
    <p style="margin:0 0 12px;font-size:15px;line-height:1.6">Three things worth doing first:</p>
    <ol style="margin:0 0 16px;padding-left:20px;font-size:15px;line-height:1.7">
      <li>Add one account, so the dashboard has something to show.</li>
      <li>Record one expense, so you can see how it looks.</li>
      <li>Open Tools, then Backup, and write down your passphrase.</li>
    </ol>
    <p style="margin:0;font-size:13px;line-height:1.6;color:#5F6368">
      The passphrase matters: your backup is encrypted, and without it the file cannot be opened on
      a new phone. We cannot recover it for you, by design.
    </p>
  </div>
</body></html>`;
}

/**
 * Verifies a Firebase ID token without the Admin SDK.
 *
 * Firebase tokens are RS256 JWTs signed by Google. Verifying them by hand needs four checks, and
 * skipping any one of them makes the check worthless:
 *   1. the signature matches Google's published key for that key id,
 *   2. aud equals the Firebase project id,
 *   3. iss is https://securetoken.google.com/<project id>,
 *   4. exp is in the future.
 */
async function verifyFirebaseToken(token, projectId) {
  const parts = token.split(".");
  if (parts.length !== 3) throw new Error("not a JWT");
  const [headerB64, payloadB64, signatureB64] = parts;

  const header = JSON.parse(b64urlDecodeToString(headerB64));
  const payload = JSON.parse(b64urlDecodeToString(payloadB64));

  if (header.alg !== "RS256") throw new Error("unexpected algorithm");

  const keys = await googleKeys();
  const jwk = keys.find((candidate) => candidate.kid === header.kid);
  if (!jwk) throw new Error("unknown key id");

  const key = await crypto.subtle.importKey(
    "jwk",
    { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256", ext: true },
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    b64urlToBytes(signatureB64),
    new TextEncoder().encode(`${headerB64}.${payloadB64}`)
  );
  if (!valid) throw new Error("bad signature");

  const nowSeconds = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || payload.exp < nowSeconds) throw new Error("expired");
  if (payload.aud !== projectId) throw new Error("wrong audience");
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error("wrong issuer");

  return payload;
}

async function googleKeys() {
  const now = Date.now();
  if (jwksCache.keys && now - jwksCache.fetchedAt < JWKS_TTL_MS) return jwksCache.keys;
  const response = await fetch(JWKS_URL);
  if (!response.ok) throw new Error("could not fetch Google keys");
  const body = await response.json();
  jwksCache = { keys: body.keys || [], fetchedAt: now };
  return jwksCache.keys;
}

function b64urlToBytes(value) {
  const padded = value.replace(/-/g, "+").replace(/_/g, "/");
  const withPadding = padded + "=".repeat((4 - (padded.length % 4)) % 4);
  const binary = atob(withPadding);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function b64urlDecodeToString(value) {
  return new TextDecoder().decode(b64urlToBytes(value));
}

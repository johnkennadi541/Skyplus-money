# SkyPlus Money — welcome email worker

One job: send a welcome email, once, to the person who just created an account.

Runs on **Cloudflare Workers** (free: 100,000 requests a day) and sends through **Resend**
(free: 3,000 emails a month). No card, no Google billing, no server to maintain.

## Why a worker at all

The app cannot send email. A provider key inside an APK can be extracted by anyone who unzips it,
and then used to send mail in your name. The key lives here instead, and this worker only sends to
the address of the person whose Firebase token it just verified.

## What it does, precisely

```
POST /
Authorization: Bearer <Firebase ID token>
```

1. Verifies the token properly — signature against Google's published keys, `aud`, `iss`, `exp`.
   Skipping any one of those makes the endpoint an open relay.
2. Reads the uid and email **from the verified token**, never from the request body. That is the
   whole security model: the caller cannot choose who receives the email.
3. Checks a KV key `welcome:<uid>`; if it exists, the person was already welcomed.
4. Sends through Resend, and writes the KV key only after a successful send.

## Setup, once

1. **Resend account** — resend.com, free, no card. Verify your sending domain, or verify a single
   address for testing. Copy the API key.
2. **Cloudflare account** — free, no card. `npm i -g wrangler` then `wrangler login`.
3. **Create the KV namespace:**
   ```
   wrangler kv namespace create WELCOME_KV
   ```
   Put the id into `wrangler.toml`.
4. **Set the project id** in `wrangler.toml` → `FIREBASE_PROJECT_ID`. It must match the Firebase
   project the app signs users into, or every token is rejected with "wrong audience".
5. **Set the sender** → `WELCOME_SENDER`, and it must be an address Resend has verified.
6. **Store the Resend key as a secret:**
   ```
   wrangler secret put RESEND_API_KEY
   ```
7. **Deploy:**
   ```
   wrangler deploy
   ```

## Test

```
curl -X POST https://skyplus-welcome-email.<your-subdomain>.workers.dev \
  -H "Authorization: Bearer <a real Firebase ID token>"
```

`{"sent":true}` means it went. A second call with the same token returns
`{"sent":false,"reason":"already welcomed"}` — which is the behaviour that stops a reinstall from
producing a second welcome.

## Costs

| | Free allowance | What that means |
|---|---|---|
| Cloudflare Workers | 100,000 requests/day | About 100,000 sign-ups a day |
| Resend | 3,000 emails/month | About 100 sign-ups a day |

Both are far beyond a new app, and neither needs a card.

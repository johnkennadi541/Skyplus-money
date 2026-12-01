# SkyPlus Money — Cloud Functions

One function today: **`sendWelcomeEmail`**.

It fires when Firebase Authentication creates a user and sends a welcome email through SendGrid.

## Why here and not in the app

An email needs a provider key. A key inside an APK can be extracted by anyone who unzips it, and
then used to send mail in the founder's name. The key lives in this function's environment and never
reaches a device.

It uses the **Authentication trigger**, not a Firestore trigger, because the app has no Firestore.
That also removes the duplicate question: a user is created exactly once, so there is no "already
welcomed" state to keep.

## What you must do once, in the console

1. **Blaze plan.** Cloud Functions require it. At this volume the cost is effectively zero.
2. **SendGrid account and API key.** The free tier is 100 emails a day, which is far more than a
   new app needs. Verify a sender address in SendGrid — the `from` address in `index.js` must be one
   SendGrid has verified, or every send is rejected.
3. **Store the key as a secret**, never in the repository:
   ```
   firebase functions:secrets:set SENDGRID_API_KEY
   ```
   It is read from `process.env` at runtime and never logged.
4. **Set the sender**, if it is not `welcome@skyplus.app`:
   ```
   firebase functions:config:set welcome.sender="you@yourdomain.com"
   ```
   or change `SENDER` in `index.js`.

## Deploy

```
firebase deploy --only functions
```

## Test without sending a real email

Create a user in Firebase Authentication → Users → Add user. The function fires on creation, and the
log line `welcome: sent` or `welcome: send failed` tells you which happened.

## What it does not do

It does not write anything to the database, does not store the email, and does not run on sign-in —
only on creation. A returning user, or someone who reinstalls, is never welcomed twice.

/**
 * Server-side triggers for SkyPlus Money.
 *
 * The app sends nothing from the phone on purpose: an email needs a provider key, and a key inside
 * an APK lets anyone who unzips it send mail in the founder's name. So the welcome email is sent
 * here, where the key lives in the function's environment and never reaches a device.
 *
 * One trigger, one job: when Firebase Authentication creates a user, send one welcome email.
 *
 * This uses the Authentication trigger, not a Firestore trigger, because the app has no Firestore
 * at all. It also removes the duplicate question entirely: a user is created exactly once, so there
 * is no "have I already welcomed this person" state to keep, and nothing to get wrong on a retry.
 */
const functions = require("firebase-functions/v1");
const sgMail = require("@sendgrid/mail");

const SENDER = process.env.WELCOME_SENDER || "welcome@skyplus.app";
const SENDER_NAME = "SkyPlus Money";

/** Escapes the little HTML we interpolate, so a name containing < > cannot break the email. */
function escapeHtml(value) {
  return String(value || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function firstNameOf(displayName, email) {
  const fromName = (displayName || "").trim().split(/\s+/)[0];
  if (fromName) return fromName;
  const fromEmail = (email || "").split("@")[0];
  return fromEmail || "there";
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

exports.sendWelcomeEmail = functions
  .region("asia-south1")
  .runWith({ secrets: ["SENDGRID_API_KEY"] })
  .auth.user()
  .onCreate(async (user) => {
    const email = user.email;
    if (!email) {
      // A provider can create a user without an email; there is nowhere to send a welcome to.
      functions.logger.info("welcome: no email on the new user, skipping", { uid: user.uid });
      return;
    }

    sgMail.setApiKey(process.env.SENDGRID_API_KEY);
    const firstName = firstNameOf(user.displayName, email);

    try {
      await sgMail.send({
        to: email,
        from: { email: SENDER, name: SENDER_NAME },
        subject: "Welcome to SkyPlus Money",
        html: welcomeHtml(firstName),
      });
      functions.logger.info("welcome: sent", { uid: user.uid });
    } catch (error) {
      // Throwing asks Cloud Functions to retry, which is right for a transient provider failure.
      // A duplicate is possible on retry, and that is the lesser evil compared with a user who
      // never hears from the app at all.
      functions.logger.error("welcome: send failed", { uid: user.uid, message: error.message });
      throw error;
    }
  });

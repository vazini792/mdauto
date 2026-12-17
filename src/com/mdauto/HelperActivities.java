package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DeviceAdminReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.MediaStore;
import android.app.KeyguardManager;
import android.speech.RecognizerIntent;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.webkit.JavascriptInterface;
import java.util.ArrayList;
import android.widget.EditText;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Small helper activities: OK/Cancel dialog, camera capture, NFC tag,
 *  plus the device-admin receiver used as a lock-screen fallback.
 *  Original MDAuto code. */
public class HelperActivities {

    /** Shows a dialog and blocks the calling (background) thread for the answer. */
    public static class DialogActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String answer = "cancel";
        private static volatile DialogActivity instance;

        /** v6 clear_dialog: dismiss a showing dialog as "cancel". */
        public static boolean dismissCurrent() {
            DialogActivity a = instance;
            if (a == null) return false;
            a.runOnUiThread(() -> a.finishWith("cancel"));
            return true;
        }

        public static String showAndWait(Context ctx, String title, String message) {
            latch = new CountDownLatch(1);
            answer = "cancel";
            Intent i = new Intent(ctx, DialogActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.putExtra("title", title);
            i.putExtra("message", message);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try {
                if (!latch.await(120, TimeUnit.SECONDS)) return "timeout";
            } catch (InterruptedException e) { return "cancel"; }
            return answer;
        }

        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            instance = this;
            new AlertDialog.Builder(this)
                    .setTitle(getIntent().getStringExtra("title"))
                    .setMessage(getIntent().getStringExtra("message"))
                    .setPositiveButton("OK", (d, w) -> finishWith("ok"))
                    .setNegativeButton("Cancel", (d, w) -> finishWith("cancel"))
                    .setOnCancelListener(d -> finishWith("cancel"))
                    .show();
        }

        private void finishWith(String a) {
            answer = a;
            if (instance == this) instance = null;
            CountDownLatch l = latch;
            if (l != null) l.countDown();
            finish();
        }
    }

    /** Text-input dialog (v12 set_var x_prompt); blocks caller. */
    public static class InputActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String answer;

        public static String showAndWait(Context ctx, String title,
                                         String message, String initial) {
            latch = new CountDownLatch(1);
            answer = null;
            Intent i = new Intent(ctx, InputActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.putExtra("title", title);
            i.putExtra("message", message);
            i.putExtra("initial", initial == null ? "" : initial);
            try { ctx.startActivity(i); }
            catch (Exception e) { return null; }
            try {
                if (!latch.await(300, TimeUnit.SECONDS)) return null;
            } catch (InterruptedException e) { return null; }
            return answer;
        }

        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            final EditText input = new EditText(this);
            input.setText(getIntent().getStringExtra("initial"));
            input.setSelection(input.getText().length());
            new AlertDialog.Builder(this)
                    .setTitle(getIntent().getStringExtra("title"))
                    .setMessage(getIntent().getStringExtra("message"))
                    .setView(input)
                    .setPositiveButton("OK", (d, w) ->
                            finishWith(input.getText().toString()))
                    .setNegativeButton("Cancel", (d, w) ->
                            finishWith(null))
                    .setOnCancelListener(d -> finishWith(null))
                    .show();
        }

        private void finishWith(String a) {
            answer = a;
            CountDownLatch l = latch;
            if (l != null) l.countDown();
            finish();
        }
    }

    /** Opens the system camera app (user confirms the shot; silent background
     *  capture is not reliably allowed by Android) and saves to Pictures/MDAuto. */
    public static class PhotoActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String result = "cancelled";
        private Uri outputUri;

        public static String captureAndWait(Context ctx) {
            latch = new CountDownLatch(1);
            result = "cancelled";
            Intent i = new Intent(ctx, PhotoActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try {
                if (!latch.await(180, TimeUnit.SECONDS)) return "timeout waiting for camera";
            } catch (InterruptedException e) { return "cancelled"; }
            return result;
        }

        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME,
                        "MDAuto-" + System.currentTimeMillis() + ".jpg");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                outputUri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                if (outputUri != null) cam.putExtra(MediaStore.EXTRA_OUTPUT, outputUri);
                startActivityForResult(cam, 1);
            } catch (Exception e) {
                result = "error: " + e.getMessage();
                CountDownLatch l = latch; if (l != null) l.countDown();
                finish();
            }
        }

        @Override protected void onActivityResult(int req, int res, Intent data) {
            result = (res == RESULT_OK)
                    ? "Photo saved" + (outputUri != null ? ": " + outputUri : "")
                    : "Photo cancelled";
            if (res != RESULT_OK && outputUri != null) {
                try { getContentResolver().delete(outputUri, null, null); }
                catch (Exception ignored) {}
            }
            CountDownLatch l = latch; if (l != null) l.countDown();
            finish();
        }
    }

    /** Receives NFC tag intents, fires the nfc_tag trigger, finishes. */
    public static class NfcActivity extends Activity {
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            handle(getIntent());
            finish();
        }
        @Override protected void onNewIntent(Intent intent) {
            super.onNewIntent(intent);
            handle(intent);
            finish();
        }
        private void handle(Intent intent) {
            if (intent == null) return;
            StringBuilder sb = new StringBuilder();
            byte[] id = intent.getByteArrayExtra(NfcAdapter.EXTRA_ID);
            if (id != null) for (byte x : id) sb.append(String.format("%02X", x));
            String tagId = sb.toString();
            String text = "";
            Parcelable[] raw = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
            if (raw != null) for (Parcelable p : raw) {
                if (p instanceof NdefMessage) {
                    for (NdefRecord r : ((NdefMessage) p).getRecords()) {
                        try {
                            byte[] payload = r.getPayload();
                            if (payload != null && payload.length > 0) {
                                // Text records: first byte is status/language length.
                                int skip = (r.getTnf() == NdefRecord.TNF_WELL_KNOWN
                                        && payload.length > 1) ? 1 + (payload[0] & 0x3F) : 0;
                                if (skip < payload.length)
                                    text += new String(payload, skip, payload.length - skip,
                                            StandardCharsets.UTF_8) + " ";
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
            Map<String, String> vars = new HashMap<>();
            vars.put("nfc_id", tagId);
            vars.put("nfc_text", text.trim());
            Vars.set(this, "nfc_id", tagId);
            Vars.set(this, "nfc_text", text.trim());
            Engine.fireText(this, "nfc_tag", tagId + " " + text, vars);
        }
    }


    /** Speech recognizer helper (voice_input action). */
    public static class VoiceActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String result = "";
        public static String listenAndWait(Context ctx) {
            return listenAndWait(ctx, "");
        }
        public static String listenAndWait(Context ctx, String language) {
            latch = new CountDownLatch(1); result = "";
            Intent i = new Intent(ctx, VoiceActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("language", language == null ? "" : language);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try { latch.await(60, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            return result;
        }
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            Intent rec = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now");
            String lang = getIntent().getStringExtra("language");
            if (lang != null && !lang.trim().isEmpty())
                rec.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.trim());
            try { startActivityForResult(rec, 1); }
            catch (Exception e) { done("error: no speech recognizer"); }
        }
        @Override protected void onActivityResult(int req, int res, Intent data) {
            String text = "";
            if (res == RESULT_OK && data != null) {
                ArrayList<String> list = data.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS);
                if (list != null && !list.isEmpty()) text = list.get(0);
            }
            done(text);
        }
        private void done(String r) {
            result = r;
            CountDownLatch l = latch; if (l != null) l.countDown();
            finish();
        }
    }

    /** Device-credential / biometric confirmation helper. */
    public static class AuthActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String result = "cancelled";
        public static String authenticateAndWait(Context ctx) {
            latch = new CountDownLatch(1); result = "cancelled";
            Intent i = new Intent(ctx, AuthActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try { latch.await(120, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            return result;
        }
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            KeyguardManager km = (KeyguardManager)
                    getSystemService(Context.KEYGUARD_SERVICE);
            Intent confirm = km == null ? null
                    : km.createConfirmDeviceCredentialIntent(
                            "MDAuto", "Confirm it is you");
            if (confirm == null) { done("no_lock_set"); return; }
            try { startActivityForResult(confirm, 1); }
            catch (Exception e) { done("error: " + e.getMessage()); }
        }
        @Override protected void onActivityResult(int req, int res, Intent data) {
            done(res == RESULT_OK ? "authenticated" : "cancelled");
        }
        private void done(String r) {
            result = r;
            CountDownLatch l = latch; if (l != null) l.countDown();
            finish();
        }
    }

    /** JavaScript evaluation via WebView (javascript action). The script's
     *  completion value is returned; use a final expression. */
    public static class JsActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String result = "";
        private static volatile String script = "";
        public static String evalAndWait(Context ctx, String code) {
            latch = new CountDownLatch(1); result = ""; script = code;
            Intent i = new Intent(ctx, JsActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try { latch.await(30, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            return result;
        }
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            WebView web = new WebView(this);
            web.getSettings().setJavaScriptEnabled(true);
            web.addJavascriptInterface(new Object() {
                @JavascriptInterface
                public void setVariable(String name, String value) {
                    Vars.set(JsActivity.this, name, value);
                }
                @JavascriptInterface
                public String getVariable(String name) {
                    return Vars.get(JsActivity.this, name);
                }
            }, "mdauto");
            setContentView(web);
            String wrapped = "var setVariable=function(n,v){mdauto.setVariable(String(n),String(v));};"
                    + "var getVariable=function(n){return mdauto.getVariable(String(n));};"
                    + "(function(){try{var r=(function(){" + script
                    + "\n})();return String(r);}catch(e){return 'error: '+e;}})()";
            web.evaluateJavascript(wrapped, new ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    String out = v == null ? "" : v;
                    if (out.length() >= 2 && out.startsWith("\"")
                            && out.endsWith("\"")) {
                        try {
                            out = new org.json.JSONArray("[" + out + "]")
                                    .getString(0);
                        } catch (Exception ignored) {}
                    }
                    result = out;
                    CountDownLatch l = latch; if (l != null) l.countDown();
                    finish();
                }
            });
        }
    }

    /** Video capture via system camera app (record_video action). */
    public static class VideoActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String result = "cancelled";
        private Uri outputUri;
        public static String recordAndWait(Context ctx, int seconds) {
            latch = new CountDownLatch(1); result = "cancelled";
            Intent i = new Intent(ctx, VideoActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("seconds", seconds);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try { latch.await(300, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            return result;
        }
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Video.Media.DISPLAY_NAME,
                        "MDAuto-" + System.currentTimeMillis() + ".mp4");
                values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                outputUri = getContentResolver().insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                Intent cam = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
                if (outputUri != null) cam.putExtra(MediaStore.EXTRA_OUTPUT, outputUri);
                int sec = getIntent().getIntExtra("seconds", 10);
                if (sec > 0) cam.putExtra(MediaStore.EXTRA_DURATION_LIMIT, sec);
                startActivityForResult(cam, 1);
            } catch (Exception e) {
                result = "error: " + e.getMessage();
                CountDownLatch l = latch; if (l != null) l.countDown();
                finish();
            }
        }
        @Override protected void onActivityResult(int req, int res, Intent data) {
            result = (res == RESULT_OK)
                    ? "Video saved" + (outputUri != null ? ": " + outputUri : "")
                    : "Video cancelled";
            if (res != RESULT_OK && outputUri != null) {
                try { getContentResolver().delete(outputUri, null, null); }
                catch (Exception ignored) {}
            }
            CountDownLatch l = latch; if (l != null) l.countDown();
            finish();
        }
    }

    /** Device admin (force-lock policy only) as lock-screen fallback. */
    public static class AdminReceiver extends DeviceAdminReceiver {}
}

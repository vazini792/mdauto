package com.mdauto;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import org.bouncycastle.crypto.AsymmetricBlockCipher;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.BufferedBlockCipher;
import org.bouncycastle.crypto.Digest;
import org.bouncycastle.crypto.InvalidCipherTextException;
import org.bouncycastle.crypto.Signer;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.digests.SHA3Digest;
import org.bouncycastle.crypto.digests.SHA512Digest;
import org.bouncycastle.crypto.encodings.OAEPEncoding;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.engines.RSAEngine;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.generators.OpenBSDBCrypt;
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator;
import org.bouncycastle.crypto.generators.RSAKeyPairGenerator;
import org.bouncycastle.crypto.macs.HMac;
import org.bouncycastle.crypto.modes.GCMBlockCipher;
import org.bouncycastle.crypto.modes.GCMModeCipher;
import org.bouncycastle.crypto.params.AEADParameters;
import org.bouncycastle.crypto.params.AsymmetricKeyParameter;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.crypto.params.ParametersWithRandom;
import org.bouncycastle.crypto.params.RSAKeyGenerationParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.signers.PSSSigner;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.crypto.util.PublicKeyFactory;
import org.bouncycastle.crypto.util.SubjectPublicKeyInfoFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.json.JSONObject;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.Security;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * MDAuto v8 library features. Original MDAuto code wiring open-source
 * libraries (see NOTICE / V8-LIBRARIES-NOTES.md):
 *   Rhino 1.7.15 (MPL-2.0)          - JavaScript action engine
 *   Bouncy Castle 1.78.1 (BC licence) - crypto actions (lightweight API)
 *   Glide 4.16.0 (BSD/MIT/Apache)   - image loading for templates/wallpapers
 *   AndroidX RecyclerView/core/exifinterface/WorkManager (Apache-2.0)
 *   framework SQLite                - macro / run-log / variable database
 *   Tesseract tessdata_fast eng+fas (Apache-2.0) - terminal OCR data
 * Map picker lives in V8Map (osmdroid). ML Kit was evaluated and rejected:
 * it is proprietary, not open source (see V8-LIBRARIES-NOTES.md).
 */
public final class V8Lib {
    private V8Lib() {}

    // ==================================================================
    // 1. Rhino JavaScript engine
    // ==================================================================

    /** Bridge object exposed to scripts as {@code mdauto}. All methods are
     *  public so Rhino's reflection-based Java access can call them. */
    public static final class JsBridge {
        private final Context ctx;
        private final StringBuilder log = new StringBuilder();
        JsBridge(Context ctx) { this.ctx = ctx.getApplicationContext(); }

        public String getVar(String name) { return Vars.get(ctx, name); }
        public void setVar(String name, String value) {
            Vars.set(ctx, name, value == null ? "" : value);
        }
        public String magic(String token) {
            return Vars.substitute(ctx, "{" + token + "}", null);
        }
        public void log(String msg) {
            if (log.length() > 0) log.append('\n');
            log.append(msg == null ? "null" : msg);
            LogStore.add(ctx, "javascript", "rhino", String.valueOf(msg));
        }
        public void toast(String msg) {
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(ctx, String.valueOf(msg), Toast.LENGTH_LONG).show());
        }
        public String shell(String command) {
            try { return Engine.runShell(ctx, command); }
            catch (Exception e) { return "ERROR: " + e.getMessage(); }
        }
        public void runMacro(String nameOrId) {
            Macro m = Store.byNameOrId(ctx, nameOrId);
            if (m != null) Engine.fireMacro(ctx, m, null);
        }
        public long now() { return System.currentTimeMillis(); }
        String logText() { return log.toString(); }
    }

    public static final class JsResult {
        public String value = "";       // stringified completion value
        public String log = "";         // mdauto.log() output
        public String error = null;     // non-null on failure
        public final Map<String, String> changedVars = new HashMap<>();
    }

    /** ContextFactory that aborts runaway scripts after a deadline.
     *  Interpreted mode only: Android cannot define Rhino's compiled
     *  classes (no java.lang.ClassLoader.defineClass for app code). */
    private static final class DeadlineFactory extends ContextFactory {
        volatile long deadlineMs;
        @Override protected org.mozilla.javascript.Context makeContext() {
            org.mozilla.javascript.Context cx = super.makeContext();
            cx.setOptimizationLevel(-1);                    // interpreted
            cx.setLanguageVersion(org.mozilla.javascript.Context.VERSION_ES6);
            cx.setInstructionObserverThreshold(10000);
            return cx;
        }
        @Override protected void observeInstructionCount(
                org.mozilla.javascript.Context cx, int instructionCount) {
            if (System.currentTimeMillis() > deadlineMs)
                throw new Error("JavaScript timeout");
        }
    }
    private static final DeadlineFactory JS_FACTORY = new DeadlineFactory();

    /**
     * Evaluate JavaScript for the "javascript" action.
     * Every entry of {@code vars} (plus all persisted MDAuto variables) is
     * placed in scope as a global: numeric strings become numbers,
     * "true"/"false" become booleans, JSON objects/arrays stay strings
     * (use JSON.parse). After evaluation, globals that changed are written
     * back through {@link Vars#set} and reported in the result.
     * Also in scope: {@code mdauto} (getVar/setVar/magic/log/toast/shell/
     * runMacro/now) and {@code print(...)} as an alias of mdauto.log.
     */
    public static JsResult evalJs(Context ctx, String code,
                                  Map<String, String> vars, long timeoutMs) {
        JsResult r = new JsResult();
        JsBridge bridge = new JsBridge(ctx);
        Map<String, String> before = new HashMap<>(Vars.all(ctx));
        if (vars != null) before.putAll(vars);
        JS_FACTORY.deadlineMs = System.currentTimeMillis()
                + (timeoutMs > 0 ? timeoutMs : 10000);
        org.mozilla.javascript.Context cx = JS_FACTORY.enterContext();
        try {
            Scriptable scope = cx.initStandardObjects();
            for (Map.Entry<String, String> e : before.entrySet()) {
                if (!e.getKey().matches("[A-Za-z_$][A-Za-z0-9_$]*")) continue;
                ScriptableObject.putProperty(scope, e.getKey(),
                        jsValue(e.getValue()));
            }
            ScriptableObject.putProperty(scope, "mdauto",
                    org.mozilla.javascript.Context.javaToJS(bridge, scope));
            Object print = cx.evaluateString(scope,
                    "(function(){ return function(){ mdauto.log("
                    + "Array.prototype.join.call(arguments,' ')); }; })()",
                    "mdauto-print", 1, null);
            if (print instanceof Function)
                ScriptableObject.putProperty(scope, "print", print);
            Object out = cx.evaluateString(scope, code == null ? "" : code,
                    "macro.js", 1, null);
            r.value = (out == null || out instanceof Undefined) ? ""
                    : org.mozilla.javascript.Context.toString(out);
            // Write back changed globals that were MDAuto variables.
            for (String name : before.keySet()) {
                if (!name.matches("[A-Za-z_$][A-Za-z0-9_$]*")) continue;
                Object v = ScriptableObject.getProperty(scope, name);
                if (v == Scriptable.NOT_FOUND || v instanceof Function) continue;
                String s = org.mozilla.javascript.Context.toString(v);
                if (!s.equals(before.get(name))) {
                    Vars.set(ctx, name, s);
                    r.changedVars.put(name, s);
                }
            }
        } catch (Throwable t) {
            r.error = String.valueOf(t.getMessage() != null
                    ? t.getMessage() : t);
        } finally {
            org.mozilla.javascript.Context.exit();
            r.log = bridge.logText();
        }
        return r;
    }

    private static Object jsValue(String s) {
        if (s == null) return "";
        if ("true".equals(s)) return Boolean.TRUE;
        if ("false".equals(s)) return Boolean.FALSE;
        try {
            if (s.matches("-?\\d+")) return Double.valueOf(s);
            if (s.matches("-?\\d*\\.\\d+([eE][-+]?\\d+)?"))
                return Double.valueOf(s);
        } catch (NumberFormatException ignored) {}
        return s;
    }

    /** Syntax-check a script without running it (editor "test" button). */
    public static String checkJs(String code) {
        org.mozilla.javascript.Context cx = JS_FACTORY.enterContext();
        try {
            cx.compileString(code == null ? "" : code, "macro.js", 1, null);
            return null;
        } catch (Throwable t) {
            return String.valueOf(t.getMessage());
        } finally {
            org.mozilla.javascript.Context.exit();
        }
    }

    // ==================================================================
    // 2. Bouncy Castle crypto (lightweight API; see notes on why the
    //    JCE provider is only registered on request)
    // ==================================================================

    private static final SecureRandom RNG = new SecureRandom();

    /** Register the full BC JCE provider at position 1. Guarded: Android
     *  ships a stripped BC provider under the same package names, so on
     *  some devices the boot-classpath classes win and registration can
     *  fail or shadow. The lightweight-API methods below do not need it. */
    public static boolean registerBcProvider() {
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) != null
                    && Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
                            .getClass().getClassLoader() == null)
                Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME);
            return Security.insertProviderAt(new BouncyCastleProvider(), 1) > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.US, "%02x", x));
        return sb.toString();
    }

    public static byte[] unhex(String s) {
        s = s.replaceAll("\\s", "");
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++)
            out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    private static byte[] digest(Digest d, byte[] data) {
        d.update(data, 0, data.length);
        byte[] out = new byte[d.getDigestSize()];
        d.doFinal(out, 0);
        return out;
    }

    /** algo: sha256 | sha512 | sha3-256 | sha3-512. Returns lowercase hex. */
    public static String hashHex(String algo, String text) {
        Digest d;
        switch (algo == null ? "" : algo.toLowerCase(Locale.US)) {
            case "sha512": d = new SHA512Digest(); break;
            case "sha3-256": d = new SHA3Digest(256); break;
            case "sha3-512": d = new SHA3Digest(512); break;
            default: d = new SHA256Digest();
        }
        return hex(digest(d, text.getBytes(StandardCharsets.UTF_8)));
    }

    public static String hmacSha256Hex(String key, String text) {
        HMac mac = new HMac(new SHA256Digest());
        mac.init(new KeyParameter(key.getBytes(StandardCharsets.UTF_8)));
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        mac.update(data, 0, data.length);
        byte[] out = new byte[mac.getMacSize()];
        mac.doFinal(out, 0);
        return hex(out);
    }

    public static String randomHex(int bytes) {
        byte[] b = new byte[Math.max(1, bytes)];
        RNG.nextBytes(b);
        return hex(b);
    }

    public static String bcryptHash(String password, int cost) {
        byte[] salt = new byte[16];
        RNG.nextBytes(salt);
        return OpenBSDBCrypt.generate(password.toCharArray(), salt,
                Math.min(16, Math.max(4, cost)));
    }

    public static boolean bcryptCheck(String password, String hash) {
        try { return OpenBSDBCrypt.checkPassword(hash, password.toCharArray()); }
        catch (Exception e) { return false; }
    }

    private static KeyParameter pbkdf2Key(String password, byte[] salt,
                                          int iterations) {
        PKCS5S2ParametersGenerator gen =
                new PKCS5S2ParametersGenerator(new SHA256Digest());
        gen.init(password.getBytes(StandardCharsets.UTF_8), salt, iterations);
        return (KeyParameter) gen.generateDerivedParameters(256);
    }

    /**
     * AES-256-GCM encrypt with a password (PBKDF2-HMAC-SHA256, 120k rounds).
     * Output: Base64( salt16 | iv12 | ciphertext+tag ). Self-describing so
     * {@link #aesGcmDecrypt} needs only the password.
     */
    public static String aesGcmEncrypt(String password, String plaintext)
            throws InvalidCipherTextException {
        byte[] salt = new byte[16]; RNG.nextBytes(salt);
        byte[] iv = new byte[12]; RNG.nextBytes(iv);
        GCMModeCipher cipher = GCMBlockCipher.newInstance(
                AESEngine.newInstance());
        cipher.init(true, new AEADParameters(
                pbkdf2Key(password, salt, 120000), 128, iv));
        byte[] in = plaintext.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[cipher.getOutputSize(in.length)];
        int n = cipher.processBytes(in, 0, in.length, out, 0);
        n += cipher.doFinal(out, n);
        byte[] blob = new byte[salt.length + iv.length + n];
        System.arraycopy(salt, 0, blob, 0, salt.length);
        System.arraycopy(iv, 0, blob, salt.length, iv.length);
        System.arraycopy(out, 0, blob, salt.length + iv.length, n);
        return Base64.encodeToString(blob, Base64.NO_WRAP);
    }

    public static String aesGcmDecrypt(String password, String base64Blob)
            throws InvalidCipherTextException {
        byte[] blob = Base64.decode(base64Blob.trim(), Base64.DEFAULT);
        byte[] salt = new byte[16], iv = new byte[12];
        System.arraycopy(blob, 0, salt, 0, 16);
        System.arraycopy(blob, 16, iv, 0, 12);
        GCMModeCipher cipher = GCMBlockCipher.newInstance(
                AESEngine.newInstance());
        cipher.init(false, new AEADParameters(
                pbkdf2Key(password, salt, 120000), 128, iv));
        int inLen = blob.length - 28;
        byte[] out = new byte[cipher.getOutputSize(inLen)];
        int n = cipher.processBytes(blob, 28, inLen, out, 0);
        n += cipher.doFinal(out, n);   // throws on wrong password / tamper
        return new String(out, 0, n, StandardCharsets.UTF_8);
    }

    /** Returns {publicKeyBase64(X.509 SPKI), privateKeyBase64(PKCS#8)}. */
    public static String[] rsaGenerateKeyPair(int bits) throws Exception {
        RSAKeyPairGenerator gen = new RSAKeyPairGenerator();
        gen.init(new RSAKeyGenerationParameters(BigInteger.valueOf(65537),
                RNG, Math.min(4096, Math.max(2048, bits)), 80));
        AsymmetricCipherKeyPair kp = gen.generateKeyPair();
        return new String[]{
                Base64.encodeToString(SubjectPublicKeyInfoFactory
                        .createSubjectPublicKeyInfo(kp.getPublic())
                        .getEncoded(), Base64.NO_WRAP),
                Base64.encodeToString(org.bouncycastle.crypto.util
                        .PrivateKeyInfoFactory.createPrivateKeyInfo(
                                kp.getPrivate()).getEncoded(),
                        Base64.NO_WRAP)};
    }

    private static AsymmetricKeyParameter rsaPublic(String b64) throws Exception {
        return PublicKeyFactory.createKey(Base64.decode(b64, Base64.DEFAULT));
    }
    private static AsymmetricKeyParameter rsaPrivate(String b64) throws Exception {
        return PrivateKeyFactory.createKey(Base64.decode(b64, Base64.DEFAULT));
    }

    /** RSA-OAEP(SHA-256) encrypt; plaintext must fit key size - 66 bytes. */
    public static String rsaEncrypt(String publicKeyB64, String plaintext)
            throws Exception {
        AsymmetricBlockCipher c = new OAEPEncoding(new RSAEngine(),
                new SHA256Digest());
        c.init(true, new ParametersWithRandom(rsaPublic(publicKeyB64), RNG));
        byte[] in = plaintext.getBytes(StandardCharsets.UTF_8);
        return Base64.encodeToString(c.processBlock(in, 0, in.length),
                Base64.NO_WRAP);
    }

    public static String rsaDecrypt(String privateKeyB64, String cipherB64)
            throws Exception {
        AsymmetricBlockCipher c = new OAEPEncoding(new RSAEngine(),
                new SHA256Digest());
        c.init(false, rsaPrivate(privateKeyB64));
        byte[] in = Base64.decode(cipherB64.trim(), Base64.DEFAULT);
        return new String(c.processBlock(in, 0, in.length),
                StandardCharsets.UTF_8);
    }

    /** RSA-PSS(SHA-256, salt 32) signature, Base64. */
    public static String rsaSign(String privateKeyB64, String text)
            throws Exception {
        Signer s = new PSSSigner(new RSAEngine(), new SHA256Digest(), 32);
        s.init(true, new ParametersWithRandom(rsaPrivate(privateKeyB64), RNG));
        byte[] in = text.getBytes(StandardCharsets.UTF_8);
        s.update(in, 0, in.length);
        return Base64.encodeToString(s.generateSignature(), Base64.NO_WRAP);
    }

    public static boolean rsaVerify(String publicKeyB64, String text,
                                    String signatureB64) {
        try {
            Signer s = new PSSSigner(new RSAEngine(), new SHA256Digest(), 32);
            s.init(false, rsaPublic(publicKeyB64));
            byte[] in = text.getBytes(StandardCharsets.UTF_8);
            s.update(in, 0, in.length);
            return s.verifySignature(
                    Base64.decode(signatureB64.trim(), Base64.DEFAULT));
        } catch (Exception e) { return false; }
    }

    /** Returns {publicKeyBase64(32 raw bytes), privateKeyBase64(32 raw)}. */
    public static String[] ed25519GenerateKeyPair() {
        Ed25519KeyPairGenerator gen = new Ed25519KeyPairGenerator();
        gen.init(new Ed25519KeyGenerationParameters(RNG));
        AsymmetricCipherKeyPair kp = gen.generateKeyPair();
        return new String[]{
                Base64.encodeToString(((Ed25519PublicKeyParameters)
                        kp.getPublic()).getEncoded(), Base64.NO_WRAP),
                Base64.encodeToString(((Ed25519PrivateKeyParameters)
                        kp.getPrivate()).getEncoded(), Base64.NO_WRAP)};
    }

    public static String ed25519Sign(String privateKeyB64, String text) {
        Ed25519Signer s = new Ed25519Signer();
        s.init(true, new Ed25519PrivateKeyParameters(
                Base64.decode(privateKeyB64.trim(), Base64.DEFAULT), 0));
        byte[] in = text.getBytes(StandardCharsets.UTF_8);
        s.update(in, 0, in.length);
        return Base64.encodeToString(s.generateSignature(), Base64.NO_WRAP);
    }

    public static boolean ed25519Verify(String publicKeyB64, String text,
                                        String signatureB64) {
        try {
            Ed25519Signer s = new Ed25519Signer();
            s.init(false, new Ed25519PublicKeyParameters(
                    Base64.decode(publicKeyB64.trim(), Base64.DEFAULT), 0));
            byte[] in = text.getBytes(StandardCharsets.UTF_8);
            s.update(in, 0, in.length);
            return s.verifySignature(
                    Base64.decode(signatureB64.trim(), Base64.DEFAULT));
        } catch (Exception e) { return false; }
    }

    // ==================================================================
    // 3. Framework SQLite database (Room evaluated: its runtime is in
    //    libs/ only as a WorkManager dependency; for MDAuto's own data
    //    the framework SQLiteOpenHelper avoids annotation processing,
    //    which the manual aapt2/javac/d8 pipeline cannot run.)
    // ==================================================================

    public static final class Db extends SQLiteOpenHelper {
        private static Db instance;
        public static synchronized Db get(Context ctx) {
            if (instance == null)
                instance = new Db(ctx.getApplicationContext());
            return instance;
        }
        private Db(Context ctx) { super(ctx, "mdauto.db", null, 1); }

        @Override public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE macros("
                    + "id TEXT PRIMARY KEY, name TEXT, category TEXT,"
                    + "trigger_type TEXT, enabled INTEGER, last_run INTEGER,"
                    + "json TEXT, updated INTEGER)");
            db.execSQL("CREATE INDEX idx_macros_name ON macros(name)");
            db.execSQL("CREATE INDEX idx_macros_cat ON macros(category)");
            db.execSQL("CREATE TABLE run_log("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER,"
                    + "macro TEXT, trigger_type TEXT, result TEXT)");
            db.execSQL("CREATE INDEX idx_log_time ON run_log(time DESC)");
            db.execSQL("CREATE TABLE vars(name TEXT PRIMARY KEY, value TEXT)");
        }
        @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {
            // v1: no migrations yet; never drop user data here.
        }

        /** Replace the macro table with the current Store contents. */
        public synchronized int syncMacros(List<Macro> macros) {
            SQLiteDatabase db = getWritableDatabase();
            db.beginTransaction();
            try {
                db.delete("macros", null, null);
                long now = System.currentTimeMillis();
                for (Macro m : macros) {
                    ContentValues v = new ContentValues();
                    v.put("id", m.id); v.put("name", m.name);
                    v.put("category", m.category);
                    v.put("trigger_type", m.trigger);
                    v.put("enabled", m.enabled ? 1 : 0);
                    v.put("last_run", m.lastRun);
                    v.put("json", m.toJson().toString());
                    v.put("updated", now);
                    db.insertWithOnConflict("macros", null, v,
                            SQLiteDatabase.CONFLICT_REPLACE);
                }
                db.setTransactionSuccessful();
                return macros.size();
            } finally { db.endTransaction(); }
        }

        /** Indexed search over macros (name/category/trigger), newest run
         *  first. Empty query/category means "all". */
        public synchronized List<Macro> queryMacros(String query,
                                                    String category) {
            List<Macro> out = new ArrayList<>();
            StringBuilder where = new StringBuilder("1=1");
            List<String> args = new ArrayList<>();
            if (query != null && !query.trim().isEmpty()) {
                where.append(" AND (name LIKE ? OR trigger_type LIKE ?)");
                args.add("%" + query.trim() + "%");
                args.add("%" + query.trim() + "%");
            }
            if (category != null && !category.isEmpty()) {
                where.append(" AND category=?");
                args.add(category);
            }
            try (Cursor c = getReadableDatabase().query("macros",
                    new String[]{"json"}, where.toString(),
                    args.toArray(new String[0]), null, null,
                    "last_run DESC, name COLLATE NOCASE")) {
                while (c.moveToNext())
                    out.add(Macro.fromJson(new JSONObject(c.getString(0))));
            } catch (Exception ignored) {}
            return out;
        }

        public synchronized void addLog(String macro, String trigger,
                                        String result) {
            ContentValues v = new ContentValues();
            v.put("time", System.currentTimeMillis());
            v.put("macro", macro); v.put("trigger_type", trigger);
            v.put("result", result == null ? ""
                    : result.length() > 4000
                            ? result.substring(0, 4000) : result);
            getWritableDatabase().insert("run_log", null, v);
        }

        /** Newest-first log rows as "time|macro|trigger|result" strings. */
        public synchronized List<String> queryLog(int limit, String macroLike) {
            List<String> out = new ArrayList<>();
            String where = (macroLike == null || macroLike.isEmpty())
                    ? null : "macro LIKE ?";
            String[] args = where == null ? null
                    : new String[]{"%" + macroLike + "%"};
            try (Cursor c = getReadableDatabase().query("run_log",
                    new String[]{"time", "macro", "trigger_type", "result"},
                    where, args, null, null, "time DESC",
                    String.valueOf(Math.max(1, limit)))) {
                while (c.moveToNext())
                    out.add(c.getLong(0) + "|" + c.getString(1) + "|"
                            + c.getString(2) + "|" + c.getString(3));
            }
            return out;
        }

        /** Delete log rows older than {@code days}; returns rows removed. */
        public synchronized int pruneLog(int days) {
            long cutoff = System.currentTimeMillis()
                    - TimeUnit.DAYS.toMillis(Math.max(1, days));
            return getWritableDatabase().delete("run_log", "time<?",
                    new String[]{String.valueOf(cutoff)});
        }

        public synchronized void setVar(String name, String value) {
            ContentValues v = new ContentValues();
            v.put("name", name); v.put("value", value);
            getWritableDatabase().insertWithOnConflict("vars", null, v,
                    SQLiteDatabase.CONFLICT_REPLACE);
        }

        public synchronized String getVar(String name) {
            try (Cursor c = getReadableDatabase().query("vars",
                    new String[]{"value"}, "name=?",
                    new String[]{name}, null, null, null)) {
                return c.moveToFirst() ? c.getString(0) : "";
            }
        }

        public synchronized String stats() {
            SQLiteDatabase db = getReadableDatabase();
            return "macros=" + count(db, "macros")
                    + " log=" + count(db, "run_log")
                    + " vars=" + count(db, "vars");
        }
        private static long count(SQLiteDatabase db, String table) {
            try (Cursor c = db.rawQuery(
                    "SELECT COUNT(*) FROM " + table, null)) {
                return c.moveToFirst() ? c.getLong(0) : 0;
            }
        }
    }

    // ==================================================================
    // 4. Glide image loading (templates, wallpapers, macro icons)
    // ==================================================================

    /** Load an http(s) URL, file path or content URI into an ImageView
     *  with disk+memory caching and a centre-crop thumbnail transform. */
    public static void loadImage(Context ctx, String urlOrPath,
                                 ImageView into) {
        Glide.with(ctx.getApplicationContext())
                .load(normaliseImageSource(urlOrPath))
                .apply(new RequestOptions()
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .centerCrop())
                .into(into);
    }

    public interface BitmapCallback {
        void onBitmap(Bitmap bitmap);   // null on failure; main thread
    }

    /** Fetch a full bitmap (e.g. to set as wallpaper). Callback on main. */
    public static void fetchBitmap(Context ctx, String urlOrPath,
                                   final BitmapCallback cb) {
        Glide.with(ctx.getApplicationContext()).asBitmap()
                .load(normaliseImageSource(urlOrPath))
                .into(new CustomTarget<Bitmap>() {
                    @Override public void onResourceReady(
                            Bitmap resource,
                            Transition<? super Bitmap> transition) {
                        cb.onBitmap(resource);
                    }
                    @Override public void onLoadCleared(Drawable placeholder) {}
                    @Override public void onLoadFailed(Drawable error) {
                        cb.onBitmap(null);
                    }
                });
    }

    public static void preloadImage(Context ctx, String urlOrPath) {
        Glide.with(ctx.getApplicationContext())
                .load(normaliseImageSource(urlOrPath)).preload();
    }

    /** Clear Glide caches. Disk clear must not run on the main thread. */
    public static void clearImageCaches(Context ctx) {
        final Context app = ctx.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(
                () -> Glide.get(app).clearMemory());
        new Thread(() -> Glide.get(app).clearDiskCache()).start();
    }

    private static Object normaliseImageSource(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.startsWith("http://") || t.startsWith("https://")
                || t.startsWith("content://") || t.startsWith("file://"))
            return t;
        return new File(t);
    }

    /** EXIF summary for a photo file (androidx.exifinterface). */
    public static String exifSummary(File photo) {
        try {
            ExifInterface ex = new ExifInterface(photo);
            StringBuilder sb = new StringBuilder();
            String dt = ex.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL);
            if (dt != null) sb.append("taken=").append(dt).append(' ');
            double[] latLon = ex.getLatLong();
            if (latLon != null)
                sb.append(String.format(Locale.US, "gps=%.6f,%.6f ",
                        latLon[0], latLon[1]));
            String make = ex.getAttribute(ExifInterface.TAG_MAKE);
            String model = ex.getAttribute(ExifInterface.TAG_MODEL);
            if (make != null) sb.append(make).append(' ');
            if (model != null) sb.append(model);
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    // ==================================================================
    // 5. AndroidX RecyclerView macro list + core notifications
    // ==================================================================

    public interface OnMacroClick { void onClick(Macro macro); }

    public static final class MacroAdapter
            extends RecyclerView.Adapter<MacroAdapter.Holder> {
        private final List<Macro> items;
        private final OnMacroClick listener;
        public MacroAdapter(List<Macro> items, OnMacroClick listener) {
            this.items = items; this.listener = listener;
        }
        static final class Holder extends RecyclerView.ViewHolder {
            final TextView title, subtitle;
            Holder(View root, TextView title, TextView subtitle) {
                super(root); this.title = title; this.subtitle = subtitle;
            }
        }
        @Override public Holder onCreateViewHolder(ViewGroup parent,
                                                   int viewType) {
            Context c = parent.getContext();
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (12 * c.getResources().getDisplayMetrics().density);
            row.setPadding(pad, pad, pad, pad);
            row.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView title = new TextView(c);
            title.setTextSize(16);
            TextView subtitle = new TextView(c);
            subtitle.setTextSize(13);
            subtitle.setAlpha(0.7f);
            row.addView(title); row.addView(subtitle);
            return new Holder(row, title, subtitle);
        }
        @Override public void onBindViewHolder(Holder h, int position) {
            final Macro m = items.get(position);
            h.title.setText((m.enabled ? "" : "(off) ") + m.name);
            h.subtitle.setText((m.category == null || m.category.isEmpty()
                    ? "" : m.category + " · ")
                    + Macro.triggerLabel(m.trigger));
            h.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(m);
            });
        }
        @Override public int getItemCount() { return items.size(); }
    }

    /** Ready-made scrolling macro list for the main screen / picker. */
    public static RecyclerView makeMacroList(Context ctx, List<Macro> macros,
                                             OnMacroClick listener) {
        RecyclerView rv = new RecyclerView(ctx);
        rv.setLayoutManager(new LinearLayoutManager(ctx));
        rv.setAdapter(new MacroAdapter(macros, listener));
        rv.setHasFixedSize(false);
        return rv;
    }

    /** Notification via AndroidX core (channel created on API 26+). */
    public static void notifyCompat(Context ctx, int id, String title,
                                    String text) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channel = "mdauto-v8";
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(channel,
                    "MDAuto", NotificationManager.IMPORTANCE_DEFAULT));
        Notification n = new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText(text))
                .setAutoCancel(true)
                .build();
        nm.notify(id, n);
    }

    // ==================================================================
    // 6. WorkManager: reliable periodic / one-off background work
    //    (survives reboot; needs the manifest entries in the notes)
    // ==================================================================

    /** Prunes the SQLite run log; scheduled periodically below. */
    public static final class PruneWorker extends Worker {
        public PruneWorker(Context ctx, WorkerParameters params) {
            super(ctx, params);
        }
        @Override public Result doWork() {
            int days = getInputData().getInt("days", 30);
            int removed = Db.get(getApplicationContext()).pruneLog(days);
            LogStore.add(getApplicationContext(), "workmanager",
                    "prune_log", "removed " + removed + " rows");
            return Result.success();
        }
    }

    /** Runs one macro by id/name; input data key "macro". */
    public static final class MacroRunWorker extends Worker {
        public MacroRunWorker(Context ctx, WorkerParameters params) {
            super(ctx, params);
        }
        @Override public Result doWork() {
            String key = getInputData().getString("macro");
            Macro m = key == null ? null
                    : Store.byNameOrId(getApplicationContext(), key);
            if (m == null) return Result.failure();
            Engine.fireMacro(getApplicationContext(), m, null);
            return Result.success();
        }
    }

    public static void schedulePeriodicPrune(Context ctx, long hours,
                                             int keepDays) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                PruneWorker.class, Math.max(1, hours), TimeUnit.HOURS)
                .setInputData(new Data.Builder()
                        .putInt("days", keepDays).build())
                .setConstraints(new Constraints.Builder()
                        .setRequiresBatteryNotLow(true).build())
                .build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "mdauto-prune-log", ExistingPeriodicWorkPolicy.UPDATE, req);
    }

    /** One-off deferred macro run (delayMinutes >= 0). */
    public static void scheduleMacroRun(Context ctx, String macroKey,
                                        long delayMinutes,
                                        boolean needsNetwork,
                                        boolean needsCharging) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(
                MacroRunWorker.class)
                .setInitialDelay(Math.max(0, delayMinutes), TimeUnit.MINUTES)
                .setInputData(new Data.Builder()
                        .putString("macro", macroKey).build())
                .setConstraints(new Constraints.Builder()
                        .setRequiredNetworkType(needsNetwork
                                ? androidx.work.NetworkType.CONNECTED
                                : androidx.work.NetworkType.NOT_REQUIRED)
                        .setRequiresCharging(needsCharging)
                        .build())
                .addTag("mdauto-macro")
                .build();
        WorkManager.getInstance(ctx).enqueue(req);
    }

    public static void cancelScheduledWork(Context ctx) {
        WorkManager wm = WorkManager.getInstance(ctx);
        wm.cancelUniqueWork("mdauto-prune-log");
        wm.cancelAllWorkByTag("mdauto-macro");
    }

    // ==================================================================
    // 7. OCR via Tesseract in the embedded Termux environment.
    //    ML Kit was rejected (proprietary); tessdata_fast eng+fas are
    //    bundled in libs/tessdata/ and must be zipped into the APK as
    //    assets/tessdata/*.traineddata by the integrator.
    // ==================================================================

    /** Copy bundled traineddata from assets to filesDir/tessdata once. */
    public static File installTessdata(Context ctx) throws Exception {
        File dir = new File(ctx.getFilesDir(), "tessdata");
        if (!dir.exists()) dir.mkdirs();
        for (String lang : new String[]{"eng", "fas"}) {
            File out = new File(dir, lang + ".traineddata");
            if (out.exists() && out.length() > 0) continue;
            try (InputStream in = ctx.getAssets()
                        .open("tessdata/" + lang + ".traineddata");
                 FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            }
        }
        return dir;
    }

    /** The tesseract binary inside the embedded Termux prefix, or null
     *  when the user has not run {@code pkg install tesseract} yet. */
    public static File tesseractBinary(Context ctx) {
        File bin = new File(ctx.getFilesDir(), "usr/bin/tesseract");
        return bin.exists() ? bin : null;
    }

    /**
     * OCR an image file. langs e.g. "eng", "fas" or "eng+fas".
     * Returns recognised text, or a string starting "ERROR:" explaining
     * the missing piece (tessdata not installed / tesseract not in the
     * Termux prefix). Blocking: call off the main thread.
     */
    public static String ocrImage(Context ctx, File image, String langs) {
        try {
            File dataDir = installTessdata(ctx);
            File bin = tesseractBinary(ctx);
            if (bin == null)
                return "ERROR: tesseract not installed in terminal; "
                        + "run: pkg install tesseract";
            File prefix = new File(ctx.getFilesDir(), "usr");
            ProcessBuilder pb = new ProcessBuilder(bin.getAbsolutePath(),
                    image.getAbsolutePath(), "stdout",
                    "-l", (langs == null || langs.isEmpty()) ? "eng" : langs,
                    "--tessdata-dir", dataDir.getAbsolutePath());
            pb.environment().put("LD_LIBRARY_PATH",
                    new File(prefix, "lib").getAbsolutePath());
            pb.environment().put("PREFIX", prefix.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(),
                            StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null)
                    sb.append(line).append('\n');
            }
            int code = p.waitFor();
            String text = sb.toString().trim();
            return code == 0 ? text
                    : "ERROR: tesseract exit " + code + ": " + text;
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }
}

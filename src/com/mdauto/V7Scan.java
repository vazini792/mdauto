package com.mdauto;

import android.app.Activity;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MDAuto v7 barcode/QR scanning (module C). Original MDAuto code using
 * the ZXing core library already in libs/ (Apache-2.0, see NOTICE).
 *
 * <p>Why not ML Kit: ML Kit text-recognition/barcode ships as AARs
 * with manifest entries, Play-services dependencies and native .so
 * libraries per ABI. This project's manual aapt2/javac/d8 pipeline has
 * no AAR/manifest merger, so wiring ML Kit would mean hand-merging
 * several AAR manifests, extracting classes.jar + jni libs from each,
 * and stubbing Play-services base classes — fragile and large. ZXing
 * core is a single pure-Java jar, already integrated, and decodes all
 * common 1D/2D formats from a still image. OCR remains available via
 * the terminal (tesseract, see the existing ocr_image action) until a
 * Gradle/AAR-capable build exists; {@link OcrEngine} is the seam a
 * future ML Kit implementation would plug into.
 *
 * <p>Flow: {@link ScanActivity} launches the system camera app
 * (full-size photo via our own {@link ScanFileProvider}, since
 * androidx FileProvider is not in this build) or a gallery picker,
 * decodes with ZXing (try-harder, rotated and inverted passes), then
 * sets scan_result/scan_format variables, fires the
 * {@code barcode_scanned} trigger, and returns the result to the
 * caller. No CAMERA permission is needed for the camera-intent route.
 */
public final class V7Scan {
    private V7Scan() {}

    public static final String EXTRA_MODE = "mode";       // camera|gallery
    public static final String EXTRA_RESULT = "SCAN_RESULT";
    public static final String EXTRA_FORMAT = "SCAN_RESULT_FORMAT";
    private static final int REQ_CAMERA = 7101;
    private static final int REQ_GALLERY = 7102;

    /** Future OCR seam (ML Kit / tesseract / terminal). Implementations
     *  run off the main thread and return recognised text or "". */
    public interface OcrEngine {
        String recognizeText(Context ctx, Bitmap image) throws Exception;
        String name();
    }

    /** Decode result: text + ZXing format name (e.g. QR_CODE, EAN_13). */
    public static final class ScanResult {
        public final String text;
        public final String format;
        public ScanResult(String text, String format) {
            this.text = text == null ? "" : text;
            this.format = format == null ? "" : format;
        }
        public boolean found() { return !text.isEmpty(); }
    }

    // ==================================================================
    // Decoding (pure ZXing, usable from actions too)
    // ==================================================================

    private static MultiFormatReader reader() {
        MultiFormatReader r = new MultiFormatReader();
        Map<DecodeHintType, Object> hints =
                new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, EnumSet.of(
                BarcodeFormat.QR_CODE, BarcodeFormat.AZTEC,
                BarcodeFormat.DATA_MATRIX, BarcodeFormat.PDF_417,
                BarcodeFormat.EAN_13, BarcodeFormat.EAN_8,
                BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
                BarcodeFormat.CODE_128, BarcodeFormat.CODE_39,
                BarcodeFormat.CODE_93, BarcodeFormat.CODABAR,
                BarcodeFormat.ITF, BarcodeFormat.RSS_14));
        r.setHints(hints);
        return r;
    }

    /** Decode one bitmap; tries as-is, inverted, and 90°-rotated. */
    public static ScanResult decodeBitmap(Bitmap bitmap) {
        if (bitmap == null) return new ScanResult("", "");
        MultiFormatReader r = reader();
        ScanResult hit = tryDecode(r, bitmap, false);
        if (hit.found()) return hit;
        hit = tryDecode(r, bitmap, true);
        if (hit.found()) return hit;
        Bitmap rotated = rotate(bitmap, 90);
        if (rotated != null) {
            hit = tryDecode(r, rotated, false);
            if (hit.found()) return hit;
            hit = tryDecode(r, rotated, true);
            if (hit.found()) return hit;
        }
        return new ScanResult("", "");
    }

    private static ScanResult tryDecode(MultiFormatReader r, Bitmap bmp,
                                        boolean invert) {
        try {
            int w = bmp.getWidth(), h = bmp.getHeight();
            int[] pixels = new int[w * h];
            bmp.getPixels(pixels, 0, w, 0, 0, w, h);
            LuminanceSource src = new RGBLuminanceSource(w, h, pixels);
            if (invert) src = src.invert();
            Result res = r.decodeWithState(
                    new BinaryBitmap(new HybridBinarizer(src)));
            if (res != null && res.getText() != null)
                return new ScanResult(res.getText(),
                        res.getBarcodeFormat() == null ? ""
                                : res.getBarcodeFormat().name());
        } catch (Exception ignored) {
            // NotFound / checksum / format: caller tries next pass.
        } finally {
            r.reset();
        }
        return new ScanResult("", "");
    }

    private static Bitmap rotate(Bitmap bmp, float degrees) {
        try {
            Matrix m = new Matrix();
            m.postRotate(degrees);
            return Bitmap.createBitmap(bmp, 0, 0,
                    bmp.getWidth(), bmp.getHeight(), m, true);
        } catch (Exception e) { return null; }
    }

    /** Decode an image file, downsampling very large photos first. */
    public static ScanResult decodeFile(File file) {
        Bitmap bmp = loadDownsampled(file, 2048);
        return bmp == null ? new ScanResult("", "") : decodeBitmap(bmp);
    }

    public static ScanResult decodeUri(Context ctx, Uri uri) {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return new ScanResult("", "");
            Bitmap bmp = BitmapFactory.decodeStream(in);
            return decodeBitmap(downsample(bmp, 2048));
        } catch (Exception e) {
            return new ScanResult("", "");
        }
    }

    static Bitmap loadDownsampled(File file, int maxDim) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize(bounds.outWidth,
                    bounds.outHeight, maxDim);
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) { return null; }
    }

    private static Bitmap downsample(Bitmap bmp, int maxDim) {
        if (bmp == null) return null;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (Math.max(w, h) <= maxDim) return bmp;
        float scale = (float) maxDim / Math.max(w, h);
        try {
            return Bitmap.createScaledBitmap(bmp,
                    Math.max(1, Math.round(w * scale)),
                    Math.max(1, Math.round(h * scale)), true);
        } catch (Exception e) { return bmp; }
    }

    private static int sampleSize(int w, int h, int maxDim) {
        int size = 1;
        while (Math.max(w, h) / (size * 2) >= maxDim) size *= 2;
        return size;
    }

    /** Generate a QR bitmap (for display/share actions). */
    public static Bitmap encodeQr(String text, int sizePx) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(
                    text == null ? "" : text, BarcodeFormat.QR_CODE,
                    sizePx, sizePx);
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx,
                    Bitmap.Config.RGB_565);
            for (int x = 0; x < sizePx; x++)
                for (int y = 0; y < sizePx; y++)
                    bmp.setPixel(x, y, matrix.get(x, y)
                            ? 0xFF000000 : 0xFFFFFFFF);
            return bmp;
        } catch (Exception e) { return null; }
    }

    // ==================================================================
    // Scan activity (camera intent / gallery picker)
    // ==================================================================

    /**
     * Translucent trampoline. Extras: mode=camera (default)|gallery,
     * var=name of variable to receive the text (default scan_result).
     * Result intent carries SCAN_RESULT / SCAN_RESULT_FORMAT (ZXing
     * protocol names, so existing callers keep working).
     */
    public static class ScanActivity extends Activity {
        private File photoFile;
        private boolean launched;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            if (saved != null) {
                String path = saved.getString("photo_path");
                if (path != null) photoFile = new File(path);
                launched = saved.getBoolean("launched", false);
            }
            if (launched) return; // waiting for onActivityResult
            launched = true;
            String mode = getIntent().getStringExtra(EXTRA_MODE);
            if ("gallery".equalsIgnoreCase(mode == null ? "" : mode)) {
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.setType("image/*");
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(
                            Intent.createChooser(pick, "Pick barcode image"),
                            REQ_GALLERY);
                } catch (Exception e) { fail("No image picker available"); }
            } else {
                launchCamera();
            }
        }

        @Override protected void onSaveInstanceState(Bundle out) {
            super.onSaveInstanceState(out);
            out.putBoolean("launched", launched);
            if (photoFile != null)
                out.putString("photo_path", photoFile.getAbsolutePath());
        }

        private void launchCamera() {
            try {
                File dir = new File(getCacheDir(), "scan");
                dir.mkdirs();
                photoFile = new File(dir, "scan_" + System.currentTimeMillis()
                        + ".jpg");
                Uri uri = ScanFileProvider.uriFor(this, photoFile);
                Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                cam.putExtra(MediaStore.EXTRA_OUTPUT, uri);
                cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(cam, REQ_CAMERA);
            } catch (Exception e) {
                fail("No camera app available");
            }
        }

        @Override protected void onActivityResult(int request, int result,
                                                  Intent data) {
            super.onActivityResult(request, result, data);
            if (result != RESULT_OK) { finish(); return; }
            final Uri galleryUri = request == REQ_GALLERY && data != null
                    ? data.getData() : null;
            final Bitmap thumb = request == REQ_CAMERA && data != null
                    && data.getExtras() != null
                    ? (Bitmap) data.getExtras().get("data") : null;
            new Thread(() -> {
                ScanResult r = new ScanResult("", "");
                if (galleryUri != null) r = decodeUri(this, galleryUri);
                else if (photoFile != null && photoFile.exists()
                        && photoFile.length() > 0) r = decodeFile(photoFile);
                else if (thumb != null) r = decodeBitmap(thumb);
                final ScanResult found = r;
                runOnUiThread(() -> deliver(found));
            }, "mdauto-scan").start();
        }

        private void deliver(ScanResult r) {
            String var = getIntent().getStringExtra("var");
            if (var == null || var.trim().isEmpty()) var = "scan_result";
            if (!r.found()) {
                Toast.makeText(this, "MDAuto: no barcode found",
                        Toast.LENGTH_LONG).show();
                setResult(RESULT_CANCELED);
                finish();
                return;
            }
            Vars.set(this, var, r.text);
            Vars.set(this, "scan_result", r.text);
            Vars.set(this, "scan_format", r.format);
            Map<String, String> vars = new HashMap<>();
            vars.put("scan_result", r.text);
            vars.put("scan_format", r.format);
            vars.put("trigger_type", "barcode_scanned");
            vars.put("trigger_source", "scan");
            Engine.fireText(this, "barcode_scanned", r.text, vars);
            Intent out = new Intent();
            out.putExtra(EXTRA_RESULT, r.text);
            out.putExtra(EXTRA_FORMAT, r.format);
            setResult(RESULT_OK, out);
            Toast.makeText(this, "MDAuto: " + r.format + " " + r.text,
                    Toast.LENGTH_LONG).show();
            finish();
        }

        private void fail(String message) {
            Toast.makeText(this, "MDAuto: " + message,
                    Toast.LENGTH_LONG).show();
            setResult(RESULT_CANCELED);
            finish();
        }
    }

    // ==================================================================
    // Minimal FileProvider replacement (cache-dir files only)
    // ==================================================================

    /**
     * Serves files under cacheDir/scan via content://com.mdauto.scanfiles/
     * so the camera app can write a full-size photo without androidx
     * FileProvider. Read/write only through granted URI permissions;
     * path traversal outside the scan dir is rejected.
     */
    public static class ScanFileProvider extends ContentProvider {
        public static final String AUTHORITY = "com.mdauto.scanfiles";

        public static Uri uriFor(Context ctx, File file) {
            return new Uri.Builder().scheme("content")
                    .authority(AUTHORITY)
                    .appendPath(file.getName()).build();
        }

        private File resolve(Uri uri) throws FileNotFoundException {
            Context ctx = getContext();
            if (ctx == null) throw new FileNotFoundException("No context");
            File dir = new File(ctx.getCacheDir(), "scan");
            String name = uri.getLastPathSegment();
            if (name == null || name.contains("/") || name.contains(".."))
                throw new FileNotFoundException("Bad path");
            File f = new File(dir, name);
            try {
                if (!f.getCanonicalPath().startsWith(
                        dir.getCanonicalPath()))
                    throw new FileNotFoundException("Outside scan dir");
            } catch (java.io.IOException e) {
                throw new FileNotFoundException(e.getMessage());
            }
            return f;
        }

        @Override public boolean onCreate() { return true; }

        @Override public ParcelFileDescriptor openFile(Uri uri, String mode)
                throws FileNotFoundException {
            File f = resolve(uri);
            int flags = ParcelFileDescriptor.MODE_READ_ONLY;
            if (mode != null && mode.contains("w")) {
                flags = ParcelFileDescriptor.MODE_WRITE_ONLY
                        | ParcelFileDescriptor.MODE_CREATE
                        | ParcelFileDescriptor.MODE_TRUNCATE;
                File parent = f.getParentFile();
                if (parent != null) parent.mkdirs();
            }
            return ParcelFileDescriptor.open(f, flags);
        }

        @Override public String getType(Uri uri) { return "image/jpeg"; }

        @Override public Cursor query(Uri uri, String[] projection,
                String selection, String[] args, String sort) { return null; }

        @Override public Uri insert(Uri uri, ContentValues values) {
            return null;
        }

        @Override public int delete(Uri uri, String selection,
                                    String[] args) {
            try { return resolve(uri).delete() ? 1 : 0; }
            catch (Exception e) { return 0; }
        }

        @Override public int update(Uri uri, ContentValues values,
                String selection, String[] args) { return 0; }
    }

    /** Formats this build can decode, for UI/help text. */
    public static List<String> supportedFormats() {
        List<String> out = new ArrayList<>();
        for (BarcodeFormat f : new BarcodeFormat[]{
                BarcodeFormat.QR_CODE, BarcodeFormat.AZTEC,
                BarcodeFormat.DATA_MATRIX, BarcodeFormat.PDF_417,
                BarcodeFormat.EAN_13, BarcodeFormat.EAN_8,
                BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
                BarcodeFormat.CODE_128, BarcodeFormat.CODE_39,
                BarcodeFormat.CODE_93, BarcodeFormat.CODABAR,
                BarcodeFormat.ITF, BarcodeFormat.RSS_14})
            out.add(f.name());
        return out;
    }
}

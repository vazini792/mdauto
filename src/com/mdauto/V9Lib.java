package com.mdauto;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.palette.graphics.Palette;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderHeaderAware;
import com.opencsv.CSVWriter;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream;
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle;
import com.tom_roush.pdfbox.pdmodel.font.PDFont;
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font;
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font;
import com.tom_roush.pdfbox.text.PDFTextStripper;

import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPSClient;
import org.apache.commons.text.StringEscapeUtils;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

/**
 * MDAuto v9 library layer: real open-source libraries wired to macro
 * actions (see V9Engine for the action registry and
 * V9-LIBRARIES-NOTES.md for versions/licences/checksums).
 *
 * PDFBox-Android (Apache-2.0), JSch mwiede fork (BSD), Apache Commons
 * Net (Apache-2.0), Eclipse Paho MQTTv3 (EPL-1.0/EDL-1.0), OkHttp
 * WebSocket (Apache-2.0, already bundled), MPAndroidChart (Apache-2.0),
 * OpenCSV (Apache-2.0), usb-serial-for-android (MIT), jsoup (MIT),
 * JavaMail android-mail (CDDL-1.1/GPLv2+CE), AndroidX media3 /
 * palette / biometric (Apache-2.0), Apache Commons Text (Apache-2.0).
 * Image filters and the XLSX reader/writer are original MDAuto code.
 *
 * Blocking methods must run off the main thread (Engine does).
 * Original MDAuto code; no MacroDroid code/assets.
 */
public final class V9Lib {
    private V9Lib() {}

    private static Handler mainHandler() {
        return new Handler(Looper.getMainLooper());
    }

    static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }

    private static void ensureParent(File f) {
        File p = f.getParentFile();
        if (p != null && !p.exists()) p.mkdirs();
    }

    // ==================================================================
    // PDF (PDFBox-Android)
    // ==================================================================

    private static volatile boolean pdfInit = false;

    private static void initPdf(Context ctx) {
        if (!pdfInit) {
            synchronized (V9Lib.class) {
                if (!pdfInit) {
                    PDFBoxResourceLoader.init(ctx.getApplicationContext());
                    pdfInit = true;
                }
            }
        }
    }

    /**
     * Create a text PDF. Standard Helvetica covers Latin/WinAnsi text;
     * pass a TTF file (e.g. a Persian font) to embed it for fa/ar text.
     * Lines are wrapped crudely by character count; form feed starts a
     * new page.
     */
    public static String pdfCreate(Context ctx, File out, String title,
                                   String text, File ttfFont, float fontSize)
            throws Exception {
        initPdf(ctx);
        ensureParent(out);
        PDDocument doc = new PDDocument();
        try {
            PDFont font;
            if (ttfFont != null && ttfFont.exists()) {
                try (InputStream in = new FileInputStream(ttfFont)) {
                    font = PDType0Font.load(doc, in, true);
                }
            } else {
                font = PDType1Font.HELVETICA;
            }
            float size = fontSize > 0 ? fontSize : 12f;
            float leading = size * 1.45f;
            float margin = 48f;
            int maxChars = Math.max(20, (int) ((PDRectangle.A4.getWidth()
                    - 2 * margin) / (size * 0.52f)));
            List<String> lines = new ArrayList<>();
            if (title != null && !title.trim().isEmpty()) {
                lines.add(title.trim());
                lines.add("");
            }
            for (String raw : (text == null ? "" : text).split("\n", -1)) {
                if (raw.equals("\f")) { lines.add("\f"); continue; }
                String s = raw;
                while (s.length() > maxChars) {
                    int cut = s.lastIndexOf(' ', maxChars);
                    if (cut < maxChars / 2) cut = maxChars;
                    lines.add(s.substring(0, cut));
                    s = s.substring(cut).trim();
                }
                lines.add(s);
            }
            int pages = 0;
            int i = 0;
            while (i < lines.size() || pages == 0) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                pages++;
                float y = PDRectangle.A4.getHeight() - margin;
                try (PDPageContentStream cs =
                             new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, size);
                    cs.newLineAtOffset(margin, y);
                    boolean first = true;
                    while (i < lines.size()) {
                        String line = lines.get(i);
                        if (line.equals("\f")) { i++; break; }
                        if (y < margin + leading) break;
                        if (!first) cs.newLineAtOffset(0, -leading);
                        first = false;
                        // Standard fonts are WinAnsi-only: replace
                        // unencodable chars instead of crashing.
                        cs.showText(ttfFont != null ? line
                                : line.replaceAll("[^\\x20-\\xFF]", "?"));
                        y -= leading;
                        i++;
                    }
                    cs.endText();
                }
                if (i >= lines.size()) break;
            }
            if (title != null && !title.trim().isEmpty()) {
                PDDocumentInformation info = doc.getDocumentInformation();
                info.setTitle(title.trim());
                info.setCreator("MDAuto");
            }
            doc.save(out);
            return "PDF created: " + out.getAbsolutePath()
                    + " (" + pages + " pages, " + out.length() + " bytes)";
        } finally {
            doc.close();
        }
    }

    /** Extract text; page range 1-based, 0 = all. */
    public static String pdfExtractText(Context ctx, File in, int fromPage,
                                        int toPage, String password)
            throws Exception {
        initPdf(ctx);
        PDDocument doc = (password == null || password.isEmpty())
                ? PDDocument.load(in) : PDDocument.load(in, password);
        try {
            PDFTextStripper stripper = new PDFTextStripper();
            if (fromPage > 0) stripper.setStartPage(fromPage);
            if (toPage > 0) stripper.setEndPage(toPage);
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        } finally {
            doc.close();
        }
    }

    public static String pdfInfo(Context ctx, File in, String password)
            throws Exception {
        initPdf(ctx);
        PDDocument doc = (password == null || password.isEmpty())
                ? PDDocument.load(in) : PDDocument.load(in, password);
        try {
            PDDocumentInformation info = doc.getDocumentInformation();
            JSONObject o = new JSONObject();
            o.put("pages", doc.getNumberOfPages());
            o.put("title", nullToEmpty(info.getTitle()));
            o.put("author", nullToEmpty(info.getAuthor()));
            o.put("creator", nullToEmpty(info.getCreator()));
            o.put("producer", nullToEmpty(info.getProducer()));
            o.put("subject", nullToEmpty(info.getSubject()));
            o.put("keywords", nullToEmpty(info.getKeywords()));
            o.put("encrypted", doc.isEncrypted());
            o.put("version", doc.getVersion());
            o.put("bytes", in.length());
            return o.toString();
        } finally {
            doc.close();
        }
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }

    // ==================================================================
    // SSH (JSch, mwiede fork)
    // ==================================================================

    public static final class SshResult {
        public int exit = -1;
        public String output = "";
    }

    /**
     * Run one command over SSH. password may be empty when keyFile is
     * given. strictHostKey=false accepts any host key (documented
     * trade-off for LAN automation; default in the action is off only
     * when the user leaves it unset, mirroring common macro use).
     */
    public static SshResult sshExec(String host, int port, String user,
                                    String password, File keyFile,
                                    String command, boolean strictHostKey,
                                    int timeoutSec) throws Exception {
        JSch jsch = new JSch();
        if (keyFile != null && keyFile.exists()) {
            if (password != null && !password.isEmpty())
                jsch.addIdentity(keyFile.getAbsolutePath(), password);
            else
                jsch.addIdentity(keyFile.getAbsolutePath());
        }
        Session session = jsch.getSession(user, host, port > 0 ? port : 22);
        if (keyFile == null && password != null) session.setPassword(password);
        Properties config = new Properties();
        config.put("StrictHostKeyChecking", strictHostKey ? "yes" : "no");
        session.setConfig(config);
        int timeoutMs = Math.max(3, timeoutSec) * 1000;
        session.connect(timeoutMs);
        try {
            ChannelExec channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            channel.setInputStream(null);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ByteArrayOutputStream err = new ByteArrayOutputStream();
            channel.setOutputStream(out);
            channel.setErrStream(err);
            channel.connect(timeoutMs);
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (!channel.isClosed()
                    && System.currentTimeMillis() < deadline) {
                Thread.sleep(50);
            }
            SshResult r = new SshResult();
            r.exit = channel.getExitStatus();
            String o = out.toString("UTF-8");
            String e = err.toString("UTF-8");
            r.output = (o + (e.isEmpty() ? "" : (o.isEmpty() ? "" : "\n") + e))
                    .trim();
            channel.disconnect();
            return r;
        } finally {
            session.disconnect();
        }
    }

    // ==================================================================
    // FTP / FTPS (Apache Commons Net)
    // ==================================================================

    /** mode: upload | download | list | delete | mkdir */
    public static String ftpTransfer(String host, int port, String user,
                                     String password, boolean ftps,
                                     boolean passive, String mode,
                                     String remotePath, File localFile)
            throws Exception {
        FTPClient ftp = ftps ? new FTPSClient() : new FTPClient();
        ftp.setConnectTimeout(15000);
        ftp.setDataTimeout(30000);
        ftp.connect(host, port > 0 ? port : (ftps ? 990 : 21));
        try {
            if (!ftp.login(user == null || user.isEmpty() ? "anonymous" : user,
                    password == null ? "" : password)) {
                throw new IOException("FTP login failed: "
                        + ftp.getReplyString().trim());
            }
            if (ftp instanceof FTPSClient) {
                ((FTPSClient) ftp).execPBSZ(0);
                ((FTPSClient) ftp).execPROT("P");
            }
            if (passive) ftp.enterLocalPassiveMode();
            else ftp.enterLocalActiveMode();
            ftp.setFileType(FTP.BINARY_FILE_TYPE);
            String m = mode == null ? "list" : mode.trim().toLowerCase(Locale.US);
            if (m.equals("upload")) {
                ensureParent(localFile);
                String dir = parentPath(remotePath);
                if (!dir.isEmpty()) ftp.makeDirectory(dir);
                try (InputStream in = new FileInputStream(localFile)) {
                    if (!ftp.storeFile(remotePath, in))
                        throw new IOException("FTP upload failed: "
                                + ftp.getReplyString().trim());
                }
                return "Uploaded " + localFile.getName() + " -> " + remotePath
                        + " (" + localFile.length() + " bytes)";
            } else if (m.equals("download")) {
                ensureParent(localFile);
                try (OutputStream out = new FileOutputStream(localFile)) {
                    if (!ftp.retrieveFile(remotePath, out))
                        throw new IOException("FTP download failed: "
                                + ftp.getReplyString().trim());
                }
                return "Downloaded " + remotePath + " -> "
                        + localFile.getAbsolutePath()
                        + " (" + localFile.length() + " bytes)";
            } else if (m.equals("delete")) {
                boolean ok = ftp.deleteFile(remotePath);
                return ok ? "Deleted " + remotePath
                        : "Delete failed: " + ftp.getReplyString().trim();
            } else if (m.equals("mkdir")) {
                boolean ok = ftp.makeDirectory(remotePath);
                return ok ? "Created directory " + remotePath
                        : "mkdir: " + ftp.getReplyString().trim();
            } else {
                FTPFile[] files = ftp.listFiles(
                        remotePath == null || remotePath.isEmpty()
                                ? "." : remotePath);
                StringBuilder sb = new StringBuilder();
                for (FTPFile f : files) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(f.isDirectory() ? "[dir] " : "")
                      .append(f.getName())
                      .append(f.isDirectory() ? "" : " (" + f.getSize() + ")");
                }
                return sb.length() == 0 ? "(empty)" : sb.toString();
            }
        } finally {
            try { ftp.logout(); } catch (Exception ignored) {}
            try { ftp.disconnect(); } catch (Exception ignored) {}
        }
    }

    private static String parentPath(String p) {
        if (p == null) return "";
        int i = p.lastIndexOf('/');
        return i > 0 ? p.substring(0, i) : "";
    }

    // ==================================================================
    // MQTT (Eclipse Paho MQTTv3) — QoS / retained / TLS beyond the
    // hand-rolled QoS-0 publish in V4 and subscribe trigger in V5.
    // brokerUri: tcp://host:1883 or ssl://host:8883
    // ==================================================================

    private static MqttClient mqttConnect(String brokerUri, String clientId,
                                          String user, String password)
            throws Exception {
        String cid = (clientId == null || clientId.trim().isEmpty())
                ? "mdauto-" + Long.toHexString(System.currentTimeMillis())
                : clientId.trim();
        MqttClient client = new MqttClient(brokerUri, cid,
                new MemoryPersistence());
        MqttConnectOptions opts = new MqttConnectOptions();
        opts.setCleanSession(true);
        opts.setConnectionTimeout(15);
        opts.setKeepAliveInterval(30);
        if (user != null && !user.isEmpty()) {
            opts.setUserName(user);
            opts.setPassword(password == null ? new char[0]
                    : password.toCharArray());
        }
        client.connect(opts);
        return client;
    }

    public static String mqttPublish(String brokerUri, String clientId,
                                     String user, String password,
                                     String topic, String payload,
                                     int qos, boolean retained)
            throws Exception {
        MqttClient client = mqttConnect(brokerUri, clientId, user, password);
        try {
            MqttMessage msg = new MqttMessage(
                    payload.getBytes(StandardCharsets.UTF_8));
            msg.setQos(Math.max(0, Math.min(2, qos)));
            msg.setRetained(retained);
            client.publish(topic, msg);
            return "MQTT published to " + topic + " (QoS " + msg.getQos()
                    + (retained ? ", retained" : "") + ", "
                    + msg.getPayload().length + " bytes)";
        } finally {
            try { client.disconnect(2000); } catch (Exception ignored) {}
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    /** Subscribe and wait for the first matching message. Returns
     *  payload, or null on timeout. */
    public static String mqttWaitMessage(String brokerUri, String clientId,
                                         String user, String password,
                                         String topic, int qos,
                                         int timeoutSec) throws Exception {
        MqttClient client = mqttConnect(brokerUri, clientId, user, password);
        try {
            final String[] holder = {null};
            final CountDownLatch latch = new CountDownLatch(1);
            client.setCallback(new MqttCallback() {
                @Override public void connectionLost(Throwable cause) {
                    latch.countDown();
                }
                @Override public void messageArrived(String t,
                        MqttMessage message) {
                    holder[0] = new String(message.getPayload(),
                            StandardCharsets.UTF_8);
                    latch.countDown();
                }
                @Override public void deliveryComplete(
                        IMqttDeliveryToken token) {}
            });
            client.subscribe(topic, Math.max(0, Math.min(2, qos)));
            latch.await(Math.max(1, timeoutSec), TimeUnit.SECONDS);
            return holder[0];
        } finally {
            try { client.disconnect(2000); } catch (Exception ignored) {}
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    // ==================================================================
    // WebSocket (OkHttp, already bundled — no extra library needed)
    // ==================================================================

    private static final OkHttpClient WS_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build();

    /** Connect, send one message, optionally wait for first reply. */
    public static String websocketSend(String url, String message,
                                       Map<String, String> headers,
                                       int waitReplySec) throws Exception {
        final String[] reply = {null};
        final String[] error = {null};
        final CountDownLatch opened = new CountDownLatch(1);
        final CountDownLatch replied = new CountDownLatch(1);
        Request.Builder rb = new Request.Builder().url(url);
        if (headers != null) for (Map.Entry<String, String> e
                : headers.entrySet()) rb.header(e.getKey(), e.getValue());
        WebSocket ws = WS_CLIENT.newWebSocket(rb.build(),
                new WebSocketListener() {
                    @Override public void onOpen(WebSocket webSocket,
                                                 Response response) {
                        opened.countDown();
                    }
                    @Override public void onMessage(WebSocket webSocket,
                                                    String text) {
                        reply[0] = text;
                        replied.countDown();
                    }
                    @Override public void onMessage(WebSocket webSocket,
                                                    ByteString bytes) {
                        reply[0] = bytes.utf8();
                        replied.countDown();
                    }
                    @Override public void onFailure(WebSocket webSocket,
                            Throwable t, Response response) {
                        error[0] = String.valueOf(t.getMessage());
                        opened.countDown();
                        replied.countDown();
                    }
                });
        try {
            if (!opened.await(15, TimeUnit.SECONDS))
                throw new IOException("WebSocket connect timeout");
            if (error[0] != null)
                throw new IOException("WebSocket: " + error[0]);
            ws.send(message);
            if (waitReplySec > 0) {
                replied.await(waitReplySec, TimeUnit.SECONDS);
                if (error[0] != null && reply[0] == null)
                    throw new IOException("WebSocket: " + error[0]);
            }
            return reply[0];
        } finally {
            ws.close(1000, "done");
        }
    }

    /** Listen for up to seconds, collecting messages (newline-joined). */
    public static String websocketListen(String url,
                                         Map<String, String> headers,
                                         int seconds, int maxMessages)
            throws Exception {
        final List<String> messages = new ArrayList<>();
        final String[] error = {null};
        final CountDownLatch done = new CountDownLatch(1);
        Request.Builder rb = new Request.Builder().url(url);
        if (headers != null) for (Map.Entry<String, String> e
                : headers.entrySet()) rb.header(e.getKey(), e.getValue());
        WebSocket ws = WS_CLIENT.newWebSocket(rb.build(),
                new WebSocketListener() {
                    @Override public void onMessage(WebSocket webSocket,
                                                    String text) {
                        synchronized (messages) {
                            messages.add(text);
                            if (maxMessages > 0
                                    && messages.size() >= maxMessages)
                                done.countDown();
                        }
                    }
                    @Override public void onMessage(WebSocket webSocket,
                                                    ByteString bytes) {
                        onMessage(webSocket, bytes.utf8());
                    }
                    @Override public void onFailure(WebSocket webSocket,
                            Throwable t, Response response) {
                        error[0] = String.valueOf(t.getMessage());
                        done.countDown();
                    }
                    @Override public void onClosed(WebSocket webSocket,
                                                   int code, String reason) {
                        done.countDown();
                    }
                });
        try {
            done.await(Math.max(1, seconds), TimeUnit.SECONDS);
            synchronized (messages) {
                if (messages.isEmpty() && error[0] != null)
                    throw new IOException("WebSocket: " + error[0]);
                StringBuilder sb = new StringBuilder();
                for (String m : messages) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(m);
                }
                return sb.toString();
            }
        } finally {
            ws.close(1000, "done");
        }
    }

    // ==================================================================
    // Charts (MPAndroidChart) — multi-series bar/line/pie to PNG.
    // The simple own-Canvas create_chart action in V5 remains.
    // ==================================================================

    private static final int[] CHART_COLORS = {
            0xFF3F51B5, 0xFFE91E63, 0xFF009688, 0xFFFF9800,
            0xFF9C27B0, 0xFF4CAF50, 0xFFF44336, 0xFF03A9F4};

    /** series: name -> values aligned with labels. Runs on main thread
     *  internally (chart views), blocks caller until PNG is written. */
    public static String renderChart(final Context ctx, final String type,
            final String title, final List<String> labels,
            final LinkedHashMap<String, List<Float>> series,
            final File out, final int width, final int height)
            throws Exception {
        ensureParent(out);
        final String[] result = {null};
        final Exception[] failure = {null};
        final CountDownLatch latch = new CountDownLatch(1);
        mainHandler().post(() -> {
            try {
                Context app = ctx.getApplicationContext();
                Bitmap bmp = Bitmap.createBitmap(width, height,
                        Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                canvas.drawColor(Color.WHITE);
                String t = type == null ? "bar"
                        : type.trim().toLowerCase(Locale.US);
                int si = 0;
                if (t.equals("pie")) {
                    PieChart chart = new PieChart(app);
                    List<PieEntry> entries = new ArrayList<>();
                    List<Float> vals = series.isEmpty()
                            ? new ArrayList<Float>()
                            : series.values().iterator().next();
                    for (int i = 0; i < vals.size(); i++) {
                        String lab = i < labels.size() ? labels.get(i) : "";
                        entries.add(new PieEntry(vals.get(i), lab));
                    }
                    PieDataSet set = new PieDataSet(entries,
                            title == null ? "" : title);
                    List<Integer> colors = new ArrayList<>();
                    for (int i = 0; i < entries.size(); i++)
                        colors.add(CHART_COLORS[i % CHART_COLORS.length]);
                    set.setColors(colors);
                    set.setValueTextSize(13f);
                    chart.setData(new PieData(set));
                    chart.setCenterText(title == null ? "" : title);
                    chart.getDescription().setEnabled(false);
                    chart.getLegend().setEnabled(true);
                    drawChart(chart, canvas, width, height);
                } else if (t.equals("line")) {
                    LineChart chart = new LineChart(app);
                    LineData data = new LineData();
                    for (Map.Entry<String, List<Float>> e
                            : series.entrySet()) {
                        List<Entry> entries = new ArrayList<>();
                        for (int i = 0; i < e.getValue().size(); i++)
                            entries.add(new Entry(i, e.getValue().get(i)));
                        LineDataSet set = new LineDataSet(entries, e.getKey());
                        int color = CHART_COLORS[si++ % CHART_COLORS.length];
                        set.setColor(color);
                        set.setCircleColor(color);
                        set.setLineWidth(2.5f);
                        set.setCircleRadius(4f);
                        set.setValueTextSize(11f);
                        data.addDataSet(set);
                    }
                    chart.setData(data);
                    styleAxes(chart, labels, title);
                    drawChart(chart, canvas, width, height);
                } else {
                    BarChart chart = new BarChart(app);
                    BarData data = new BarData();
                    for (Map.Entry<String, List<Float>> e
                            : series.entrySet()) {
                        List<BarEntry> entries = new ArrayList<>();
                        for (int i = 0; i < e.getValue().size(); i++)
                            entries.add(new BarEntry(i, e.getValue().get(i)));
                        BarDataSet set = new BarDataSet(entries, e.getKey());
                        set.setColor(CHART_COLORS[si++ % CHART_COLORS.length]);
                        set.setValueTextSize(11f);
                        data.addDataSet(set);
                    }
                    if (series.size() > 1) {
                        float groupSpace = 0.3f;
                        float barSpace = 0.05f;
                        float barWidth = (1f - groupSpace) / series.size()
                                - barSpace;
                        data.setBarWidth(barWidth);
                        chart.getXAxis().setAxisMinimum(0f);
                        chart.getXAxis().setAxisMaximum(labels.size());
                        chart.groupBars(0f, groupSpace, barSpace);
                    }
                    chart.setData(data);
                    styleAxes(chart, labels, title);
                    drawChart(chart, canvas, width, height);
                }
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                bmp.recycle();
                result[0] = "Chart saved: " + out.getAbsolutePath()
                        + " (" + width + "x" + height + ", "
                        + out.length() + " bytes)";
            } catch (Exception e) {
                failure[0] = e;
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS))
            throw new IOException("Chart render timeout");
        if (failure[0] != null) throw failure[0];
        return result[0];
    }

    private static void styleAxes(
            com.github.mikephil.charting.charts.BarLineChartBase<?> chart,
            List<String> labels, String title) {
        chart.getDescription().setEnabled(title != null && !title.isEmpty());
        if (title != null) chart.getDescription().setText(title);
        chart.getDescription().setTextSize(14f);
        chart.getXAxis().setValueFormatter(
                new IndexAxisValueFormatter(labels));
        chart.getXAxis().setGranularity(1f);
        chart.getXAxis().setLabelCount(Math.max(1, labels.size()));
        chart.getAxisRight().setEnabled(false);
        chart.getLegend().setVerticalAlignment(
                Legend.LegendVerticalAlignment.BOTTOM);
        chart.setExtraOffsets(8f, 8f, 8f, 8f);
    }

    private static void drawChart(android.view.View chart, Canvas canvas,
                                  int width, int height) {
        chart.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width,
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height,
                        android.view.View.MeasureSpec.EXACTLY));
        chart.layout(0, 0, width, height);
        chart.draw(canvas);
    }

    // ==================================================================
    // CSV (OpenCSV) + XLSX (own minimal reader/writer: an .xlsx is a
    // zip of XML; writing inline strings/numbers and reading
    // shared-strings sheets covers macro-generated spreadsheets
    // without Apache POI's multi-megabyte closure).
    // ==================================================================

    public static List<String[]> csvRead(File in, char separator)
            throws Exception {
        List<String[]> rows = new ArrayList<>();
        com.opencsv.CSVParser parser = new com.opencsv.CSVParserBuilder()
                .withSeparator(separator).build();
        try (CSVReader reader = new com.opencsv.CSVReaderBuilder(
                new FileReader(in)).withCSVParser(parser).build()) {
            String[] row;
            while ((row = reader.readNext()) != null) rows.add(row);
        }
        return rows;
    }

    public static void csvWrite(File out, List<String[]> rows,
                                char separator) throws Exception {
        ensureParent(out);
        try (CSVWriter writer = new CSVWriter(new FileWriter(out),
                separator, CSVWriter.DEFAULT_QUOTE_CHARACTER,
                CSVWriter.DEFAULT_ESCAPE_CHARACTER,
                CSVWriter.DEFAULT_LINE_END)) {
            writer.writeAll(rows);
        }
    }

    /** Header-aware CSV -> JSON array of objects. */
    public static String csvToJson(File in, char separator) throws Exception {
        com.opencsv.CSVParser parser = new com.opencsv.CSVParserBuilder()
                .withSeparator(separator).build();
        JSONArray arr = new JSONArray();
        try (CSVReaderHeaderAware reader =
                     new com.opencsv.CSVReaderHeaderAwareBuilder(
                             new FileReader(in))
                             .withCSVParser(parser).build()) {
            Map<String, String> row;
            while ((row = reader.readMap()) != null) {
                JSONObject o = new JSONObject();
                for (Map.Entry<String, String> e : row.entrySet())
                    o.put(e.getKey(), e.getValue() == null ? "" : e.getValue());
                arr.put(o);
            }
        }
        return arr.toString();
    }

    public static void xlsxWrite(File out, List<String[]> rows)
            throws Exception {
        ensureParent(out);
        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
             .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/"
                     + "spreadsheetml/2006/main\"><sheetData>");
        for (int r = 0; r < rows.size(); r++) {
            sheet.append("<row r=\"").append(r + 1).append("\">");
            String[] row = rows.get(r);
            for (int c = 0; c < row.length; c++) {
                String v = row[c] == null ? "" : row[c];
                String ref = colName(c) + (r + 1);
                if (isNumber(v)) {
                    sheet.append("<c r=\"").append(ref).append("\"><v>")
                         .append(v.trim()).append("</v></c>");
                } else if (!v.isEmpty()) {
                    sheet.append("<c r=\"").append(ref)
                         .append("\" t=\"inlineStr\"><is><t>")
                         .append(xmlEscape(v)).append("</t></is></c>");
                }
            }
            sheet.append("</row>");
        }
        sheet.append("</sheetData></worksheet>");
        try (ZipOutputStream zip = new ZipOutputStream(
                new FileOutputStream(out))) {
            zipEntry(zip, "[Content_Types].xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/"
                    + "package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/"
                    + "vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/"
                    + "xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType="
                    + "\"application/vnd.openxmlformats-officedocument."
                    + "spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" "
                    + "ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "</Types>");
            zipEntry(zip, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats"
                    + ".org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/relationships/"
                    + "officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            zipEntry(zip, "xl/workbook.xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/"
                    + "spreadsheetml/2006/main\" xmlns:r=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"MDAuto\" sheetId=\"1\" "
                    + "r:id=\"rId1\"/></sheets></workbook>");
            zipEntry(zip, "xl/_rels/workbook.xml.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats"
                    + ".org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/relationships/"
                    + "worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "</Relationships>");
            zipEntry(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        }
    }

    public static List<String[]> xlsxRead(File in) throws Exception {
        List<String> shared = new ArrayList<>();
        List<String[]> rows = new ArrayList<>();
        try (ZipFile zip = new ZipFile(in)) {
            ZipEntry ss = zip.getEntry("xl/sharedStrings.xml");
            if (ss != null) {
                try (InputStream is = zip.getInputStream(ss)) {
                    XmlPullParser p = newPullParser(is);
                    StringBuilder cur = null;
                    int ev;
                    while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
                        if (ev == XmlPullParser.START_TAG
                                && p.getName().equals("si")) {
                            cur = new StringBuilder();
                        } else if (ev == XmlPullParser.TEXT && cur != null) {
                            cur.append(p.getText());
                        } else if (ev == XmlPullParser.END_TAG
                                && p.getName().equals("si") && cur != null) {
                            shared.add(cur.toString());
                            cur = null;
                        }
                    }
                }
            }
            ZipEntry sheetEntry = zip.getEntry("xl/worksheets/sheet1.xml");
            if (sheetEntry == null) {
                java.util.Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    if (e.getName().startsWith("xl/worksheets/")
                            && e.getName().endsWith(".xml")) {
                        sheetEntry = e;
                        break;
                    }
                }
            }
            if (sheetEntry == null)
                throw new IOException("No worksheet in " + in.getName());
            try (InputStream is = zip.getInputStream(sheetEntry)) {
                XmlPullParser p = newPullParser(is);
                List<String> row = null;
                String cellType = null;
                int cellCol = -1;
                StringBuilder text = null;
                int ev;
                while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG) {
                        String n = p.getName();
                        if (n.equals("row")) {
                            row = new ArrayList<>();
                        } else if (n.equals("c") && row != null) {
                            cellType = p.getAttributeValue(null, "t");
                            String ref = p.getAttributeValue(null, "r");
                            cellCol = ref == null ? row.size()
                                    : colIndex(ref);
                            text = new StringBuilder();
                        }
                    } else if (ev == XmlPullParser.TEXT && text != null) {
                        text.append(p.getText());
                    } else if (ev == XmlPullParser.END_TAG
                            && p.getName().equals("c") && row != null) {
                        String v = text == null ? "" : text.toString();
                        if ("s".equals(cellType)) {
                            try {
                                int idx = Integer.parseInt(v.trim());
                                v = idx >= 0 && idx < shared.size()
                                        ? shared.get(idx) : "";
                            } catch (Exception ignored) { v = ""; }
                        }
                        while (row.size() <= cellCol) row.add("");
                        row.set(cellCol, v);
                        text = null;
                        cellType = null;
                    } else if (ev == XmlPullParser.END_TAG
                            && p.getName().equals("row") && row != null) {
                        rows.add(row.toArray(new String[0]));
                        row = null;
                    }
                }
            }
        }
        return rows;
    }

    private static XmlPullParser newPullParser(InputStream in)
            throws Exception {
        XmlPullParser p = android.util.Xml.newPullParser();
        p.setInput(in, "UTF-8");
        return p;
    }

    private static void zipEntry(ZipOutputStream zip, String name,
                                 String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String colName(int col) {
        StringBuilder sb = new StringBuilder();
        int c = col;
        do {
            sb.insert(0, (char) ('A' + c % 26));
            c = c / 26 - 1;
        } while (c >= 0);
        return sb.toString();
    }

    private static int colIndex(String ref) {
        int col = 0;
        for (int i = 0; i < ref.length(); i++) {
            char ch = ref.charAt(i);
            if (ch < 'A' || ch > 'Z') break;
            col = col * 26 + (ch - 'A' + 1);
        }
        return Math.max(0, col - 1);
    }

    private static boolean isNumber(String v) {
        if (v == null || v.trim().isEmpty()) return false;
        try {
            Double.parseDouble(v.trim());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String xmlEscape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static String rowsToText(List<String[]> rows, int maxRows) {
        StringBuilder sb = new StringBuilder();
        int n = Math.min(rows.size(), maxRows > 0 ? maxRows : rows.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append('\n');
            sb.append(joinRow(rows.get(i)));
        }
        return sb.toString();
    }

    public static String joinRow(String[] row) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < row.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(row[i] == null ? "" : row[i]);
        }
        return sb.toString();
    }

    /** Parse "a,b,c" lines into rows (simple split; quoted commas in
     *  macro text should go through a CSV file + csv_read instead). */
    public static List<String[]> parseRows(String text) {
        List<String[]> rows = new ArrayList<>();
        if (text == null) return rows;
        for (String line : text.split("\n", -1)) {
            if (line.trim().isEmpty() && rows.isEmpty()) continue;
            rows.add(line.split(",", -1));
        }
        while (!rows.isEmpty()
                && joinRow(rows.get(rows.size() - 1)).trim().isEmpty())
            rows.remove(rows.size() - 1);
        return rows;
    }

    // ==================================================================
    // USB serial (usb-serial-for-android)
    // ==================================================================

    public static String usbSerialList(Context ctx) {
        UsbManager manager = (UsbManager) ctx.getSystemService(
                Context.USB_SERVICE);
        if (manager == null) return "USB not available";
        List<UsbSerialDriver> drivers =
                UsbSerialProber.getDefaultProber().findAllDrivers(manager);
        if (drivers.isEmpty()) return "No USB serial devices found";
        StringBuilder sb = new StringBuilder();
        for (UsbSerialDriver d : drivers) {
            UsbDevice dev = d.getDevice();
            if (sb.length() > 0) sb.append('\n');
            sb.append(String.format(Locale.US, "%04x:%04x ",
                    dev.getVendorId(), dev.getProductId()))
              .append(dev.getProductName() == null ? ""
                      : dev.getProductName())
              .append(" ports=").append(d.getPorts().size())
              .append(manager.hasPermission(dev)
                      ? " (permission granted)" : " (no permission)");
        }
        return sb.toString();
    }

    /**
     * Send text to the first USB serial port and optionally read a
     * reply. Requests USB permission via a dynamic receiver when not
     * yet granted (system dialog; waits up to 30 s for the user).
     */
    public static String usbSerialSend(Context ctx, int baudRate,
                                       String data, int readMillis)
            throws Exception {
        UsbManager manager = (UsbManager) ctx.getSystemService(
                Context.USB_SERVICE);
        if (manager == null) throw new IOException("USB not available");
        List<UsbSerialDriver> drivers =
                UsbSerialProber.getDefaultProber().findAllDrivers(manager);
        if (drivers.isEmpty())
            throw new IOException("No USB serial devices found");
        UsbSerialDriver driver = drivers.get(0);
        UsbDevice device = driver.getDevice();
        if (!manager.hasPermission(device)) {
            requestUsbPermission(ctx, manager, device);
        }
        UsbDeviceConnection connection = manager.openDevice(device);
        if (connection == null)
            throw new IOException("Could not open USB device "
                    + "(permission denied?)");
        UsbSerialPort port = driver.getPorts().get(0);
        try {
            port.open(connection);
            port.setParameters(baudRate > 0 ? baudRate : 9600, 8,
                    UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
            byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
            port.write(bytes, 2000);
            String reply = "";
            if (readMillis > 0) {
                byte[] buf = new byte[4096];
                int n = port.read(buf, readMillis);
                if (n > 0) reply = new String(buf, 0, n,
                        StandardCharsets.UTF_8);
            }
            return reply;
        } finally {
            try { port.close(); } catch (Exception ignored) {}
            connection.close();
        }
    }

    private static void requestUsbPermission(Context ctx,
            UsbManager manager, UsbDevice device) throws Exception {
        final String action = "com.mdauto.USB_PERMISSION";
        final boolean[] granted = {false};
        final CountDownLatch latch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                granted[0] = intent.getBooleanExtra(
                        UsbManager.EXTRA_PERMISSION_GRANTED, false);
                latch.countDown();
            }
        };
        IntentFilter filter = new IntentFilter(action);
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            ctx.registerReceiver(receiver, filter);
        }
        try {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31
                            ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 0,
                    new Intent(action), flags);
            manager.requestPermission(device, pi);
            if (!latch.await(30, TimeUnit.SECONDS) || !granted[0])
                throw new IOException("USB permission not granted");
        } finally {
            try { ctx.unregisterReceiver(receiver); }
            catch (Exception ignored) {}
        }
    }

    // ==================================================================
    // Image filters (original MDAuto code; ColorMatrix + convolution)
    // ==================================================================

    /**
     * Apply a filter chain like "grayscale", "sepia", "blur:3",
     * "brightness:20", "contrast:1.2", "resize:800x600",
     * "rotate:90", "flip:h", "crop:0,0,400,300", "sharpen",
     * "invert", joined with '+'.
     */
    public static String imageFilter(File in, File out, String chain)
            throws Exception {
        Bitmap bmp = BitmapFactory.decodeFile(in.getAbsolutePath());
        if (bmp == null) throw new IOException("Cannot decode image: "
                + in.getName());
        for (String step : chain.split("\\+")) {
            String s = step.trim().toLowerCase(Locale.US);
            if (s.isEmpty()) continue;
            String arg = "";
            int colon = s.indexOf(':');
            if (colon > 0) {
                arg = s.substring(colon + 1).trim();
                s = s.substring(0, colon).trim();
            }
            Bitmap next;
            switch (s) {
                case "grayscale": case "gray": case "grey": {
                    ColorMatrix m = new ColorMatrix();
                    m.setSaturation(0f);
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "sepia": {
                    ColorMatrix m = new ColorMatrix(new float[]{
                            0.393f, 0.769f, 0.189f, 0, 0,
                            0.349f, 0.686f, 0.168f, 0, 0,
                            0.272f, 0.534f, 0.131f, 0, 0,
                            0, 0, 0, 1, 0});
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "invert": {
                    ColorMatrix m = new ColorMatrix(new float[]{
                            -1, 0, 0, 0, 255,
                            0, -1, 0, 0, 255,
                            0, 0, -1, 0, 255,
                            0, 0, 0, 1, 0});
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "brightness": {
                    float v = parseFloat(arg, 20f);
                    ColorMatrix m = new ColorMatrix(new float[]{
                            1, 0, 0, 0, v,
                            0, 1, 0, 0, v,
                            0, 0, 1, 0, v,
                            0, 0, 0, 1, 0});
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "contrast": {
                    float c = parseFloat(arg, 1.2f);
                    float t = (1f - c) / 2f * 255f;
                    ColorMatrix m = new ColorMatrix(new float[]{
                            c, 0, 0, 0, t,
                            0, c, 0, 0, t,
                            0, 0, c, 0, t,
                            0, 0, 0, 1, 0});
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "saturation": {
                    ColorMatrix m = new ColorMatrix();
                    m.setSaturation(parseFloat(arg, 1.5f));
                    next = applyMatrix(bmp, m);
                    break;
                }
                case "blur": {
                    int radius = (int) parseFloat(arg, 3f);
                    next = boxBlur(bmp, Math.max(1, Math.min(25, radius)));
                    break;
                }
                case "sharpen": {
                    next = convolve(bmp, new float[]{
                            0, -1, 0, -1, 5, -1, 0, -1, 0});
                    break;
                }
                case "resize": {
                    int w = bmp.getWidth(), h = bmp.getHeight();
                    if (arg.contains("x")) {
                        String[] wh = arg.split("x");
                        w = (int) parseFloat(wh[0], w);
                        h = wh.length > 1 ? (int) parseFloat(wh[1], h) : h;
                    } else if (arg.endsWith("%")) {
                        float pct = parseFloat(
                                arg.substring(0, arg.length() - 1), 50f) / 100f;
                        w = Math.max(1, Math.round(w * pct));
                        h = Math.max(1, Math.round(h * pct));
                    }
                    next = Bitmap.createScaledBitmap(bmp,
                            Math.max(1, w), Math.max(1, h), true);
                    break;
                }
                case "rotate": {
                    Matrix m = new Matrix();
                    m.postRotate(parseFloat(arg, 90f));
                    next = Bitmap.createBitmap(bmp, 0, 0,
                            bmp.getWidth(), bmp.getHeight(), m, true);
                    break;
                }
                case "flip": {
                    Matrix m = new Matrix();
                    if (arg.startsWith("v")) m.postScale(1, -1);
                    else m.postScale(-1, 1);
                    next = Bitmap.createBitmap(bmp, 0, 0,
                            bmp.getWidth(), bmp.getHeight(), m, true);
                    break;
                }
                case "crop": {
                    String[] p = arg.split(",");
                    int x = p.length > 0 ? (int) parseFloat(p[0], 0) : 0;
                    int y = p.length > 1 ? (int) parseFloat(p[1], 0) : 0;
                    int w = p.length > 2 ? (int) parseFloat(p[2],
                            bmp.getWidth()) : bmp.getWidth();
                    int h = p.length > 3 ? (int) parseFloat(p[3],
                            bmp.getHeight()) : bmp.getHeight();
                    x = Math.max(0, Math.min(x, bmp.getWidth() - 1));
                    y = Math.max(0, Math.min(y, bmp.getHeight() - 1));
                    w = Math.max(1, Math.min(w, bmp.getWidth() - x));
                    h = Math.max(1, Math.min(h, bmp.getHeight() - y));
                    next = Bitmap.createBitmap(bmp, x, y, w, h);
                    break;
                }
                default:
                    throw new IOException("Unknown filter: " + s
                            + " (grayscale, sepia, invert, brightness:N, "
                            + "contrast:F, saturation:F, blur:R, sharpen, "
                            + "resize:WxH|P%, rotate:DEG, flip:h|v, "
                            + "crop:x,y,w,h)");
            }
            if (next != bmp) bmp.recycle();
            bmp = next;
        }
        ensureParent(out);
        String name = out.getName().toLowerCase(Locale.US);
        Bitmap.CompressFormat fmt = name.endsWith(".jpg")
                || name.endsWith(".jpeg")
                ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.PNG;
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(fmt, 92, fos);
        }
        String msg = "Image saved: " + out.getAbsolutePath() + " ("
                + bmp.getWidth() + "x" + bmp.getHeight() + ", "
                + out.length() + " bytes)";
        bmp.recycle();
        return msg;
    }

    private static Bitmap applyMatrix(Bitmap src, ColorMatrix matrix) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        canvas.drawBitmap(src, 0, 0, paint);
        return out;
    }

    /** Separable box blur, two passes (own implementation). */
    private static Bitmap boxBlur(Bitmap src, int radius) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int[] tmp = new int[w * h];
        blurPass(px, tmp, w, h, radius, true);
        blurPass(tmp, px, w, h, radius, false);
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    private static void blurPass(int[] in, int[] out, int w, int h,
                                 int radius, boolean horizontal) {
        int window = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                long a = 0, r = 0, g = 0, b = 0;
                for (int k = -radius; k <= radius; k++) {
                    int xx = horizontal
                            ? Math.max(0, Math.min(w - 1, x + k)) : x;
                    int yy = horizontal ? y
                            : Math.max(0, Math.min(h - 1, y + k));
                    int c = in[yy * w + xx];
                    a += Color.alpha(c);
                    r += Color.red(c);
                    g += Color.green(c);
                    b += Color.blue(c);
                }
                out[y * w + x] = Color.argb((int) (a / window),
                        (int) (r / window), (int) (g / window),
                        (int) (b / window));
            }
        }
    }

    private static Bitmap convolve(Bitmap src, float[] kernel3x3) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float r = 0, g = 0, b = 0;
                for (int ky = -1; ky <= 1; ky++) {
                    for (int kx = -1; kx <= 1; kx++) {
                        int xx = Math.max(0, Math.min(w - 1, x + kx));
                        int yy = Math.max(0, Math.min(h - 1, y + ky));
                        int c = px[yy * w + xx];
                        float k = kernel3x3[(ky + 1) * 3 + kx + 1];
                        r += Color.red(c) * k;
                        g += Color.green(c) * k;
                        b += Color.blue(c) * k;
                    }
                }
                out[y * w + x] = Color.argb(Color.alpha(px[y * w + x]),
                        clamp255(r), clamp255(g), clamp255(b));
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
    }

    private static int clamp255(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    private static float parseFloat(String s, float fallback) {
        try { return Float.parseFloat(s.trim()); }
        catch (Exception e) { return fallback; }
    }

    // ==================================================================
    // HTML extraction (jsoup)
    // ==================================================================

    /** source: http(s) URL, file path, or raw HTML. mode: text|html|
     *  attr:NAME. Returns matches joined by newlines. */
    public static String htmlExtract(String source, String selector,
                                     String mode, int limit)
            throws Exception {
        Document doc;
        String src = source == null ? "" : source.trim();
        if (src.startsWith("http://") || src.startsWith("https://")) {
            doc = Jsoup.connect(src)
                    .userAgent("MDAuto/9 (Android automation)")
                    .timeout(20000).get();
        } else if (src.startsWith("<")) {
            doc = Jsoup.parse(src);
        } else {
            doc = Jsoup.parse(new File(src), "UTF-8");
        }
        Elements els = (selector == null || selector.trim().isEmpty())
                ? new Elements(doc.body()) : doc.select(selector);
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Element el : els) {
            if (limit > 0 && n >= limit) break;
            String v;
            if (mode != null && mode.startsWith("attr:"))
                v = el.attr(mode.substring(5).trim());
            else if ("html".equals(mode)) v = el.html();
            else v = el.text();
            if (sb.length() > 0) sb.append('\n');
            sb.append(v);
            n++;
        }
        return sb.toString();
    }

    public static String htmlTitle(String source) throws Exception {
        String src = source == null ? "" : source.trim();
        Document doc = src.startsWith("http")
                ? Jsoup.connect(src).timeout(20000).get()
                : Jsoup.parse(src.startsWith("<") ? src
                        : new String(readAllBytes(new File(src)),
                                StandardCharsets.UTF_8));
        return doc.title();
    }

    private static byte[] readAllBytes(File f) throws IOException {
        try (InputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    // ==================================================================
    // SMTP send (JavaMail android-mail)
    // ==================================================================

    public static String smtpSend(String host, int port, String user,
                                  String password, boolean ssl,
                                  boolean startTls, String from,
                                  String to, String subject, String body,
                                  File attachment) throws Exception {
        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", String.valueOf(
                port > 0 ? port : (ssl ? 465 : 587)));
        props.put("mail.smtp.auth", user != null && !user.isEmpty()
                ? "true" : "false");
        if (ssl) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.socketFactory.class",
                    "javax.net.ssl.SSLSocketFactory");
        }
        if (startTls) props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.connectiontimeout", "20000");
        props.put("mail.smtp.timeout", "30000");
        javax.mail.Session session = javax.mail.Session.getInstance(props,
                user == null || user.isEmpty() ? null : new Authenticator() {
                    @Override protected PasswordAuthentication
                            getPasswordAuthentication() {
                        return new PasswordAuthentication(user,
                                password == null ? "" : password);
                    }
                });
        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(
                from == null || from.isEmpty() ? user : from));
        msg.setRecipients(Message.RecipientType.TO,
                InternetAddress.parse(to));
        msg.setSubject(subject == null ? "" : subject, "UTF-8");
        if (attachment != null && attachment.exists()) {
            MimeBodyPart text = new MimeBodyPart();
            text.setText(body == null ? "" : body, "UTF-8");
            MimeBodyPart file = new MimeBodyPart();
            file.setDataHandler(new DataHandler(
                    new FileDataSource(attachment)));
            file.setFileName(attachment.getName());
            Multipart mp = new MimeMultipart();
            mp.addBodyPart(text);
            mp.addBodyPart(file);
            msg.setContent(mp);
        } else {
            msg.setText(body == null ? "" : body, "UTF-8");
        }
        Transport.send(msg);
        return "Email sent to " + to + " via " + host;
    }

    // ==================================================================
    // Palette (AndroidX Palette)
    // ==================================================================

    public static String imagePalette(File in) throws Exception {
        Bitmap bmp = BitmapFactory.decodeFile(in.getAbsolutePath());
        if (bmp == null) throw new IOException("Cannot decode image: "
                + in.getName());
        Palette palette = Palette.from(bmp).maximumColorCount(16).generate();
        JSONObject o = new JSONObject();
        putSwatch(o, "vibrant", palette.getVibrantSwatch());
        putSwatch(o, "light_vibrant", palette.getLightVibrantSwatch());
        putSwatch(o, "dark_vibrant", palette.getDarkVibrantSwatch());
        putSwatch(o, "muted", palette.getMutedSwatch());
        putSwatch(o, "light_muted", palette.getLightMutedSwatch());
        putSwatch(o, "dark_muted", palette.getDarkMutedSwatch());
        putSwatch(o, "dominant", palette.getDominantSwatch());
        bmp.recycle();
        return o.toString();
    }

    private static void putSwatch(JSONObject o, String key,
                                  Palette.Swatch swatch) throws Exception {
        o.put(key, swatch == null ? ""
                : String.format(Locale.US, "#%06X",
                        swatch.getRgb() & 0xFFFFFF));
    }

    // ==================================================================
    // Text escape/unescape (Apache Commons Text)
    // ==================================================================

    public static String textEscape(String mode, String text) {
        String m = mode == null ? "html" : mode.trim().toLowerCase(Locale.US);
        boolean un = m.startsWith("un");
        if (un) m = m.substring(2);
        switch (m) {
            case "html": return un ? StringEscapeUtils.unescapeHtml4(text)
                    : StringEscapeUtils.escapeHtml4(text);
            case "xml": return un ? StringEscapeUtils.unescapeXml(text)
                    : StringEscapeUtils.escapeXml11(text);
            case "java": return un ? StringEscapeUtils.unescapeJava(text)
                    : StringEscapeUtils.escapeJava(text);
            case "csv": return un ? StringEscapeUtils.unescapeCsv(text)
                    : StringEscapeUtils.escapeCsv(text);
            case "json": return un ? StringEscapeUtils.unescapeJson(text)
                    : StringEscapeUtils.escapeJson(text);
            default: throw new IllegalArgumentException(
                    "mode: html|xml|java|csv|json (prefix un to unescape)");
        }
    }

    // ==================================================================
    // Biometric (AndroidX Biometric)
    // ==================================================================

    /** "success" | "none_enrolled" | "no_hardware" | "unavailable" */
    public static String biometricStatus(Context ctx) {
        int r = BiometricManager.from(ctx).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        switch (r) {
            case BiometricManager.BIOMETRIC_SUCCESS: return "success";
            case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                return "none_enrolled";
            case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                return "no_hardware";
            case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                return "unavailable";
            default: return "unknown_" + r;
        }
    }

    /**
     * Show the AndroidX biometric prompt from a FragmentActivity
     * (screens layer). Blocks the calling worker thread until the user
     * succeeds/cancels or 60 s pass. Returns "ok", "cancelled" or
     * "error:<message>". Gated to API 28+ in the action layer because
     * the library's pre-28 fallback dialog needs AppCompat, which the
     * manual build does not bundle (see V9-LIBRARIES-NOTES.md).
     */
    public static String biometricPrompt(final FragmentActivity activity,
            final String title, final String subtitle) throws Exception {
        final String[] result = {"cancelled"};
        final CountDownLatch latch = new CountDownLatch(1);
        mainHandler().post(() -> {
            BiometricPrompt prompt = new BiometricPrompt(activity,
                    ContextCompat.getMainExecutor(activity),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult r) {
                            result[0] = "ok";
                            latch.countDown();
                        }
                        @Override public void onAuthenticationError(
                                int code, CharSequence msg) {
                            result[0] = code
                                    == BiometricPrompt.ERROR_USER_CANCELED
                                    || code == BiometricPrompt
                                            .ERROR_NEGATIVE_BUTTON
                                    ? "cancelled" : "error:" + msg;
                            latch.countDown();
                        }
                    });
            BiometricPrompt.PromptInfo info =
                    new BiometricPrompt.PromptInfo.Builder()
                            .setTitle(title == null || title.isEmpty()
                                    ? "MDAuto" : title)
                            .setSubtitle(subtitle == null ? "" : subtitle)
                            .setAllowedAuthenticators(
                                    BiometricManager.Authenticators
                                            .BIOMETRIC_WEAK
                                    | BiometricManager.Authenticators
                                            .DEVICE_CREDENTIAL)
                            .build();
            prompt.authenticate(info);
        });
        latch.await(60, TimeUnit.SECONDS);
        return result[0];
    }

    // ==================================================================
    // Media streaming (AndroidX media3 / ExoPlayer, incl. HLS)
    // Player lives on the main looper; commands block briefly.
    // ==================================================================

    private static ExoPlayer player;
    private static String playerUrl = "";

    /** command: play|pause|resume|stop|seek:SEC|speed:F|volume:PCT|state */
    public static String mediaStream(final Context ctx,
            final String command, final String url) throws Exception {
        final String[] result = {""};
        final Exception[] failure = {null};
        final CountDownLatch latch = new CountDownLatch(1);
        mainHandler().post(() -> {
            try {
                String cmd = command == null ? "state"
                        : command.trim().toLowerCase(Locale.US);
                if (cmd.equals("play")) {
                    if (player == null) {
                        player = new ExoPlayer.Builder(
                                ctx.getApplicationContext()).build();
                    }
                    playerUrl = url == null ? "" : url.trim();
                    // DefaultMediaSourceFactory picks HlsMediaSource
                    // reflectively when media3-exoplayer-hls is present.
                    player.setMediaItem(MediaItem.fromUri(playerUrl));
                    player.prepare();
                    player.play();
                    result[0] = "Playing stream: " + playerUrl;
                } else if (player == null) {
                    result[0] = "No stream player (play first)";
                } else if (cmd.equals("pause")) {
                    player.pause();
                    result[0] = "Stream paused at "
                            + player.getCurrentPosition() / 1000 + "s";
                } else if (cmd.equals("resume")) {
                    player.play();
                    result[0] = "Stream resumed";
                } else if (cmd.equals("stop")) {
                    player.stop();
                    player.release();
                    player = null;
                    result[0] = "Stream stopped";
                } else if (cmd.startsWith("seek:")) {
                    long sec = (long) parseFloat(cmd.substring(5), 0f);
                    player.seekTo(sec * 1000L);
                    result[0] = "Seeked to " + sec + "s";
                } else if (cmd.startsWith("speed:")) {
                    float speed = parseFloat(cmd.substring(6), 1f);
                    player.setPlaybackSpeed(
                            Math.max(0.25f, Math.min(4f, speed)));
                    result[0] = "Stream speed " + speed + "x";
                } else if (cmd.startsWith("volume:")) {
                    float pct = parseFloat(cmd.substring(7), 100f);
                    player.setVolume(Math.max(0f, Math.min(1f, pct / 100f)));
                    result[0] = "Stream volume " + (int) pct + "%";
                } else {
                    String state;
                    switch (player.getPlaybackState()) {
                        case Player.STATE_BUFFERING: state = "buffering"; break;
                        case Player.STATE_READY: state = player.isPlaying()
                                ? "playing" : "paused"; break;
                        case Player.STATE_ENDED: state = "ended"; break;
                        default: state = "idle"; break;
                    }
                    JSONObject o = new JSONObject();
                    o.put("state", state);
                    o.put("url", playerUrl);
                    o.put("position_sec",
                            player.getCurrentPosition() / 1000);
                    long dur = player.getDuration();
                    o.put("duration_sec", dur < 0 ? -1 : dur / 1000);
                    o.put("speed", player.getPlaybackParameters().speed);
                    result[0] = o.toString();
                }
            } catch (Exception e) {
                failure[0] = e;
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS))
            throw new IOException("Media player timeout");
        if (failure[0] != null) throw failure[0];
        return result[0];
    }
}

package com.mdauto;

import android.content.Context;
import android.os.Build;

import androidx.fragment.app.FragmentActivity;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MDAuto v9 action registry for the library layer in {@link V9Lib}.
 * Follows the V5/V6 pattern: ACTION_IDS + label/labelFa/category/
 * actionHints + run(ctx, macro, action, vars). Engine dispatches here
 * from its default case (one-line hook, see V9-LIBRARIES-NOTES.md);
 * the picker/catalog integration is: add V9Engine.ACTION_IDS to
 * Macro.ACTIONS and consult label()/actionHints() like V6.
 *
 * {@link #schema(String)} mirrors the ItemConfig field pattern
 * (key/type/target/labels/hint, "|"-joined sub-fields) so the config
 * UI can register these actions without new plumbing.
 *
 * Original MDAuto code.
 */
public final class V9Engine {
    private V9Engine() {}

    public static final String[] ACTION_IDS = {
        "pdf_create", "pdf_extract_text", "pdf_info",
        "ssh_exec", "ftp_transfer",
        "mqtt_publish_qos", "mqtt_wait_message",
        "websocket_send", "websocket_listen",
        "chart_image_pro",
        "csv_read", "csv_write", "csv_to_json",
        "spreadsheet_write", "spreadsheet_read",
        "usb_serial_list", "usb_serial_send",
        "image_filter", "image_palette",
        "html_extract", "smtp_send",
        "biometric_prompt", "media_stream", "text_escape"
    };

    static boolean isV9Action(String t) {
        for (String a : ACTION_IDS) if (a.equals(t)) return true;
        return false;
    }

    // ================= Labels (en + fa), hints, categories =================
    // kind: 1 = action (same convention as V5/V6 label()).
    private static final Map<String, String[]> META = new HashMap<>();
    private static void A(String id, String en, String fa, String cat,
                          String h1, String h2) {
        META.put("1:" + id, new String[]{en, fa, cat, h1, h2});
    }
    static {
        A("pdf_create", "Create PDF", "ساخت PDF", "files_data",
          "Output path|title|optional TTF font path (for Persian text)",
          "PDF text (form feed = new page)");
        A("pdf_extract_text", "Extract PDF text", "استخراج متن PDF",
          "files_data",
          "PDF path|from page|to page|password (pages optional)",
          "Variable for extracted text");
        A("pdf_info", "PDF info", "اطلاعات PDF", "files_data",
          "PDF path|password (optional)", "Variable for JSON info");
        A("ssh_exec", "SSH command", "دستور SSH", "connectivity",
          "user@host:port|password or key:/path|timeoutSec|strict",
          "Remote command ({ssh_output} and {ssh_exit} are set)");
        A("ftp_transfer", "FTP upload/download", "آپلود/دانلود FTP",
          "connectivity",
          "mode|host:port|user|password|remote path|flags (ftps,passive)  mode: upload, download, list, delete, mkdir",
          "Local path|variable (list result)");
        A("mqtt_publish_qos", "MQTT publish (QoS/TLS)",
          "انتشار MQTT (QoS/TLS)", "connectivity",
          "broker URI|topic|QoS 0-2|retained|user|password  e.g. ssl://host:8883|home/lamp|1|yes",
          "Payload");
        A("mqtt_wait_message", "Wait for MQTT message",
          "انتظار پیام MQTT", "connectivity",
          "broker URI|topic|QoS|timeoutSec|user|password",
          "Variable for payload");
        A("websocket_send", "WebSocket send", "ارسال WebSocket",
          "connectivity",
          "ws:// or wss:// URL|wait reply seconds (0 = don't wait)",
          "Message ({websocket_reply} is set)");
        A("websocket_listen", "WebSocket listen", "گوش دادن WebSocket",
          "connectivity",
          "ws:// or wss:// URL|seconds|max messages",
          "Variable for messages");
        A("chart_image_pro", "Chart image (multi-series)",
          "تصویر نمودار (چندسری)", "files_data",
          "type|title|output PNG path|width x height  type: bar, line, pie",
          "First line labels a,b,c then series lines name=1,2,3");
        A("csv_read", "Read CSV", "خواندن CSV", "files_data",
          "CSV path|separator|variable", "Optional: max rows");
        A("csv_write", "Write CSV", "نوشتن CSV", "files_data",
          "CSV path|separator", "Rows, one per line: a,b,c");
        A("csv_to_json", "CSV to JSON", "تبدیل CSV به JSON", "files_data",
          "CSV path|separator (first row = headers)",
          "Variable for JSON");
        A("spreadsheet_write", "Write spreadsheet (XLSX/CSV)",
          "نوشتن صفحه‌گسترده", "files_data",
          "Output path (.xlsx or .csv)", "Rows, one per line: a,b,c");
        A("spreadsheet_read", "Read spreadsheet (XLSX/CSV)",
          "خواندن صفحه‌گسترده", "files_data",
          "Spreadsheet path (.xlsx or .csv)", "Variable for rows");
        A("usb_serial_list", "List USB serial devices",
          "فهرست دستگاه‌های سریال USB", "connectivity",
          "Optional: variable for list", "");
        A("usb_serial_send", "USB serial send", "ارسال سریال USB",
          "connectivity",
          "Baud rate|read reply milliseconds",
          "Data to send ({usb_reply} is set)");
        A("image_filter", "Image filter/edit", "فیلتر/ویرایش تصویر",
          "files_data",
          "Input path|output path|filter chain e.g. sepia+blur:2+resize:800x600",
          "Optional: variable for result");
        A("image_palette", "Image colours (palette)",
          "رنگ‌های تصویر", "files_data",
          "Image path", "Variable for JSON colours");
        A("html_extract", "Extract from web page (HTML)",
          "استخراج از صفحه وب", "apps_web",
          "URL or file|CSS selector|mode text/html/attr:name|limit",
          "Variable for result");
        A("smtp_send", "Send email (SMTP)", "ارسال ایمیل (SMTP)",
          "phone_messages",
          "host:port|user|password|from|to|flags ssl/starttls|attachment path",
          "First line subject, rest is body");
        A("biometric_prompt", "Biometric prompt", "احراز هویت زیستی",
          "system",
          "Title|subtitle", "Variable for ok/cancelled/error");
        A("media_stream", "Stream media (HLS/MP4/audio)",
          "پخش جریانی رسانه", "display_sound",
          "play, pause, resume, stop, seek:SEC, speed:F, volume:PCT, state",
          "Stream URL for play; variable for state JSON");
        A("text_escape", "Escape/unescape text", "گریز متن", "files_data",
          "mode|variable  mode: html, xml, java, csv, json (un- prefix to unescape)",
          "Text");
    }

    public static String label(int kind, String id) {
        String[] m = META.get(kind + ":" + id);
        return m == null ? null : m[0];
    }
    public static String labelFa(int kind, String id) {
        String[] m = META.get(kind + ":" + id);
        return m == null ? null : m[1];
    }
    public static String category(int kind, String id) {
        String[] m = META.get(kind + ":" + id);
        return m == null ? null : m[2];
    }
    public static String[] actionHints(String id) {
        String[] m = META.get("1:" + id);
        return m == null ? null : new String[]{m[3], m[4]};
    }

    // ================= ItemConfig-style schema =================

    /** One typed sub-field, mirroring ItemConfig.Field semantics:
     *  type names match ItemConfig.FieldType, target 0=param 1=param2,
     *  sub-fields join with "|" (param) unless joiner says otherwise. */
    public static final class FieldSpec {
        public final String key, type, labelEn, labelFa, hint;
        public final int target;
        FieldSpec(String key, String type, int target,
                  String en, String fa, String hint) {
            this.key = key; this.type = type; this.target = target;
            this.labelEn = en; this.labelFa = fa; this.hint = hint;
        }
    }

    private static FieldSpec f(String k, String t, int target,
                               String en, String fa) {
        return new FieldSpec(k, t, target, en, fa, "");
    }

    public static List<FieldSpec> schema(String id) {
        List<FieldSpec> out = new ArrayList<>();
        switch (id) {
            case "pdf_create":
                out.add(f("path", "FILE_PICKER", 0, "Output PDF", "فایل PDF خروجی"));
                out.add(f("title", "TEXT", 0, "Title", "عنوان"));
                out.add(f("font", "FILE_PICKER", 0, "TTF font (Persian)", "فونت TTF"));
                out.add(f("text", "MULTILINE", 1, "Text", "متن"));
                break;
            case "pdf_extract_text":
                out.add(f("path", "FILE_PICKER", 0, "PDF file", "فایل PDF"));
                out.add(f("from", "NUMBER", 0, "From page", "از صفحه"));
                out.add(f("to", "NUMBER", 0, "To page", "تا صفحه"));
                out.add(f("password", "PASSWORD", 0, "Password", "گذرواژه"));
                out.add(f("variable", "VARIABLE", 1, "Variable", "متغیر"));
                break;
            case "ssh_exec":
                out.add(f("target", "TEXT", 0, "user@host:port", "کاربر@میزبان:پورت"));
                out.add(f("auth", "PASSWORD", 0, "Password or key:/path", "گذرواژه یا کلید"));
                out.add(f("timeout", "NUMBER", 0, "Timeout (s)", "مهلت (ثانیه)"));
                out.add(f("command", "MULTILINE", 1, "Command", "دستور"));
                break;
            case "ftp_transfer":
                out.add(f("mode", "SINGLE_PICKER", 0, "Mode", "حالت"));
                out.add(f("host", "TEXT", 0, "host:port", "میزبان:پورت"));
                out.add(f("user", "TEXT", 0, "User", "کاربر"));
                out.add(f("password", "PASSWORD", 0, "Password", "گذرواژه"));
                out.add(f("remote", "TEXT", 0, "Remote path", "مسیر راه دور"));
                out.add(f("flags", "TEXT", 0, "Flags ftps,passive", "پرچم‌ها"));
                out.add(f("local", "FILE_PICKER", 1, "Local path", "مسیر محلی"));
                break;
            case "mqtt_publish_qos":
            case "mqtt_wait_message":
                out.add(f("broker", "URL", 0, "Broker URI", "نشانی بروکر"));
                out.add(f("topic", "TEXT", 0, "Topic", "موضوع"));
                out.add(f("qos", "NUMBER", 0, "QoS", "QoS"));
                out.add(f("extra", "TEXT", 0, "Retained/timeout", "نگه‌داری/مهلت"));
                out.add(f("user", "TEXT", 0, "User", "کاربر"));
                out.add(f("password", "PASSWORD", 0, "Password", "گذرواژه"));
                out.add(f("payload", "MULTILINE", 1, "Payload/variable", "داده/متغیر"));
                break;
            case "websocket_send":
            case "websocket_listen":
                out.add(f("url", "URL", 0, "WebSocket URL", "نشانی WebSocket"));
                out.add(f("seconds", "NUMBER", 0, "Seconds", "ثانیه"));
                out.add(f("message", "MULTILINE", 1, "Message/variable", "پیام/متغیر"));
                break;
            case "chart_image_pro":
                out.add(f("type", "SINGLE_PICKER", 0, "Type", "نوع"));
                out.add(f("title", "TEXT", 0, "Title", "عنوان"));
                out.add(f("path", "FILE_PICKER", 0, "Output PNG", "PNG خروجی"));
                out.add(f("size", "TEXT", 0, "Width x height", "عرض×ارتفاع"));
                out.add(f("data", "MULTILINE", 1, "Labels + series", "برچسب و سری‌ها"));
                break;
            case "csv_read": case "csv_write": case "csv_to_json":
            case "spreadsheet_write": case "spreadsheet_read":
                out.add(f("path", "FILE_PICKER", 0, "File", "فایل"));
                out.add(f("separator", "TEXT", 0, "Separator", "جداکننده"));
                out.add(f("data", "MULTILINE", 1, "Rows/variable", "ردیف‌ها/متغیر"));
                break;
            case "usb_serial_send":
                out.add(f("baud", "NUMBER", 0, "Baud rate", "نرخ باد"));
                out.add(f("read_ms", "NUMBER", 0, "Read reply (ms)", "خواندن پاسخ"));
                out.add(f("data", "MULTILINE", 1, "Data", "داده"));
                break;
            case "image_filter":
                out.add(f("input", "FILE_PICKER", 0, "Input image", "تصویر ورودی"));
                out.add(f("output", "FILE_PICKER", 0, "Output image", "تصویر خروجی"));
                out.add(f("chain", "TEXT", 0, "Filter chain", "زنجیره فیلتر"));
                break;
            case "html_extract":
                out.add(f("source", "URL", 0, "URL or file", "نشانی یا فایل"));
                out.add(f("selector", "TEXT", 0, "CSS selector", "گزیننده CSS"));
                out.add(f("mode", "TEXT", 0, "Mode", "حالت"));
                out.add(f("variable", "VARIABLE", 1, "Variable", "متغیر"));
                break;
            case "smtp_send":
                out.add(f("host", "TEXT", 0, "host:port", "میزبان:پورت"));
                out.add(f("user", "EMAIL", 0, "User", "کاربر"));
                out.add(f("password", "PASSWORD", 0, "Password", "گذرواژه"));
                out.add(f("from", "EMAIL", 0, "From", "از"));
                out.add(f("to", "EMAIL", 0, "To", "به"));
                out.add(f("flags", "TEXT", 0, "ssl/starttls", "ssl/starttls"));
                out.add(f("body", "MULTILINE", 1, "Subject + body", "موضوع و متن"));
                break;
            case "media_stream":
                out.add(f("command", "TEXT", 0, "Command", "دستور"));
                out.add(f("url", "URL", 1, "Stream URL/variable", "نشانی جریان"));
                break;
            default:
                String[] hints = actionHints(id);
                if (hints != null) {
                    out.add(new FieldSpec("param", "TEXT", 0,
                            hints[0], hints[0], hints[0]));
                    if (!hints[1].isEmpty())
                        out.add(new FieldSpec("param2", "MULTILINE", 1,
                                hints[1], hints[1], hints[1]));
                }
                break;
        }
        return out;
    }

    // ================= Dispatch =================

    static String run(Context ctx, Macro m, Macro.ActionItem a,
                      Map<String, String> vars) throws Exception {
        String p = Vars.substitute(ctx, a.param, vars);
        String p2 = Vars.substitute(ctx, a.param2, vars);
        String pt = p.trim(), p2t = p2.trim();
        String[] seg = p.split("\\|", -1);
        for (int i = 0; i < seg.length; i++) seg[i] = seg[i].trim();
        switch (a.type) {
            case "pdf_create": {
                File out = Engine.resolveFile(ctx,
                        seg[0].isEmpty() ? "mdauto.pdf" : seg[0]);
                String title = seg.length > 1 ? seg[1] : "";
                File font = seg.length > 2 && !seg[2].isEmpty()
                        ? Engine.resolveFile(ctx, seg[2]) : null;
                return V9Lib.pdfCreate(ctx, out, title, p2, font, 12f);
            }
            case "pdf_extract_text": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "PDF not found: " + seg[0];
                int from = seg.length > 1 ? parseInt(seg[1], 0) : 0;
                int to = seg.length > 2 ? parseInt(seg[2], 0) : 0;
                String pw = seg.length > 3 ? seg[3] : "";
                String text = V9Lib.pdfExtractText(ctx, in, from, to, pw);
                String var = p2t.isEmpty() ? "pdf_text" : p2t;
                Vars.set(ctx, var, text);
                return "Extracted " + text.length() + " chars to {"
                        + var + "}: " + V9Lib.trunc(text.trim(), 300);
            }
            case "pdf_info": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "PDF not found: " + seg[0];
                String info = V9Lib.pdfInfo(ctx, in,
                        seg.length > 1 ? seg[1] : "");
                String var = p2t.isEmpty() ? "pdf_info" : p2t;
                Vars.set(ctx, var, info);
                return info;
            }
            case "ssh_exec": {
                String target = seg[0];
                String auth = seg.length > 1 ? seg[1] : "";
                int timeout = seg.length > 2 ? parseInt(seg[2], 30) : 30;
                boolean strict = seg.length > 3
                        && seg[3].equalsIgnoreCase("strict");
                String user = "", host = target;
                int port = 22;
                int at = target.lastIndexOf('@');
                if (at > 0) {
                    user = target.substring(0, at);
                    host = target.substring(at + 1);
                }
                int colon = host.lastIndexOf(':');
                if (colon > 0) {
                    port = parseInt(host.substring(colon + 1), 22);
                    host = host.substring(0, colon);
                }
                File key = null;
                String password = auth;
                if (auth.startsWith("key:")) {
                    key = Engine.resolveFile(ctx, auth.substring(4));
                    password = "";
                }
                V9Lib.SshResult r = V9Lib.sshExec(host, port, user,
                        password, key, p2, strict, timeout);
                Vars.set(ctx, "ssh_output", r.output);
                Vars.set(ctx, "ssh_exit", String.valueOf(r.exit));
                return "SSH exit " + r.exit
                        + (r.output.isEmpty() ? ""
                                : ": " + V9Lib.trunc(r.output, 500));
            }
            case "ftp_transfer": {
                String mode = seg.length > 0 ? seg[0] : "list";
                String hostPort = seg.length > 1 ? seg[1] : "";
                String user = seg.length > 2 ? seg[2] : "";
                String pass = seg.length > 3 ? seg[3] : "";
                String remote = seg.length > 4 ? seg[4] : "";
                String flags = seg.length > 5
                        ? seg[5].toLowerCase(Locale.US) : "";
                String host = hostPort;
                int port = 0;
                int colon = hostPort.lastIndexOf(':');
                if (colon > 0) {
                    port = parseInt(hostPort.substring(colon + 1), 0);
                    host = hostPort.substring(0, colon);
                }
                String[] localSeg = p2.split("\\|", -1);
                File local = Engine.resolveFile(ctx,
                        localSeg[0].trim().isEmpty()
                                ? "ftp-download.bin" : localSeg[0].trim());
                String result = V9Lib.ftpTransfer(host, port, user, pass,
                        flags.contains("ftps"), !flags.contains("active"),
                        mode, remote, local);
                String var = localSeg.length > 1
                        ? localSeg[1].trim() : "";
                if (!var.isEmpty()) Vars.set(ctx, var, result);
                else if (mode.equalsIgnoreCase("list"))
                    Vars.set(ctx, "ftp_list", result);
                return V9Lib.trunc(result, 800);
            }
            case "mqtt_publish_qos": {
                String broker = seg[0];
                String topic = seg.length > 1 ? seg[1] : "";
                int qos = seg.length > 2 ? parseInt(seg[2], 0) : 0;
                boolean retained = seg.length > 3 && isYes(seg[3]);
                String user = seg.length > 4 ? seg[4] : "";
                String pass = seg.length > 5 ? seg[5] : "";
                return V9Lib.mqttPublish(broker, "", user, pass, topic,
                        p2, qos, retained);
            }
            case "mqtt_wait_message": {
                String broker = seg[0];
                String topic = seg.length > 1 ? seg[1] : "";
                int qos = seg.length > 2 ? parseInt(seg[2], 0) : 0;
                int timeout = seg.length > 3 ? parseInt(seg[3], 30) : 30;
                String user = seg.length > 4 ? seg[4] : "";
                String pass = seg.length > 5 ? seg[5] : "";
                String payload = V9Lib.mqttWaitMessage(broker, "", user,
                        pass, topic, qos, timeout);
                String var = p2t.isEmpty() ? "mqtt_payload" : p2t;
                Vars.set(ctx, var, payload == null ? "" : payload);
                Vars.set(ctx, "mqtt_topic", topic);
                return payload == null
                        ? "MQTT timeout waiting on " + topic
                        : "MQTT " + topic + ": " + V9Lib.trunc(payload, 500);
            }
            case "websocket_send": {
                int wait = seg.length > 1 ? parseInt(seg[1], 5) : 5;
                String reply = V9Lib.websocketSend(seg[0], p2, null, wait);
                Vars.set(ctx, "websocket_reply",
                        reply == null ? "" : reply);
                return reply == null ? "WebSocket sent (no reply)"
                        : "WebSocket reply: " + V9Lib.trunc(reply, 500);
            }
            case "websocket_listen": {
                int seconds = seg.length > 1 ? parseInt(seg[1], 10) : 10;
                int max = seg.length > 2 ? parseInt(seg[2], 0) : 0;
                String messages = V9Lib.websocketListen(seg[0], null,
                        seconds, max);
                String var = p2t.isEmpty() ? "websocket_messages" : p2t;
                Vars.set(ctx, var, messages);
                return messages.isEmpty() ? "No WebSocket messages"
                        : V9Lib.trunc(messages, 800);
            }
            case "chart_image_pro": {
                String type = seg.length > 0 ? seg[0] : "bar";
                String title = seg.length > 1 ? seg[1] : "";
                File out = Engine.resolveFile(ctx,
                        seg.length > 2 && !seg[2].isEmpty()
                                ? seg[2] : "chart-pro.png");
                int width = 1080, height = 720;
                if (seg.length > 3 && seg[3].contains("x")) {
                    String[] wh = seg[3].toLowerCase(Locale.US).split("x");
                    width = parseInt(wh[0].trim(), width);
                    height = wh.length > 1
                            ? parseInt(wh[1].trim(), height) : height;
                }
                List<String> labels = new ArrayList<>();
                LinkedHashMap<String, List<Float>> series =
                        new LinkedHashMap<>();
                String[] lines = p2.split("\n", -1);
                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i].trim();
                    if (line.isEmpty()) continue;
                    int eq = line.indexOf('=');
                    if (i == 0 && eq < 0) {
                        labels.addAll(Arrays.asList(line.split(",", -1)));
                        for (int j = 0; j < labels.size(); j++)
                            labels.set(j, labels.get(j).trim());
                    } else if (eq > 0) {
                        List<Float> values = new ArrayList<>();
                        for (String v : line.substring(eq + 1)
                                .split(",", -1))
                            values.add(parseFloat(v.trim(), 0f));
                        series.put(line.substring(0, eq).trim(), values);
                    }
                }
                if (series.isEmpty())
                    return "Chart data empty: labels line then "
                            + "name=1,2,3 lines";
                if (labels.isEmpty()) {
                    int n = series.values().iterator().next().size();
                    for (int i = 0; i < n; i++) labels.add("" + (i + 1));
                }
                String result = V9Lib.renderChart(ctx, type, title,
                        labels, series, out, width, height);
                Vars.set(ctx, "chart_path", out.getAbsolutePath());
                return result;
            }
            case "csv_read": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "CSV not found: " + seg[0];
                char sep = separator(seg.length > 1 ? seg[1] : "");
                List<String[]> rows = V9Lib.csvRead(in, sep);
                int max = parseInt(p2t, 0);
                String text = V9Lib.rowsToText(rows, max);
                String var = seg.length > 2 && !seg[2].isEmpty()
                        ? seg[2] : "csv_text";
                Vars.set(ctx, var, text);
                Vars.set(ctx, "csv_rows", String.valueOf(rows.size()));
                return "Read " + rows.size() + " CSV rows to {" + var + "}";
            }
            case "csv_write": {
                File out = Engine.resolveFile(ctx,
                        seg[0].isEmpty() ? "mdauto.csv" : seg[0]);
                char sep = separator(seg.length > 1 ? seg[1] : "");
                List<String[]> rows = V9Lib.parseRows(p2);
                V9Lib.csvWrite(out, rows, sep);
                return "Wrote " + rows.size() + " CSV rows to "
                        + out.getAbsolutePath();
            }
            case "csv_to_json": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "CSV not found: " + seg[0];
                char sep = separator(seg.length > 1 ? seg[1] : "");
                String json = V9Lib.csvToJson(in, sep);
                String var = p2t.isEmpty() ? "csv_json" : p2t;
                Vars.set(ctx, var, json);
                return "CSV JSON to {" + var + "}: "
                        + V9Lib.trunc(json, 400);
            }
            case "spreadsheet_write": {
                File out = Engine.resolveFile(ctx,
                        seg[0].isEmpty() ? "mdauto.xlsx" : seg[0]);
                List<String[]> rows = V9Lib.parseRows(p2);
                if (out.getName().toLowerCase(Locale.US).endsWith(".csv"))
                    V9Lib.csvWrite(out, rows, ',');
                else
                    V9Lib.xlsxWrite(out, rows);
                return "Wrote " + rows.size() + " rows to "
                        + out.getAbsolutePath();
            }
            case "spreadsheet_read": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "File not found: " + seg[0];
                List<String[]> rows = in.getName().toLowerCase(Locale.US)
                        .endsWith(".csv")
                        ? V9Lib.csvRead(in, ',') : V9Lib.xlsxRead(in);
                String var = p2t.isEmpty() ? "sheet_text" : p2t;
                Vars.set(ctx, var, V9Lib.rowsToText(rows, 0));
                Vars.set(ctx, "sheet_rows", String.valueOf(rows.size()));
                return "Read " + rows.size() + " spreadsheet rows to {"
                        + var + "}";
            }
            case "usb_serial_list": {
                String list = V9Lib.usbSerialList(ctx);
                if (!pt.isEmpty()) Vars.set(ctx, pt, list);
                return list;
            }
            case "usb_serial_send": {
                int baud = parseInt(seg[0], 9600);
                int readMs = seg.length > 1 ? parseInt(seg[1], 1000) : 1000;
                String reply = V9Lib.usbSerialSend(ctx, baud, p2, readMs);
                Vars.set(ctx, "usb_reply", reply);
                return "USB serial sent " + p2.length() + " chars"
                        + (reply.isEmpty() ? ""
                                : ", reply: " + V9Lib.trunc(reply, 400));
            }
            case "image_filter": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "Image not found: " + seg[0];
                File out = Engine.resolveFile(ctx,
                        seg.length > 1 && !seg[1].isEmpty()
                                ? seg[1] : "filtered.png");
                String chain = seg.length > 2 ? seg[2] : "grayscale";
                String result = V9Lib.imageFilter(in, out, chain);
                if (!p2t.isEmpty()) Vars.set(ctx, p2t,
                        out.getAbsolutePath());
                return result;
            }
            case "image_palette": {
                File in = Engine.resolveFile(ctx, seg[0]);
                if (!in.exists()) return "Image not found: " + seg[0];
                String json = V9Lib.imagePalette(in);
                String var = p2t.isEmpty() ? "palette" : p2t;
                Vars.set(ctx, var, json);
                JSONObject o = new JSONObject(json);
                Vars.set(ctx, "palette_vibrant", o.optString("vibrant"));
                Vars.set(ctx, "palette_dominant",
                        o.optString("dominant"));
                return json;
            }
            case "html_extract": {
                String source = seg[0];
                if (!source.startsWith("http") && !source.startsWith("<"))
                    source = Engine.resolveFile(ctx, source)
                            .getAbsolutePath();
                String selector = seg.length > 1 ? seg[1] : "";
                String mode = seg.length > 2 ? seg[2] : "text";
                int limit = seg.length > 3 ? parseInt(seg[3], 0) : 0;
                String result = V9Lib.htmlExtract(source, selector,
                        mode, limit);
                String var = p2t.isEmpty() ? "html_result" : p2t;
                Vars.set(ctx, var, result);
                return result.isEmpty() ? "No HTML matches"
                        : V9Lib.trunc(result, 800);
            }
            case "smtp_send": {
                String hostPort = seg[0];
                String user = seg.length > 1 ? seg[1] : "";
                String pass = seg.length > 2 ? seg[2] : "";
                String from = seg.length > 3 ? seg[3] : user;
                String to = seg.length > 4 ? seg[4] : "";
                String flags = seg.length > 5
                        ? seg[5].toLowerCase(Locale.US) : "";
                File attach = seg.length > 6 && !seg[6].isEmpty()
                        ? Engine.resolveFile(ctx, seg[6]) : null;
                String host = hostPort;
                int port = 0;
                int colon = hostPort.lastIndexOf(':');
                if (colon > 0) {
                    port = parseInt(hostPort.substring(colon + 1), 0);
                    host = hostPort.substring(0, colon);
                }
                String subject = "", body = p2;
                int nl = p2.indexOf('\n');
                if (nl >= 0) {
                    subject = p2.substring(0, nl).trim();
                    body = p2.substring(nl + 1);
                }
                String smtpResult;
                try {
                    smtpResult = V9Lib.smtpSend(host, port, user, pass,
                            flags.contains("ssl"),
                            flags.contains("starttls"),
                            from, to, subject, body, attach);
                } catch (Exception e) {
                    smtpResult = "Email failed: " + e.getMessage();
                }
                boolean smtpOk = smtpResult != null
                        && !smtpResult.toLowerCase(Locale.US)
                                .contains("fail")
                        && !smtpResult.toLowerCase(Locale.US)
                                .contains("error");
                if (smtpOk && V12Settings.emailNotifySuccess(ctx))
                    Engine.notify(ctx, m.name, "Email sent to " + to);
                if (!smtpOk) {
                    if (V12Settings.emailNotifyFailure(ctx))
                        Engine.notify(ctx, m.name,
                                "Email failed: " + smtpResult);
                    int retryMin = V12Settings.emailRetryMinutes(ctx);
                    if (retryMin > 0) {
                        final String h2 = host, u2 = user, pw2 = pass,
                                f2 = from, t2 = to, s2 = subject,
                                b2 = body;
                        final int p2port = port;
                        final boolean ssl2 = flags.contains("ssl"),
                                tls2 = flags.contains("starttls");
                        final File a2 = attach;
                        final Context appCtx = ctx.getApplicationContext();
                        new Thread(() -> {
                            try { Thread.sleep(retryMin * 60000L); }
                            catch (InterruptedException e) { return; }
                            String r;
                            try {
                                r = V9Lib.smtpSend(h2, p2port, u2, pw2,
                                        ssl2, tls2, f2, t2, s2, b2, a2);
                            } catch (Exception e) {
                                r = "Email retry failed: "
                                        + e.getMessage();
                            }
                            if (V12Settings.emailNotifySuccess(appCtx)
                                    || V12Settings.emailNotifyFailure(appCtx))
                                Engine.notify(appCtx, "MDAuto email retry",
                                        r);
                        }, "mdauto-email-retry").start();
                        smtpResult += " (retry scheduled in "
                                + retryMin + " min)";
                    }
                }
                return smtpResult;
            }
            case "biometric_prompt": {
                String var = p2t.isEmpty() ? "biometric_result" : p2t;
                String status = V9Lib.biometricStatus(ctx);
                Vars.set(ctx, "biometric_status", status);
                if (Build.VERSION.SDK_INT < 28) {
                    Vars.set(ctx, var, "error:needs Android 9+");
                    return "Biometric prompt needs Android 9+ "
                            + "(status: " + status + ")";
                }
                if (!(ctx instanceof FragmentActivity)) {
                    Vars.set(ctx, var, "error:no activity");
                    return "Biometric status: " + status
                            + " (prompt needs the app in foreground; "
                            + "use biometric_auth action from macros)";
                }
                String title = seg.length > 0 ? seg[0] : "MDAuto";
                String subtitle = seg.length > 1 ? seg[1] : "";
                String result = V9Lib.biometricPrompt(
                        (FragmentActivity) ctx, title, subtitle);
                Vars.set(ctx, var, result);
                return "Biometric: " + result;
            }
            case "media_stream": {
                String result = V9Lib.mediaStream(ctx, pt, p2t);
                if (pt.equalsIgnoreCase("state")
                        && result.startsWith("{")) {
                    Vars.set(ctx, "media_state", result);
                }
                return result;
            }
            case "text_escape": {
                String mode = seg[0];
                String var = seg.length > 1 && !seg[1].isEmpty()
                        ? seg[1] : "text_escaped";
                String result = V9Lib.textEscape(mode, p2);
                Vars.set(ctx, var, result);
                return V9Lib.trunc(result, 500);
            }
            default:
                return "Unknown v9 action: " + a.type;
        }
    }

    private static char separator(String s) {
        if (s == null || s.isEmpty()) return ',';
        if (s.equals("\\t") || s.equalsIgnoreCase("tab")) return '\t';
        if (s.equalsIgnoreCase("semicolon")) return ';';
        return s.charAt(0);
    }

    private static boolean isYes(String s) {
        String t = s.trim().toLowerCase(Locale.US);
        return t.equals("yes") || t.equals("true") || t.equals("1")
                || t.equals("retained") || t.equals("on");
    }

    private static int parseInt(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) {
            try { return (int) Double.parseDouble(s.trim()); }
            catch (Exception e2) { return fallback; }
        }
    }

    private static float parseFloat(String s, float fallback) {
        try { return Float.parseFloat(s.trim()); }
        catch (Exception e) { return fallback; }
    }
}

package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * MDAuto v14 terminal components (own code): the foreground service
 * that keeps terminal sessions alive with an active-session
 * notification, the share-to-terminal target activity, and the USB
 * serial terminal activity (bundled usb-serial-for-android library,
 * Apache 2.0). Behaviour patterned on TERMIUS-GAP-AUDIT-V14.md;
 * no third-party code, texts or assets copied.
 */
public class TerminalService extends Service {
    private static final String CHANNEL = "mdauto_terminal_sessions";
    private static final int NOTIFICATION_ID = 4711;
    public static final String ACTION_STOP_ALL =
            "com.mdauto.TERMINAL_STOP_ALL";

    private BroadcastReceiver stopReceiver;

    @Override public void onCreate() {
        super.onCreate();
        stopReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                if (TerminalV14.host != null)
                    TerminalV14.host.onExternalCloseAll();
                else {
                    for (com.termux.terminal.TerminalSession s
                            : TerminalV14.SESSIONS)
                        s.finishIfRunning();
                    TerminalV14.SESSIONS.clear();
                    TerminalV14.LABELS.clear();
                    TerminalV14.THEMES.clear();
                }
                stopSelf();
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_STOP_ALL);
        if (Build.VERSION.SDK_INT >= 33)
            registerReceiver(stopReceiver, filter, RECEIVER_NOT_EXPORTED);
        else
            registerReceiver(stopReceiver, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags,
                                        int startId) {
        String[] labels = intent != null
                ? intent.getStringArrayExtra("labels") : null;
        int count = labels != null ? labels.length
                : TerminalV14.SESSIONS.size();
        if (count <= 0) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, buildNotification(labels, count));
        return START_STICKY;
    }

    private Notification buildNotification(String[] labels, int count) {
        NotificationManager manager = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, getString(R.string.term_hub_title),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(this, TerminalActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent openPi = PendingIntent.getActivity(this, 1, open,
                piFlags);
        Intent stop = new Intent(ACTION_STOP_ALL);
        stop.setPackage(getPackageName());
        PendingIntent stopPi = PendingIntent.getBroadcast(this, 2, stop,
                piFlags);
        StringBuilder text = new StringBuilder();
        if (labels != null) {
            for (String label : labels) {
                if (text.length() > 0) text.append(" · ");
                text.append(label);
            }
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return builder
                .setSmallIcon(R.drawable.ic_launcher_terminal)
                .setContentTitle(getString(R.string.v14_sessions_active,
                        count))
                .setContentText(text.toString())
                .setStyle(new Notification.BigTextStyle()
                        .bigText(text.toString()))
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(R.drawable.ic_launcher_terminal,
                        getString(R.string.v14_stop_all_sessions), stopPi)
                .build();
    }

    @Override public void onDestroy() {
        try { unregisterReceiver(stopReceiver); }
        catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    // ------------------------------------------------------------------
    // Share text into the terminal
    // ------------------------------------------------------------------

    public static class ShareActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String text = null;
            Intent intent = getIntent();
            if (intent != null) {
                text = intent.getStringExtra(Intent.EXTRA_TEXT);
                if (text == null && intent.getData() != null)
                    text = intent.getData().toString();
            }
            if (text != null && !text.isEmpty()) {
                if (TerminalV14.host != null) {
                    TerminalV14.host.onExternalText(text);
                } else {
                    TerminalV14.pendingText = text;
                }
                Intent open = new Intent(this, TerminalActivity.class);
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(open);
            }
            finish();
        }
    }

    // ------------------------------------------------------------------
    // Launcher shortcut trampoline (exported; forwards to terminal)
    // ------------------------------------------------------------------

    public static class ShortcutActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent open = new Intent(this, TerminalActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            String hostId = getIntent() != null
                    ? getIntent().getStringExtra("host_id") : null;
            if (hostId != null) open.putExtra("host_id", hostId);
            if (getIntent() != null
                    && (getIntent().getBooleanExtra("quick_connect", false)
                    || "true".equals(getIntent()
                    .getStringExtra("quick_connect"))))
                open.putExtra("quick_connect", true);
            startActivity(open);
            finish();
        }
    }

    // ------------------------------------------------------------------
    // USB serial terminal
    // ------------------------------------------------------------------

    public static class SerialActivity extends TerminalHub.Base {
        private final Handler ui = new Handler(Looper.getMainLooper());
        private TextView output;
        private ScrollView outputScroll;
        private EditText input;
        private UsbSerialPort port;
        private UsbDeviceConnection connection;
        private volatile boolean reading;
        private String hostLabel = "Serial";

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String hostId = getIntent() != null
                    ? getIntent().getStringExtra("host_id") : null;
            JSONObject host = TerminalHub.findById(
                    TerminalHub.loadHostsMigrated(this), hostId);
            int baud = 115200;
            if (host != null) {
                hostLabel = host.optString("label").isEmpty()
                        ? getString(R.string.v14_serial)
                        : host.optString("label");
                baud = host.optInt("serialBaud", 115200);
            }
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(scheme.bg);
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setBackgroundColor(scheme.bar());
            header.setPadding(dp(12), 0, dp(8), 0);
            header.addView(text(getString(R.string.v14_serial) + " · "
                            + hostLabel, 16f, scheme.text(), true),
                    new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button close = button(s(R.string.term_close), false);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            header.addView(close, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
            root.addView(header, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(12), dp(8), dp(12), dp(8));
            final EditText baudField = field(form,
                    s(R.string.v14_serial_baud), String.valueOf(baud));
            baudField.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText dataBits = field(form, "Data bits (5-8)", "8");
            dataBits.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText stopBits = field(form, "Stop bits (1/2)", "1");
            stopBits.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText parity = field(form,
                    "Parity (none/even/odd/mark/space)", "none");
            Button connect = button(s(R.string.v14_serial_connect), true);
            connect.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int b = parseInt(baudField.getText().toString(), 115200);
                    int d = parseInt(dataBits.getText().toString(), 8);
                    int st = parseInt(stopBits.getText().toString(), 1);
                    connectSerial(b, d, st,
                            parity.getText().toString().trim());
                }
            });
            form.addView(connect, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
            root.addView(form);

            output = text("", 13f, scheme.fg, false);
            output.setTypeface(android.graphics.Typeface.MONOSPACE);
            output.setTextIsSelectable(true);
            output.setPadding(dp(12), dp(8), dp(12), dp(8));
            outputScroll = new ScrollView(this);
            outputScroll.setBackgroundColor(scheme.bg);
            outputScroll.addView(output);
            root.addView(outputScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            LinearLayout sendRow = new LinearLayout(this);
            sendRow.setOrientation(LinearLayout.HORIZONTAL);
            sendRow.setPadding(dp(8), dp(4), dp(8), dp(8));
            input = new EditText(this);
            input.setHint("…");
            input.setTextColor(scheme.text());
            input.setHintTextColor(scheme.subText());
            input.setBackground(pill(scheme.surface(), 8));
            input.setPadding(dp(12), dp(10), dp(12), dp(10));
            sendRow.addView(input, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button send = button(s(R.string.term_run), true);
            send.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sendSerial(input.getText().toString() + "\r\n");
                    input.setText("");
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
            slp.setMarginStart(dp(8));
            sendRow.addView(send, slp);
            root.addView(sendRow);
            setContentView(root);
        }

        private int parseInt(String text, int fallback) {
            try { return Integer.parseInt(text.trim()); }
            catch (Exception e) { return fallback; }
        }

        private void appendOutput(final String text) {
            ui.post(new Runnable() {
                @Override public void run() {
                    String current = output.getText().toString() + text;
                    if (current.length() > 60000)
                        current = current.substring(current.length() - 60000);
                    output.setText(current);
                    outputScroll.post(new Runnable() {
                        @Override public void run() {
                            outputScroll.fullScroll(View.FOCUS_DOWN);
                        }
                    });
                }
            });
        }

        private void connectSerial(final int baud, final int dataBits,
                                   final int stopBits, final String parity) {
            final UsbManager manager = (UsbManager)
                    getSystemService(Context.USB_SERVICE);
            if (manager == null) {
                toast(s(R.string.v14_serial_none));
                return;
            }
            List<UsbSerialDriver> drivers = UsbSerialProber
                    .getDefaultProber().findAllDrivers(manager);
            if (drivers.isEmpty()) {
                toast(s(R.string.v14_serial_none));
                appendOutput(s(R.string.v14_serial_none) + "\n");
                return;
            }
            final UsbSerialDriver driver = drivers.get(0);
            final UsbDevice device = driver.getDevice();
            if (!manager.hasPermission(device)) {
                String action = "com.mdauto.SERIAL_PERMISSION";
                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override public void onReceive(Context c,
                                                    Intent intent) {
                        try { unregisterReceiver(this); }
                        catch (Exception ignored) { }
                        if (intent.getBooleanExtra(
                                UsbManager.EXTRA_PERMISSION_GRANTED, false))
                            openPort(manager, driver, baud, dataBits,
                                    stopBits, parity);
                        else
                            toast(s(R.string.v14_serial_none));
                    }
                };
                IntentFilter filter = new IntentFilter(action);
                if (Build.VERSION.SDK_INT >= 33)
                    registerReceiver(receiver, filter, RECEIVER_EXPORTED);
                else
                    registerReceiver(receiver, filter);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 31
                        ? PendingIntent.FLAG_MUTABLE : 0);
                manager.requestPermission(device, PendingIntent
                        .getBroadcast(this, 0, new Intent(action), flags));
                return;
            }
            openPort(manager, driver, baud, dataBits, stopBits, parity);
        }

        private void openPort(final UsbManager manager,
                              final UsbSerialDriver driver, final int baud,
                              final int dataBits, final int stopBits,
                              final String parity) {
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        connection = manager.openDevice(driver.getDevice());
                        if (connection == null)
                            throw new Exception("Could not open USB device");
                        port = driver.getPorts().get(0);
                        port.open(connection);
                        int parityValue = UsbSerialPort.PARITY_NONE;
                        if ("even".equalsIgnoreCase(parity))
                            parityValue = UsbSerialPort.PARITY_EVEN;
                        else if ("odd".equalsIgnoreCase(parity))
                            parityValue = UsbSerialPort.PARITY_ODD;
                        else if ("mark".equalsIgnoreCase(parity))
                            parityValue = UsbSerialPort.PARITY_MARK;
                        else if ("space".equalsIgnoreCase(parity))
                            parityValue = UsbSerialPort.PARITY_SPACE;
                        port.setParameters(baud,
                                Math.max(5, Math.min(8, dataBits)),
                                stopBits == 2 ? UsbSerialPort.STOPBITS_2
                                        : UsbSerialPort.STOPBITS_1,
                                parityValue);
                        reading = true;
                        TerminalHub.log(SerialActivity.this, "session",
                                "Serial connected " + baud + " baud");
                        appendOutput("— " + baud + " baud —\n");
                        byte[] buffer = new byte[4096];
                        while (reading && port != null) {
                            int n = port.read(buffer, 500);
                            if (n > 0)
                                appendOutput(new String(buffer, 0, n,
                                        StandardCharsets.UTF_8));
                        }
                    } catch (Exception e) {
                        appendOutput("Error: " + e.getMessage() + "\n");
                    }
                }
            }, "serial-read").start();
        }

        private void sendSerial(final String text) {
            if (port == null) {
                toast(s(R.string.v14_serial_none));
                return;
            }
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        port.write(text.getBytes(StandardCharsets.UTF_8),
                                2000);
                    } catch (Exception e) {
                        appendOutput("Error: " + e.getMessage() + "\n");
                    }
                }
            }).start();
        }

        @Override protected void onDestroy() {
            reading = false;
            new Thread(new Runnable() {
                @Override public void run() {
                    try { if (port != null) port.close(); }
                    catch (Exception ignored) { }
                    try {
                        if (connection != null) connection.close();
                    } catch (Exception ignored) { }
                }
            }).start();
            super.onDestroy();
        }
    }
}

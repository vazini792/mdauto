package com.mdauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.util.HashMap;
import java.util.Map;

/** Manifest receivers: boot, power, SMS. Original MDAuto code. */
public class Receivers {

    public static class BootReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            Engine.scheduleAlarms(ctx);
            MonitorService.start(ctx);
            Extras.refreshWidgets(ctx);
            Engine.fire(ctx, "device_boot", -1);
            TerminalV15.onBoot(ctx);
            TerminalV15.HostWidgetProvider.refreshAll(ctx);
        }
    }

    public static class PowerReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (Intent.ACTION_POWER_CONNECTED.equals(intent.getAction()))
                Engine.fire(ctx, "charger_on", -1);
            else if (Intent.ACTION_POWER_DISCONNECTED.equals(intent.getAction()))
                Engine.fire(ctx, "charger_off", -1);
        }
    }

    /** Incoming SMS. Needs RECEIVE_SMS permission. Sets {sms_sender}/{sms_body}. */
    public static class SmsReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            try {
                SmsMessage[] msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent);
                if (msgs == null || msgs.length == 0) return;
                String sender = msgs[0].getOriginatingAddress();
                StringBuilder body = new StringBuilder();
                for (SmsMessage m : msgs) body.append(m.getMessageBody());
                Map<String, String> vars = new HashMap<>();
                vars.put("sms_sender", sender == null ? "" : sender);
                vars.put("sms_body", body.toString());
                Vars.set(ctx, "sms_sender", vars.get("sms_sender"));
                Vars.set(ctx, "sms_body", vars.get("sms_body"));
                Engine.fireText(ctx, "sms_received",
                        vars.get("sms_sender") + "|" + body, vars);
            } catch (Exception ignored) {}
        }
    }

    /** App updated / clock or timezone changed: re-arm alarms+monitor. */
    public static class SystemChangeReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            Engine.scheduleAlarms(ctx);
            MonitorService.start(ctx);
            Extras.refreshWidgets(ctx);
            V7Components.refreshWidgets(ctx);
            V7Components.publishDynamicShortcuts(ctx);
        }
    }

    public static int batteryPercent(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level < 0 || scale <= 0) return -1;
        return level * 100 / scale;
    }

    public static boolean isCharging(Context ctx) {
        try {
            Intent i = ctx.registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i == null) return false;
            int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
        } catch (Exception e) { return false; }
    }
}

package com.mdauto;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires a time / interval / sunrise / sunset trigger item
 *  (trigger + macro constraints and AND-group latching enforced via
 *  Engine.fireTriggerItemById) and reschedules the next occurrence. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        String id = intent.getStringExtra("macroId");
        String triggerId = intent.getStringExtra("triggerId");
        String triggerType = intent.getStringExtra("triggerType");
        Macro m = id == null ? null : Store.byId(ctx, id);
        if (m != null && m.enabled && !"block".equals(m.kind)) {
            java.util.Map<String, String> vars = new java.util.HashMap<>();
            vars.put("trigger_type",
                    triggerType == null ? m.trigger : triggerType);
            vars.put("alarm_time",
                    String.valueOf(System.currentTimeMillis()));
            Engine.fireTriggerItemById(ctx, id, triggerId, vars);
        }
        Engine.scheduleAlarms(ctx);
    }
}

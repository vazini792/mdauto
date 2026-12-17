#!/usr/bin/env python3
"""Simulation test for the MDAuto importer (Importer.java / ImportMapping.java).

This does not run the Java code; it mirrors the documented conversion rules
in Python, driven by the *actual* mapping table parsed out of
ImportMapping.java, and cross-checks that table against Appendix A of
SCAN-REPORT.md. It verifies the fixture macro converts to the expected
MDAuto trigger/action sequence, plus a synthetic export wrapper and a
synthetic full-backup container.

Run: python3 tools/test_import.py   (from the mdauto project root, or anywhere)
"""
import collections
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FIXTURE = ROOT.parent / "your_files" / "TelegramX-Login.macro"


# ---------------------------------------------------------------- mapping

def load_mapping():
    """Parse ImportMapping.java put(...) rows -> {classType: (kind, proposed, target)}."""
    src = (ROOT / "src/com/mdauto/ImportMapping.java").read_text(encoding="utf-8")
    rows = re.findall(
        r'put\("([^"]+)",\s*"(trigger|action|constraint)",\s*"([^"]+)",\s*("[^"]+"|PLACEHOLDER)\);',
        src)
    mapping = {}
    for cls, kind, proposed, target in rows:
        assert cls not in mapping, f"duplicate mapping row {cls}"
        mapping[cls] = (kind, proposed,
                        "placeholder" if target == "PLACEHOLDER" else target.strip('"'))
    return mapping


def load_appendix():
    scan = (ROOT / "SCAN-REPORT.md").read_text(encoding="utf-8")
    rows = re.findall(r"\| `([^`]+)` \| `(trigger|action|constraint):([^`]+)` \|",
                      scan.split("## Appendix A")[1])
    return {cls: (kind, proposed) for cls, kind, proposed in rows}


def check_mapping_table(mapping):
    appendix = load_appendix()
    assert len(appendix) == 451, f"Appendix A rows: {len(appendix)}"
    assert set(mapping) == set(appendix), (
        f"mapping/appendix mismatch: only-in-mapping={set(mapping)-set(appendix)} "
        f"only-in-appendix={set(appendix)-set(mapping)}")
    for cls, (kind, proposed) in appendix.items():
        mkind, mproposed, _ = mapping[cls]
        assert (mkind, mproposed) == (kind, proposed), cls
    kinds = collections.Counter(k for k, _, _ in mapping.values())
    assert kinds == {"trigger": 137, "action": 222, "constraint": 92}, kinds
    mapped = collections.Counter(k for k, _, t in mapping.values() if t != "placeholder")
    print(f"mapping table: 451 entries {dict(kinds)}; "
          f"mapped to MDAuto IDs: {sum(mapped.values())} {dict(mapped)}; "
          f"placeholder: {451 - sum(mapped.values())}")

    # Every mapped target must be a real MDAuto ID from Macro.java.
    macro_src = (ROOT / "src/com/mdauto/Macro.java").read_text(encoding="utf-8")
    v5_src = (ROOT / "src/com/mdauto/V5.java").read_text(encoding="utf-8")
    v6_src = (ROOT / "src/com/mdauto/V6.java").read_text(encoding="utf-8")
    valid = {}
    for name, v5name, kind in (("TRIGGERS", "TRIGGER_IDS", "trigger"),
                               ("ACTIONS", "ACTION_IDS", "action"),
                               ("CONSTRAINTS", "CONSTRAINT_IDS", "constraint")):
        # Macro arrays are concat(concat(new String[]{...}, V5.<...>_IDS),
        # V6.<...>_IDS)
        body = re.search(name + r" = concat\(concat\(new String\[\]\{(.*?)\}, V5\.",
                         macro_src, re.S).group(1)
        v5body = re.search(v5name + r" = \{(.*?)\};", v5_src, re.S).group(1)
        v6body = re.search(v5name + r" = \{(.*?)\};", v6_src, re.S).group(1)
        valid[kind] = (set(re.findall(r'"([^"]+)"', body))
                       | set(re.findall(r'"([^"]+)"', v5body))
                       | set(re.findall(r'"([^"]+)"', v6body)))
    for cls, (kind, _, target) in mapping.items():
        if target != "placeholder":
            assert target in valid[kind], f"{cls} -> {target} not in Macro {kind} IDs"
    print(f"engine IDs: {{ {', '.join(f'{k}: {len(v)}' for k, v in valid.items())} }}; "
          "all mapped targets valid")

    # Hand-tuned list in Importer.java: >= 50, all known + mapped.
    importer_src = (ROOT / "src/com/mdauto/Importer.java").read_text(encoding="utf-8")
    block = re.search(r"HAND_TUNED = \{(.*?)\};", importer_src, re.S).group(1)
    hand = re.findall(r'"([A-Za-z0-9]+(?:Trigger|Action|Constraint)|SetPriorityMode)"', block)
    assert len(hand) >= 50, f"hand-tuned types: {len(hand)}"
    for cls in hand:
        assert cls in mapping and mapping[cls][2] != "placeholder", cls
    print(f"hand-tuned field mappers: {len(hand)} class types")
    assert sum(mapped.values()) == 447, mapped
    assert mapped == {"trigger": 133, "action": 222, "constraint": 92}, mapped
    assert len(hand) == 445, len(hand)
    # Only the 4 infeasible triggers remain placeholders.
    assert {cls for cls, (_, _, t) in mapping.items() if t == "placeholder"} == {
        "DialNumberTrigger", "HomeButtonLongPressTrigger",
        "PowerButtonLongPressTrigger", "PowerButtonToggleTrigger"}
    return mapped


# ------------------------------------------------------- conversion mirror
# Mirrors Importer.java rules for the types exercised here. Target IDs come
# from the parsed mapping table; dynamic variants follow the same field
# rules as the Java hand mappers.

def convert_trigger(item, mapping):
    cls = item.get("m_classType", "")
    kind, _, target = mapping.get(cls, (None, None, "placeholder"))
    if kind != "trigger" or target == "placeholder" or item.get("m_isDisabled"):
        return None
    if cls == "EmptyTrigger":
        return ("manual", "")
    if cls == "SystemTimeTrigger":
        return ("time", "%02d:%02d" % (item.get("m_hour", 0), item.get("m_minute", 0)))
    if cls == "BatteryLevelTrigger":
        return ("battery_high" if item.get("m_above") else "battery_low",
                str(item.get("m_batteryLevel", "")))
    if cls == "ScreenOnOffTrigger":
        return ("screen_on" if item.get("m_screenOn", True) else "screen_off", "")
    if cls == "BatteryTemperatureTrigger":
        return ("battery_temp_below" if item.get("decreasesTo")
                else "battery_temp_above", str(item.get("temperature", "")))
    if cls == "ApplicationInstalledRemovedTrigger":
        kind = ("app_updated" if item.get("m_updated")
                else "app_installed" if item.get("m_installed", True)
                else "app_removed")
        return (kind, ",".join(item.get("m_packageNameList", [])))
    if cls == "SensorTrigger":
        mode = {0: "above", 1: "below"}.get(item.get("comparisonOption", 0), "above")
        return ("sensor_threshold",
                f"{item.get('sensorType')}|{mode}|{item.get('triggerValue')}")
    if cls == "ToastTrigger":
        return ("toast_shown", item.get("m_text", ""))
    if cls == "MqttMessageTrigger":
        return ("mqtt_message",
                f"{item.get('m_host')}:{item.get('m_port', 1883)}|{item.get('m_topic')}")
    if cls == "VariableTrigger":
        var = item.get("m_variable", {}).get("m_name", "")
        if item.get("m_anyValueChange"):
            return ("variable_changed", var)
        return ("variable_changed", f"{var}|==|{item.get('m_stringValue','')}")
    return (target, "")


def convert_action(item, mapping):
    cls = item.get("m_classType", "")
    kind, _, target = mapping.get(cls, (None, None, "placeholder"))
    if kind != "action" or target == "placeholder" or item.get("m_isDisabled"):
        return ("placeholder", cls, json.dumps(item))
    if cls in ("LaunchActivityAction", "LaunchAppActivityAction"):
        pkg = item.get("m_packageToLaunch") or item.get("m_packageName", "")
        act = item.get("m_activityClass") or item.get("m_className")
        return ("open_activity", f"{pkg}/{act}", "") if act else ("open_app", pkg, "")
    if cls == "PauseAction":
        secs = item.get("m_delayInSeconds", 0) + item.get("m_delayInMilliSeconds", 0) / 1000
        return ("wait", ("%g" % secs), "")
    if cls == "UIInteractionAction":
        cfg = item.get("uiInteractionConfiguration", {})
        ctype = cfg.get("type", "")
        if ctype == "Paste" or item.get("action") == 4:
            return ("ui_paste", cfg.get("text", ""), "")
        if cfg.get("viewId"):
            return ("ui_click", "id:" + cfg["viewId"], "")
        return ("ui_click", cfg.get("textContent", ""), "")
    if cls == "ToastAction":
        return ("toast", magic(item.get("m_text", "")), "")
    if cls == "ShellScriptAction":
        kind = ("shizuku_shell" if item.get("useShizuku")
                else "root_shell" if item.get("m_nonRoot") is False
                else "shell")
        return (kind, item.get("m_script", ""),
                item.get("m_variableToSaveResponse",
                         item.get("m_outputVariable", "")))
    if cls == "HttpRequestAction":
        method = str(item.get("m_method", "GET")).upper()
        if method == "GET" and not item.get("m_body"):
            return ("http_get", item.get("m_url", ""), item.get("m_outputVariable", ""))
        return ("http_request", item.get("m_url", ""), method)
    if cls == "SendSMSAction":
        return ("send_sms", item.get("m_phoneNumber", ""), item.get("m_message", ""))
    if cls == "IfConditionAction":
        conds = item.get("m_constraintList", [])
        if len(conds) == 1 and conds[0].get("m_classType") in (
                "MacroDroidVariableConstraint", "CompareValueConstraint"):
            c = conds[0]
            return ("if", f"{c.get('m_variableName','')}|{c.get('m_operator','==')}|{c.get('m_value','')}", "")
        return ("placeholder", cls, json.dumps(item))
    if cls in ("ElseAction", "EndIfAction", "EndLoopAction",
               "BreakFromLoopAction", "ContinueLoopAction"):
        return (target, "", "")
    if cls == "LoopAction":
        return ("loop", str(item.get("m_loopCount", item.get("m_count", 1))), "")
    if cls == "VibrateAction":
        return ("vibrate", str(item.get("m_duration", 500)), "")
    if cls == "SetAirplaneModeAction":
        return ("set_airplane_mode", "on" if item.get("m_enabled", True) else "off", "")
    if cls == "MutexAction":
        return ("mutex_lock", item.get("m_name", "default"), "")
    if cls == "RebootAction":
        return ("reboot_device", "", "")
    if cls == "JavaScriptAction":
        return ("javascript", item.get("scriptText", ""),
                item.get("stringVariableName", ""))
    if cls == "NotificationInteractionAction":
        return ("notification_click", item.get("packageName", ""),
                str(item.get("actionsOption", "")))
    if cls == "SendIntentAction":
        extras = ",".join(
            f"{item[f'm_extra{i}Name']}={item[f'm_extra{i}Value']}"
            for i in range(1, 4) if item.get(f"m_extra{i}Name"))
        return ("send_intent",
                f"{item.get('m_action','')}|{item.get('m_packageName','')}|{extras}",
                item.get("m_target", "Broadcast").lower())
    if cls == "DisableCategoryAction":
        return ("enable_category" if item.get("m_state") == 0
                else "disable_category", item.get("m_category", ""), "")
    return (target, item.get("m_text", ""), "")


def magic(text):
    return re.sub(r"\{(?:v|lv)=([A-Za-z0-9_]+)(?:\[[^}]*\])?\}", r"{\1}", text or "")


def variable_value(var):
    """Mirror of Importer.variableValue for the synthetic shapes below."""
    t = var.get("m_type", var.get("type"))
    if t == 0:
        return "true" if var.get("m_booleanValue", var.get("value")) else "false"
    if t == 1:
        return str(int(var.get("m_intValue", var.get("value", 0))))
    if t == 3:
        return "%g" % float(var.get("m_decimalValue", var.get("value", 0)))
    if t in (4, 5) or "entries" in var:
        entries = var.get("entries", [])
        if t == 5 or var.get("isArray"):
            pairs = sorted((int(e.get("key", i)), entry_value(e))
                           for i, e in enumerate(entries))
            return json.dumps([v for _, v in pairs])
        return json.dumps({e["key"]: entry_value(e) for e in entries})
    if t == 6:
        return "#%08X" % (int(var.get("m_colorValue", var.get("value", 0))) & 0xFFFFFFFF)
    return str(var.get("m_stringValue", var.get("value", "")))


def entry_value(entry):
    nested = entry.get("variable")
    if isinstance(nested, dict):
        s = variable_value(nested)
        try:
            return json.loads(s) if s[:1] in "{[" else s
        except json.JSONDecodeError:
            return s
    return str(entry.get("value", ""))


def convert_constraint(item, mapping):
    cls = item.get("m_classType", "")
    kind, _, target = mapping.get(cls, (None, None, "placeholder"))
    if kind != "constraint" or target == "placeholder" or item.get("m_isDisabled"):
        return ("placeholder", cls)
    if cls == "WifiConstraint" and item.get("m_wifiState") == 2:
        return ("ssid_match", item.get("m_SSID", ""))
    if cls == "CompareValueConstraint":
        op = {0: "==", 1: "!=", 2: "<", 3: ">", 4: "contains"}.get(
            item.get("comparisonType", 0), "==")
        return ("compare_value",
                f"{item.get('value1','')}|{op}|{item.get('value2','')}")
    if cls == "SystemSettingConstraint":
        table = {0: "system", 1: "secure", 2: "global"}[item.get("tableOption", 0)]
        return ("system_setting",
                f"{table}:{item.get('settingString','')}|==|{item.get('valueString','')}")
    if cls == "DayOfMonthConstraint":
        days = ",".join(str(i + 1) for i, on in enumerate(
            item.get("m_daysOfMonth", [])) if on)
        return ("day_of_month", days)
    if cls == "LogicConstraint":
        leaves = []
        for child in item.get("m_constraintList", []):
            conv = convert_constraint(child, mapping)
            leaves.append(conv[0] + (":" + conv[1] if conv[1] else ""))
        joiner = " OR " if item.get("m_operator") == "or" else " AND "
        return ("logic", joiner.join(leaves))
    if cls == "BatteryTemperatureConstraint":
        return ("battery_temp_gte" if item.get("greaterThan", True)
                else "battery_temp_lte", str(item.get("temperature", "")))
    return (target, "")


def convert_macro(macro, mapping):
    triggers = [convert_trigger(t, mapping) for t in macro.get("m_triggerList", [])]
    triggers = [t for t in triggers if t]
    actions = [convert_action(a, mapping) for a in macro.get("m_actionList", [])]
    return {
        "name": macro.get("m_name", "Imported macro"),
        "category": macro.get("m_category", ""),
        "enabled": macro.get("m_enabled", True),
        "trigger": triggers[0] if triggers else ("manual", ""),
        "actions": actions,
        "constraints": [convert_constraint(c, mapping)
                        for c in macro.get("m_constraintList", [])],
        "placeholders": sum(1 for a in actions if a[0] == "placeholder"),
    }


# ------------------------------------------------------------------- tests

def test_fixture(mapping):
    macro = json.loads(FIXTURE.read_text(encoding="utf-8"))
    result = convert_macro(macro, mapping)
    print(f"\nfixture: {FIXTURE.name}")
    print(f"  name={result['name']!r} category={result['category']!r} "
          f"enabled={result['enabled']} trigger={result['trigger']}")
    for i, (typ, param, param2) in enumerate(result["actions"], 1):
        shown = "<redacted>" if typ == "ui_paste" else param
        print(f"  {i:2d}. {typ:12s} {shown!r}" + (f" | {param2!r}" if param2 else ""))
    assert result["trigger"] == ("manual", ""), result["trigger"]
    types = [a[0] for a in result["actions"]]
    expected = ["open_app", "wait", "ui_click", "wait", "ui_paste", "wait",
                "ui_click", "wait", "ui_click", "wait", "ui_click"]
    assert types == expected, f"{types} != {expected}"
    assert len(types) == 11 and result["placeholders"] == 0
    assert result["actions"][0][1] == "org.thunderdog.challegram"
    assert [a[1] for a in result["actions"] if a[0] == "wait"] == ["3", "2", "1", "2", "1"]
    assert [a[1] for a in result["actions"] if a[0] == "ui_click"] == \
        ["Start Messaging", "Next", "OK", "Yes"]
    assert result["actions"][4][1], "ui_paste text must be preserved"
    print("  OK: 1 macro, manual trigger, 11 actions, 0 placeholders")


def test_wrapper(mapping):
    wrapper = {
        "macroExportVersion": 1,
        "macro": {
            "m_GUID": 112233445566778,
            "m_name": "Synthetic",
            "m_category": "Tests",
            "m_enabled": True,
            "localVariables": [
                {"m_name": "greeting", "m_type": 2, "m_stringValue": "hi"},
            ],
            "m_triggerList": [
                {"m_classType": "SystemTimeTrigger", "m_hour": 8, "m_minute": 30,
                 "m_constraintList": [], "m_isDisabled": False},
            ],
            "m_actionList": [
                {"m_classType": "ToastAction", "m_text": "{lv=greeting} {v=count}",
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "ShellScriptAction", "m_script": "echo ok",
                 "m_outputVariable": "shell_out",
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "HttpRequestAction", "m_url": "https://example.com",
                 "m_method": "GET", "m_outputVariable": "resp",
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "SendSMSAction", "m_phoneNumber": "123",
                 "m_message": "hello", "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "VibrateAction", "m_duration": 250,
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "PowerButtonToggleTrigger",
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "ToastAction", "m_text": "never runs",
                 "m_constraintList": [], "m_isDisabled": True},
                {"m_classType": "IfConditionAction",
                 "m_constraintList": [{"m_classType": "MacroDroidVariableConstraint",
                                       "m_variableName": "count",
                                       "m_operator": ">", "m_value": "10",
                                       "m_isDisabled": False}],
                 "m_isDisabled": False},
                {"m_classType": "ToastAction", "m_text": "big",
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "ElseAction", "m_constraintList": [],
                 "m_isDisabled": False},
                {"m_classType": "LoopAction", "m_loopCount": 3,
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "VibrateAction", "m_duration": 100,
                 "m_constraintList": [], "m_isDisabled": False},
                {"m_classType": "EndLoopAction", "m_constraintList": [],
                 "m_isDisabled": False},
                {"m_classType": "EndIfAction", "m_constraintList": [],
                 "m_isDisabled": False},
            ],
            "m_constraintList": [
                {"m_classType": "BatteryLevelConstraint", "m_batteryLevel": 20,
                 "m_above": True, "m_constraintList": [], "m_isDisabled": False},
            ],
        },
        "globalVariables": [
            {"m_name": "count", "m_type": 1, "m_intValue": 42},
            {"m_name": "flag", "m_type": 0, "m_booleanValue": True},
            {"m_name": "ratio", "m_type": 3, "m_decimalValue": 1.5},
            {"m_name": "label", "m_type": 2, "m_stringValue": "x"},
            {"m_name": "accent", "m_type": 6, "m_colorValue": -16711936},
            {"m_name": "prefs", "m_type": 4, "entries": [
                {"key": "theme", "variable": {"type": "StringValue",
                                              "m_stringValue": "dark"}},
                {"key": "level", "variable": {"m_type": 1, "m_intValue": 3}},
            ]},
            {"m_name": "items", "m_type": 5, "isArray": True, "entries": [
                {"key": "1", "variable": {"m_type": 2, "m_stringValue": "b"}},
                {"key": "0", "variable": {"m_type": 2, "m_stringValue": "a"}},
            ]},
        ],
        "userIcons": [],
    }
    # Sniff like Importer.parse: wrapper keys -> macro + globalVariables.
    assert "macroExportVersion" in wrapper and "macro" in wrapper
    result = convert_macro(wrapper["macro"], mapping)
    variables = {v["m_name"]: variable_value(v) for v in wrapper["globalVariables"]}
    for v in wrapper["macro"]["localVariables"]:
        variables[v["m_name"]] = variable_value(v)
    print("\nsynthetic wrapper:")
    print(f"  trigger={result['trigger']} actions={[a[0] for a in result['actions']]}")
    print(f"  variables={variables}")
    assert result["trigger"] == ("time", "08:30")
    assert [a[0] for a in result["actions"]] == [
        "toast", "shell", "http_get", "send_sms", "vibrate",
        "placeholder", "placeholder",  # unmapped + disabled
        "if", "toast", "else", "loop", "vibrate", "end_loop", "endif"]
    assert result["actions"][7][1] == "count|>|10"
    assert result["actions"][10][1] == "3"
    assert result["actions"][0][1] == "{greeting} {count}", result["actions"][0]
    assert result["placeholders"] == 2
    # Placeholder preserves original JSON.
    assert json.loads(result["actions"][5][2])["m_classType"] == "PowerButtonToggleTrigger"
    assert variables == {
        "count": "42", "flag": "true", "ratio": "1.5", "label": "x",
        "accent": "#FF00FF00", "greeting": "hi",
        "prefs": '{"theme": "dark", "level": "3"}',  # dict values are strings in Vars
        "items": '["a", "b"]',
    }, variables
    print("  OK: wrapper sniffed, magic text rewritten, variables incl. "
          "dict/array/color converted, placeholders preserved")


def test_backup_sniff(mapping):
    backup = {
        "macros": [{
            "m_GUID": 99, "m_name": "Backup macro", "m_category": "Home",
            "m_enabled": False,
            "m_triggerList": [{"m_classType": "ScreenOnOffTrigger",
                               "m_screenOn": False, "m_constraintList": [],
                               "m_isDisabled": False}],
            "m_actionList": [{"m_classType": "ToastAction", "m_text": "yo",
                              "m_constraintList": [], "m_isDisabled": False}],
            "m_constraintList": [],
        }],
        "categories": [{"m_name": "Home"}, "Work"],
        "globalVariables": {"city": "Tehran"},
        "settings": {"theme": "dark"},
    }
    # Sniff like Importer.parse backup branch.
    assert "macros" in backup and "categories" in backup
    results = [convert_macro(m, mapping) for m in backup["macros"]]
    categories = [c["m_name"] if isinstance(c, dict) else c
                  for c in backup["categories"]]
    print("\nsynthetic backup:")
    print(f"  macros={[r['name'] for r in results]} trigger={results[0]['trigger']} "
          f"categories={categories} variables={backup['globalVariables']}")
    assert len(results) == 1 and results[0]["trigger"] == ("screen_off", "")
    assert results[0]["enabled"] is False
    assert categories == ["Home", "Work"]
    print("  OK: backup sections sniffed (macros/categories/globalVariables)")


def test_v4_types(mapping):
    macro = {
        "m_name": "V4 synthetic", "m_category": "Tests", "m_enabled": True,
        "m_triggerList": [{
            "m_classType": "BatteryTemperatureTrigger", "option": 0,
            "temperature": 42, "decreasesTo": False,
            "m_constraintList": [], "m_isDisabled": False}],
        "m_actionList": [
            {"m_classType": "JavaScriptAction",
             "scriptText": "setVariable('x', 1); 42",
             "stringVariableName": "js_out",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "NotificationInteractionAction",
             "packageName": "com.example", "actionsOption": 1,
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "SendIntentAction", "m_target": "Broadcast",
             "m_action": "com.example.PING", "m_packageName": "com.example",
             "m_extra1Name": "count", "m_extra1Value": "3",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "ShellScriptAction", "m_script": "id",
             "m_nonRoot": False, "m_variableToSaveResponse": "root_out",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "DisableCategoryAction", "m_category": "Home",
             "m_state": 0, "m_constraintList": [], "m_isDisabled": False},
        ],
        "m_constraintList": [
            {"m_classType": "WifiConstraint", "m_wifiState": 2,
             "m_SSID": "HomeWifi", "m_isDisabled": False},
            {"m_classType": "CompareValueConstraint", "value1": "{v=count}",
             "value2": "10", "comparisonType": 3, "m_isDisabled": False},
            {"m_classType": "SystemSettingConstraint", "tableOption": 2,
             "settingString": "airplane_mode_on", "valueString": "0",
             "equalityCheckOption": 0, "m_isDisabled": False},
            {"m_classType": "DayOfMonthConstraint",
             "m_daysOfMonth": [True] + [False] * 13 + [True] + [False] * 16,
             "m_isDisabled": False},
        ],
    }
    result = convert_macro(macro, mapping)
    print("\nv4 synthetic:")
    print(f"  trigger={result['trigger']} actions={result['actions']}")
    print(f"  constraints={result['constraints']}")
    assert result["trigger"] == ("battery_temp_above", "42")
    assert [a[0] for a in result["actions"]] == [
        "javascript", "notification_click", "send_intent",
        "root_shell", "enable_category"]
    assert result["actions"][2][1] == "com.example.PING|com.example|count=3"
    assert result["constraints"] == [
        ("ssid_match", "HomeWifi"),
        ("compare_value", "{v=count}|>|10"),
        ("system_setting", "global:airplane_mode_on|==|0"),
        ("day_of_month", "1,15")]
    assert result["placeholders"] == 0
    print("  OK: v4 trigger/actions/constraints convert with no placeholders")


def test_v5_types(mapping):
    macro = {
        "m_name": "V5 synthetic", "m_category": "Tests", "m_enabled": True,
        "m_triggerList": [{
            "m_classType": "ToastTrigger", "m_text": "hello",
            "m_constraintList": [], "m_isDisabled": False}],
        "m_actionList": [
            {"m_classType": "SetAirplaneModeAction", "m_enabled": True,
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "MutexAction", "m_name": "job",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "RebootAction",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "AiLlmQueryAction", "m_prompt": "hi",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "PowerButtonToggleTrigger",
             "m_constraintList": [], "m_isDisabled": False},
        ],
        "m_constraintList": [
            {"m_classType": "LogicConstraint", "m_operator": "or",
             "m_constraintList": [
                 {"m_classType": "WifiConstraint", "m_wifiState": 0,
                  "m_isDisabled": False},
                 {"m_classType": "ScreenOnOffConstraint",
                  "m_screenOn": True, "m_isDisabled": False}],
             "m_isDisabled": False},
            {"m_classType": "HotspotConstraint",
             "m_constraintList": [], "m_isDisabled": False},
        ],
    }
    # WifiConstraint mirror: state 0 -> wifi_connected (target), screen on.
    result = convert_macro(macro, mapping)
    print("\nv5 synthetic:")
    print(f"  trigger={result['trigger']} actions={result['actions']}")
    print(f"  constraints={result['constraints']}")
    assert result["trigger"] == ("toast_shown", "hello")
    assert [a[0] for a in result["actions"]] == [
        "set_airplane_mode", "mutex_lock", "reboot_device", "ai_text",
        "placeholder"]  # power-button trigger as action: kind mismatch
    assert result["actions"][0][1] == "on"
    assert result["actions"][1][1] == "job"
    assert result["constraints"][0][0] == "logic"
    assert " OR " in result["constraints"][0][1], result["constraints"]
    # Unknown/placeholder constraint type name stays placeholder.
    assert result["constraints"][1][0] == "placeholder"
    print("  OK: v5 trigger/actions/logic convert; unmapped stays placeholder")


def test_v6_types(mapping):
    macro = {
        "m_name": "V6 synthetic", "m_category": "Tests", "m_enabled": True,
        "m_triggerList": [{
            "m_classType": "ScreenshotContentTrigger", "m_text": "hello",
            "m_constraintList": [], "m_isDisabled": False}],
        "m_actionList": [
            {"m_classType": "WaitUntilTriggerAction", "m_timeout": 30,
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "SetMacroDroidIconAction", "m_iconName": "bolt",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "WebHook2wayResponseAction", "m_text": "ok",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "TranscribeAudioAction",
             "m_filePath": "note.m4a",
             "m_constraintList": [], "m_isDisabled": False},
            {"m_classType": "DialNumberTrigger",
             "m_constraintList": [], "m_isDisabled": False},
        ],
        "m_constraintList": [
            {"m_classType": "AutoSyncConstraint", "m_isDisabled": False},
            {"m_classType": "NotificationVolumeConstraint", "m_volume": 50,
             "m_isDisabled": False},
            {"m_classType": "SpeakerPhoneConstraint", "m_isDisabled": False},
        ],
    }
    result = convert_macro(macro, mapping)
    print("\nv6 synthetic:")
    print(f"  trigger={result['trigger']} actions={result['actions']}")
    print(f"  constraints={result['constraints']}")
    assert result["trigger"][0] == "screenshot_content", result["trigger"]
    assert [a[0] for a in result["actions"]] == [
        "wait_until", "set_app_icon", "http_response", "ai_extended",
        "placeholder"]  # dial-code trigger as action: kind mismatch/infeasible
    assert [c[0] for c in result["constraints"]] == [
        "auto_sync_on", "notification_volume", "speakerphone_on"]
    print("  OK: v6 trigger/actions/constraints convert; infeasible stays placeholder")


def main():
    mapping = load_mapping()
    check_mapping_table(mapping)
    test_fixture(mapping)
    test_wrapper(mapping)
    test_backup_sniff(mapping)
    test_v4_types(mapping)
    test_v5_types(mapping)
    test_v6_types(mapping)
    print("\nALL TESTS PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())

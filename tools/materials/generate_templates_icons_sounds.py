#!/usr/bin/env python3
# MDAuto v5 materials generator (original content): templates, icons, sounds.
import json, math, os, re, struct, wave

ROOT = os.path.expanduser("~/workspace/mdauto")

# ---------------- templates ----------------
# (id, name, category, icon, description, trigger, triggerParam, actions, constraints, needs)
T = [
 # Daily / time
 ("morning-briefing","Morning briefing","Daily","ic_sun","Speaks a greeting and posts the date at 8am. Edit the time to suit you.","time","08:00",[["tts","Good morning. Today is {day_name}. Battery is {battery} percent.",""],["notification","Good morning! {date} - battery {battery}%",""]],[],[]),
 ("evening-wind-down","Evening wind-down","Daily","ic_moon","At 22:30 dims the screen and turns on Do Not Disturb.","time","22:30",[["brightness","25",""],["dnd","on",""],["toast","Wind-down mode on",""]],[],["dnd access","modify system settings"]),
 ("weekday-wake-note","Weekday wake note","Daily","ic_alarm","Weekday 7am reminder note (weekends skipped by constraint).","time","07:00",[["notification","Time to get up - {day_name} {date}",""],["vibrate","400",""]],[["day_of_week","Mon,Tue,Wed,Thu,Fri"]],[]),
 ("hourly-water-reminder","Water reminder","Daily","ic_bell","Gentle hourly nudge during the day.","interval","60",[["notification","Drink some water",""]],[["time_range","09:00-21:00"]],[]),
 ("stand-up-reminder","Stand-up reminder","Daily","ic_bell","Every 45 minutes in work hours, reminds you to stand.","interval","45",[["toast","Stand up and stretch",""],["vibrate","200",""]],[["time_range","09:00-18:00"],["day_of_week","Mon,Tue,Wed,Thu,Fri"]],[]),
 ("sunset-lights-note","Sunset note","Daily","ic_sun","At sunset, posts a note with the time.","sunset","",[["notification","Sunset now ({time}). Sunset today: {sunset}",""]],[],["location (for accurate sun times)"]),
 ("sunrise-greeting","Sunrise greeting","Daily","ic_sun","At sunrise, a quiet toast with the date.","sunrise","",[["toast","Sunrise {time} - {date}",""]],[],["location (for accurate sun times)"]),
 ("nightly-backup-log","Nightly log line","Daily","ic_file_write","Appends a dated line to a log file every night at 23:00.","time","23:00",[["file_write","append:mdauto-log.txt","{datetime} battery={battery}% wifi={wifi_ssid}\n"]],[],[]),
 # Battery / power
 ("low-battery-alert","Low battery alert","Battery","ic_cat_battery","Warns at 20% with a notification and a buzz.","battery_low","20",[["notification","Battery is low: {battery}%",""],["vibrate","500",""]],[],[]),
 ("critical-battery-saver","Critical battery saver","Battery","ic_cat_battery","At 10%: dims screen, shortens timeout, warns you.","battery_low","10",[["brightness","15",""],["screen_timeout","30",""],["notification","Battery critical ({battery}%). Saving power.",""]],[],["modify system settings"]),
 ("charged-enough","Charged enough","Battery","ic_cat_battery","Tells you when charging reaches 85% so you can unplug.","battery_high","85",[["notification","Battery at {battery}% - charged enough",""],["play_sound","notification",""]],[["charging",""]],[]),
 ("charger-connected","Charger connected","Battery","ic_trigger_bolt","Buzz and toast when the charger goes in.","charger_on","",[["vibrate","250",""],["toast","Charging - battery {battery}%",""]],[],[]),
 ("charger-removed","Charger removed","Battery","ic_trigger_bolt","Toast with battery level when unplugged.","charger_off","",[["toast","Unplugged - battery {battery}%",""]],[],[]),
 ("hot-battery-warning","Hot battery warning","Battery","ic_warning","Warns if the battery gets hotter than 42C.","battery_temp_above","42",[["notification","Battery is hot: {battery_temp}C. Let it cool down.",""],["vibrate","600",""]],[],[]),
 ("battery-saver-note","Battery saver note","Battery","ic_cat_battery","Notes when battery saver switches on.","battery_saver_on","",[["toast","Battery saver is on ({battery}%)",""]],[],[]),
 # Network
 ("wifi-home-connected","Wi-Fi connected message","Network","ic_cat_connectivity","Toast with the network name when Wi-Fi connects. Edit the trigger to match your SSID.","wifi_on","",[["toast","Wi-Fi connected: {wifi_ssid}",""]],[],["location (to read SSID on some phones)"]),
 ("wifi-lost-alert","Wi-Fi lost alert","Network","ic_cat_connectivity","Warns when Wi-Fi drops.","wifi_off","",[["notification","Wi-Fi disconnected",""],["vibrate","300",""]],[],[]),
 ("airplane-mode-note","Airplane mode note","Network","ic_airplane","Confirms airplane mode changes.","airplane_on","",[["toast","Airplane mode on",""]],[],[]),
 ("vpn-connected-note","VPN connected note","Network","ic_shield","Toast when a VPN connects.","vpn_on","",[["toast","VPN connected",""]],[],[]),
 ("bluetooth-car-connected","Bluetooth device connected","Network","ic_bluetooth","When a Bluetooth device connects, raises media volume. Edit trigger to match your device name.","bluetooth_connected","",[["volume","70",""],["toast","Bluetooth connected",""]],[],[]),
 ("connectivity-check-manual","Connectivity check (manual)","Network","ic_cat_connectivity","Run by hand: checks the network and shows the result.","manual","",[["connectivity_check","","net_result"],["toast","Network: {net_result}",""]],[],[]),
 # Phone / messages
 ("urgent-sms-alert","Urgent SMS alert","Phone","ic_sms","Extra-loud alert when an SMS contains 'urgent'.","sms_received","|urgent",[["notification","Urgent SMS from {sms_sender}: {sms_body}",""],["vibrate","800",""],["play_sound","alarm",""]],[],["SMS permission"]),
 ("sms-log-to-file","Log SMS to file","Phone","ic_file_write","Appends every SMS to a text log. Review privacy before enabling.","sms_received","",[["file_write","append:sms-log.txt","{datetime} {sms_sender}: {sms_body}\n"]],[],["SMS permission"]),
 ("missed-call-reminder","Missed call reminder","Phone","ic_call","Notification after a missed call.","call_missed","",[["notification","Missed call from {call_number} at {time}",""]],[],["phone permission"]),
 ("call-ended-note","Call ended note","Phone","ic_call","Toast when a call ends.","call_ended","",[["toast","Call ended {time}",""]],[],["phone permission"]),
 ("incoming-call-flash","Incoming call flash","Phone","ic_flashlight","Flashes the torch twice on incoming calls (silent rooms).","call_incoming","",[["flashlight","on",""],["wait","0.4",""],["flashlight","off",""],["wait","0.4",""],["flashlight","on",""],["wait","0.4",""],["flashlight","off",""]],[],["phone permission"]),
 ("auto-reply-template","Auto-reply starter (edit first)","Phone","ic_sms","Starter only: fill in the number and text, then enable. Sends an SMS when a keyword arrives.","sms_received","|where are you",[["send_sms","","I am on my way. (edit this template first)"]],[],["SMS permission"]),
 # Media
 ("headphones-play","Headphones: play","Media","ic_headphones","Resumes playback when headphones are plugged in.","headset_plugged","",[["media_control","play",""]],[],[]),
 ("headphones-pause","Headphones out: pause","Media","ic_headphones","Pauses playback when headphones come out.","headset_unplugged","",[["media_control","pause",""]],[],[]),
 ("shake-flashlight","Shake flashlight","Media","ic_flashlight","Shake to toggle the torch. Raise the threshold if it fires too easily.","shake","18",[["flashlight","",""]],[],[]),
 ("screen-off-torch-off","Screen off: torch off","Media","ic_flashlight","Makes sure the torch never stays on in your pocket.","screen_off","",[["flashlight","off",""]],[],[]),
 ("photo-taken-note","Photo taken note","Media","ic_camera","Toast when a new photo appears.","photo_taken","",[["toast","Photo saved {time}",""]],[],[]),
 ("say-the-time","Say the time (manual)","Media","ic_volume","Run by hand to hear the time spoken.","manual","",[["say_time","",""]],[],[]),
 # Focus / work
 ("focus-mode-start","Focus mode (manual)","Focus","ic_dnd","Run by hand: Do Not Disturb on, brightness down, toast.","manual","",[["dnd","on",""],["brightness","40",""],["toast","Focus mode on",""]],[],["dnd access","modify system settings"]),
 ("focus-mode-end","End focus mode (manual)","Focus","ic_dnd","Run by hand: Do Not Disturb off again.","manual","",[["dnd","off",""],["toast","Focus mode off",""]],[],["dnd access"]),
 ("meeting-soon-alert","Meeting soon alert","Focus","ic_calendar","15 minutes before a calendar event, buzz and notify.","calendar_soon","15",[["notification","Meeting soon - check your calendar",""],["vibrate","400",""]],[],["calendar permission"]),
 ("work-hours-silent","Work hours silent","Focus","ic_volume","At 9am on weekdays, switches to vibrate.","time","09:00",[["ringer_mode","vibrate",""],["toast","Ringer: vibrate",""]],[["day_of_week","Mon,Tue,Wed,Thu,Fri"]],[]),
 ("after-work-ringer","After work ringer","Focus","ic_volume","At 18:00 on weekdays, ringer back to normal.","time","18:00",[["ringer_mode","normal",""],["toast","Ringer: normal",""]],[["day_of_week","Mon,Tue,Wed,Thu,Fri"]],[]),
 ("app-opened-timer-note","App opened note (edit package)","Focus","ic_cat_apps","Starter: replace the package name with an app you want to watch.","app_launched","com.example.app",[["toast","{launched_app} opened at {time}",""]],[],["usage access"]),
 # Location
 ("arrive-home-note","Arrive somewhere note (edit place)","Location","ic_cat_location","Starter: replace the coordinates/radius with your place.","location_enter","35.6892,51.3890,200",[["notification","You arrived - {time}",""],["wifi_toggle","on",""]],[],["location permission","background location"]),
 ("leave-place-note","Leave somewhere note (edit place)","Location","ic_cat_location","Starter: replace the coordinates/radius with your place.","location_exit","35.6892,51.3890,200",[["toast","You left the area {time}",""]],[],["location permission","background location"]),
 ("where-am-i","Where am I (manual)","Location","ic_cat_location","Run by hand: fetches location into a variable and shows it.","manual","",[["force_location","my_location","15"],["toast","Location: {my_location}",""]],[],["location permission"]),
 # Terminal / code
 ("python-hello","Python hello (manual)","Terminal","ic_cat_terminal","Runs a tiny Python snippet in the embedded terminal.","manual","",[["python","print('Hello from MDAuto Python')","py_out"],["toast","Python said: {py_out}",""]],[],["terminal set up + Python installed"]),
 ("shell-date","Shell date (manual)","Terminal","ic_cat_terminal","Runs 'date' in the embedded terminal shell.","manual","",[["shell","date","shell_out"],["toast","{shell_out}",""]],[],["terminal set up"]),
 ("disk-space-check","Disk space check (manual)","Terminal","ic_cat_terminal","Shows free space from the terminal.","manual","",[["shell","df -h $HOME | tail -1","df_out"],["dialog","Disk: {df_out}",""]],[],["terminal set up"]),
 ("javascript-hello","JavaScript hello (manual)","Terminal","ic_cat_terminal","Runs a JavaScript expression and shows the result.","manual","",[["javascript","'JS says ' + (6*7)","js_out"],["toast","{js_out}",""]],[],[]),
 ("http-fetch-example","HTTP fetch example (manual)","Terminal","ic_http","Fetches a page and shows the first part via a variable. Edit the URL.","manual","",[["http_get","https://example.com","page_body"],["toast","Fetched {page_body}",""]],[],[]),
 ("qr-from-clipboard","QR from clipboard (manual)","Terminal","ic_qr","Makes a QR image from clipboard text (needs Python qrcode package).","manual","",[["clipboard_get","clip_text",""],["qr_generate","{clip_text}","qr_path"],["toast","QR saved: {qr_path}",""]],[],["terminal set up + Python qrcode"]),
 # Tools / variables
 ("counter-plus-one","Counter +1 (manual)","Tools","ic_var","A tap counter stored in a variable.","manual","",[["math","{count}+1","count"],["toast","Count is now {count}",""]],[],[]),
 ("dice-roll","Dice roll (manual)","Tools","ic_var","Rolls a 1-6 die.","manual","",[["random","1-6","dice"],["toast","You rolled {dice}",""]],[],[]),
 ("coin-flip","Coin flip (manual)","Tools","ic_var","Heads or tails.","manual","",[["random","heads,tails","coin"],["toast","Coin: {coin}",""]],[],[]),
 ("clipboard-to-file","Save clipboard to file (manual)","Tools","ic_clipboard","Appends the clipboard to a notes file with a timestamp.","manual","",[["file_write","append:clip-notes.txt","{datetime} {clipboard}\n"],["toast","Clipboard saved",""]],[],[]),
 ("timestamp-to-clipboard","Timestamp to clipboard (manual)","Tools","ic_clipboard","Copies the current date-time to the clipboard.","manual","",[["clipboard","{datetime}",""],["toast","Copied {datetime}",""]],[],[]),
 ("battery-report","Battery report (manual)","Tools","ic_cat_battery","Dialog with battery level, temperature and charging state.","manual","",[["dialog","Battery {battery}% temp {battery_temp}C charging: {battery_charging}",""]],[],[]),
 ("device-report","Device report (manual)","Tools","ic_cat_system","Dialog with model, Android version and free storage.","manual","",[["dialog","{device_manufacturer} {device_model}, Android {android_version}, free {free_storage_mb} MB",""]],[],[]),
 ("loop-demo","Loop demo (manual)","Tools","ic_loop","Counts 1 to 3 with a loop - a learning example.","manual","",[["loop","3",""],["toast","Loop {loop_index} of {loop_count}",""],["wait","0.5",""],["end_loop","",""]],[],[]),
 ("if-battery-demo","If/else demo (manual)","Tools","ic_if","Learning example: different toast above/below 50% battery.","manual","",[["if","battery_gte:50",""],["toast","Battery is at least half ({battery}%)",""],["else","",""],["toast","Battery under half ({battery}%)",""],["endif","",""]],[],[]),
 # Safety / device
 ("unlock-greeting","Unlock greeting","Safety","ic_lock","Toast each time the phone is unlocked.","device_unlocked","",[["toast","Unlocked {time} - battery {battery}%",""]],[],[]),
 ("boot-note","After restart note","Safety","ic_trigger_bolt","Confirms MDAuto is alive after a reboot.","device_boot","",[["notification","MDAuto started after reboot - {datetime}",""]],[],[]),
 ("dark-room-brightness","Dark room brightness","Safety","ic_brightness","When light drops below 10 lux, dims the screen.","light_below","10",[["brightness","20",""]],[],["modify system settings"]),
 ("bright-light-brightness","Bright light brightness","Safety","ic_brightness","When light rises above 500 lux, raises brightness.","light_above","500",[["brightness","90",""]],[],["modify system settings"]),
 ("face-down-silent","Face down: silent","Safety","ic_moon","Flip the phone face down to silence the ringer.","flip_face_down","",[["ringer_mode","silent",""],["vibrate","150",""]],[],[]),
 ("face-up-ringer","Face up: ringer back","Safety","ic_sun","Flip face up to restore the normal ringer.","flip_face_up","",[["ringer_mode","normal",""]],[],[]),
 ("usb-connected-note","USB connected note","Safety","ic_usb","Toast when USB is plugged in.","usb_connected","",[["toast","USB connected - battery {battery}%",""]],[],[]),
 ("nfc-tag-note","NFC tag note (edit tag)","Safety","ic_nfc","Starter: scan a tag, then put its id/text in the trigger to match only that tag.","nfc_tag","",[["toast","NFC tag: {nfc_id}",""],["vibrate","200",""]],[],["NFC"]),
 ("notification-keyword-alert","Notification keyword alert","Alerts","ic_bell","Alerts when any notification contains 'delivery'. Edit the keyword.","notification_posted","|delivery",[["notification","Delivery update: {notification_text}",""],["vibrate","400",""]],[],["notification access"]),
 ("app-installed-note","App installed note","Alerts","ic_cat_apps","Notes when a new app is installed.","app_installed","",[["toast","App installed {time}",""]],[],[]),
 ("variable-changed-demo","Variable changed watcher (edit)","Tools","ic_var","Starter: watch a variable named 'watch_me' and toast its new value.","variable_changed","watch_me",[["toast","watch_me is now {watch_me}",""]],[],[]),
]

def main_templates():
    macro_src = open(os.path.join(ROOT,"src/com/mdauto/Macro.java")).read()
    def ids(name):
        m = re.search(name + r"\s*=\s*\{(.*?)\};", macro_src, re.S)
        return set(re.findall(r'"([^"]+)"', m.group(1)))
    triggers, actions, constraints = ids("TRIGGERS"), ids("ACTIONS"), ids("CONSTRAINTS")
    out, seen = [], set()
    for (tid,name,cat,icon,desc,trig,tp,acts,cons,needs) in T:
        assert tid not in seen, tid; seen.add(tid)
        assert trig in triggers, (tid,trig)
        for a in acts: assert a[0] in actions, (tid,a)
        for c in cons: assert c[0] in constraints, (tid,c)
        out.append({
            "id": tid, "name": name, "category": cat, "icon": icon,
            "description": desc, "enabledByDefault": False,
            "needs": needs,
            "macro": {
                "name": name, "category": cat, "trigger": trig,
                "triggerParam": tp, "enabled": False, "kind": "macro",
                "actions": [{"type":a[0],"param":a[1],"param2":a[2]} for a in acts],
                "constraints": [{"type":c[0],"param":c[1]} for c in cons],
            }})
    doc = {"app":"MDAuto","kind":"templates","version":1,
           "note":"Original MDAuto template library. Each entry wraps a macro object in the same shape Macro.fromJson reads; adding a template copies it with a fresh id, disabled until the user enables it.",
           "templates": out}
    p = os.path.join(ROOT,"assets/templates.json")
    with open(p,"w",encoding="utf-8") as f: json.dump(doc,f,ensure_ascii=False,indent=2); f.write("\n")
    cats = {}
    for t in out: cats[t["category"]] = cats.get(t["category"],0)+1
    print("templates", len(out), cats, os.path.getsize(p))

# ---------------- icons ----------------
# Simple original geometric stroke icons, 24x24 viewport.
def C(cx,cy,r):  # circle path
    return f"M{cx-r},{cy} a{r},{r} 0 1,0 {2*r},0 a{r},{r} 0 1,0 {-2*r},0"
def R(x,y,w,h): return f"M{x},{y} h{w} v{h} h{-w} Z"
def L(*pts): return "M" + " L".join(f"{x},{y}" for x,y in pts)
def P(*pts): return L(*pts) + " Z"

ICONS = {
 # categories
 "ic_cat_time": [C(12,12,8.5), L((12,7),(12,12),(15.5,14))],
 "ic_cat_battery": [R(3,8,15,8), L((21,11),(21,13)), R(5.5,10.5,7,3)],
 "ic_cat_connectivity": [L((4,10),(8,6.5),(12,5),(16,6.5),(20,10)), L((6.5,13.5),(9.5,11),(12,10.3),(14.5,11),(17.5,13.5)), C(12,17.5,1.4)],
 "ic_cat_phone": [L((6,3),(9,3),(10.5,8),(8.5,10),(11,14),(14,16),(16,14),(21,15.5),(21,18.5),(18,20),(9,16),(4,7)), P((6,3),(9,3),(10.5,8),(8.5,10),(11,14),(14,16),(16,14),(21,15.5),(21,18.5),(18,20),(9,16),(4,7))],
 "ic_cat_apps": [R(4,4,7,7), R(13,4,7,7), R(4,13,7,7), R(13,13,7,7)],
 "ic_cat_sensors": [L((3,12),(7,12),(10,5),(14,19),(17,12),(21,12))],
 "ic_cat_location": [L((12,21),(6,14),(5,9.5),(7.5,5),(12,3.5),(16.5,5),(19,9.5),(18,14),(12,21)), C(12,9.5,2.6)],
 "ic_cat_system": [P((12,3),(19,7),(19,17),(12,21),(5,17),(5,7)), C(12,12,3.2)],
 "ic_cat_display_sound": [P((4,10),(8,10),(14,5),(14,19),(8,14),(4,14)), L((17,9),(19.5,12),(17,15))],
 "ic_cat_web": [C(12,12,8.5), L((3.5,12),(20.5,12)), L((12,3.5),(8.5,8),(8.5,16),(12,20.5),(15.5,16),(15.5,8),(12,3.5))],
 "ic_cat_terminal": [R(3,5,18,14), L((7,9.5),(10.5,12),(7,14.5)), L((13,15),(17,15))],
 "ic_cat_settings": [L((5,7),(19,7)), C(9,7,2.2), L((5,12),(19,12)), C(15,12,2.2), L((5,17),(19,17)), C(8,17,2.2)],
 "ic_cat_screen_ui": [R(5,3,14,18), L((9,18.5),(15,18.5)), L((12,7),(12,12)), L((9.5,9.5),(12,7),(14.5,9.5))],
 "ic_cat_files": [L((3,7),(9,7),(11,9.5),(21,9.5),(21,19),(3,19),(3,7))],
 "ic_cat_variables": [L((8,4),(5.5,6),(5.5,10),(4,12),(5.5,14),(5.5,18),(8,20)), L((16,4),(18.5,6),(18.5,10),(20,12),(18.5,14),(18.5,18),(16,20))],
 "ic_cat_media": [C(12,12,8.5), P((10,8.5),(16,12),(10,15.5))],
 "ic_cat_macro_control": [L((8,5),(8,19)), L((8,5),(19,5)), L((8,12),(16,12)), L((8,19),(19,19)), P((16,9.5),(20,12),(16,14.5))],
 "ic_cat_other": [C(5,12,1.6), C(12,12,1.6), C(19,12,1.6)],
 # triggers / actions / general
 "ic_trigger_bolt": [P((13,2.5),(5,13.5),(11,13.5),(9.5,21.5),(19,10),(12.5,10))],
 "ic_action_play": [P((7,4.5),(19,12),(7,19.5))],
 "ic_bell": [L((6,16),(6,10.5),(8,6),(12,4.5),(16,6),(18,10.5),(18,16)), L((4,16),(20,16)), L((10,19.5),(14,19.5))],
 "ic_vibrate": [R(9,4,6,16), L((4.5,8),(4.5,16)), L((19.5,8),(19.5,16))],
 "ic_flashlight": [P((9,3),(15,3),(14,8),(10,8)), R(10,8,4,12), L((12,12),(12,16))],
 "ic_sms": [L((4,5),(20,5),(20,15),(12,15),(7,19.5),(7,15),(4,15),(4,5)), L((8,10),(16,10))],
 "ic_call": [P((6,3),(9.5,3),(11,8),(9,10),(11.5,14),(14.5,16),(16.5,14),(21,15.5),(21,19),(17.5,20.5),(8.5,16),(3.5,6.5))],
 "ic_bluetooth": [L((7,7),(17,16),(12,21),(12,3),(17,8),(7,17))],
 "ic_headphones": [L((4.5,16),(4.5,12),(7,6),(12,4),(17,6),(19.5,12),(19.5,16)), R(3.5,14,4,6), R(16.5,14,4,6)],
 "ic_shake": [R(9,3.5,6,17), L((4,8),(6,10),(4,12)), L((20,8),(18,10),(20,12))],
 "ic_sun": [C(12,12,4), L((12,2.5),(12,5)), L((12,19),(12,21.5)), L((2.5,12),(5,12)), L((19,12),(21.5,12)), L((5,5),(6.8,6.8)), L((17.2,17.2),(19,19)), L((19,5),(17.2,6.8)), L((6.8,17.2),(5,19))],
 "ic_moon": [L((19.5,14.5),(15,20),(8.5,19.5),(4.5,14),(5,7.5),(9.5,4),(8,8.5),(10,13),(14.5,15),(19.5,14.5))],
 "ic_nfc": [L((7,8.5),(10,12),(7,15.5)), L((11,6),(16,12),(11,18)), L((15.5,3.5),(20.5,12),(15.5,20.5))],
 "ic_calendar": [R(4,5.5,16,15), L((4,10),(20,10)), L((8,3.5),(8,7)), L((16,3.5),(16,7)), C(12,15,1.6)],
 "ic_camera": [R(3.5,7.5,17,12), L((8.5,7.5),(10,4.5),(14,4.5),(15.5,7.5)), C(12,13.5,3.4)],
 "ic_mic": [R(9.5,3,5,11), L((6,11),(6.5,16),(9,18.5),(12,19),(15,18.5),(17.5,16),(18,11)), L((12,19),(12,21.5))],
 "ic_clipboard": [R(6,4.5,12,16.5), R(9,2.8,6,3.4), L((9,11),(15,11)), L((9,15),(14,15))],
 "ic_volume": [P((4,10),(8,10),(14,5),(14,19),(8,14),(4,14)), L((16.5,9),(19,12),(16.5,15)), L((18.5,6.5),(21,12),(18.5,17.5))],
 "ic_brightness": [C(12,12,3.6), L((12,3),(12,5.5)), L((12,18.5),(12,21)), L((3,12),(5.5,12)), L((18.5,12),(21,12)), L((5.6,5.6),(7.4,7.4)), L((16.6,16.6),(18.4,18.4)), L((18.4,5.6),(16.6,7.4)), L((7.4,16.6),(5.6,18.4))],
 "ic_lock": [R(5.5,10.5,13,9.5), L((8.5,10.5),(8.5,7.5),(10,4.8),(12,4),(14,4.8),(15.5,7.5),(15.5,10.5)), C(12,15,1.7)],
 "ic_screenshot": [L((4,8),(4,4),(8,4)), L((16,4),(20,4),(20,8)), L((20,16),(20,20),(16,20)), L((8,20),(4,20),(4,16)), C(12,12,2.4)],
 "ic_wait": [L((7,3),(17,3)), L((7,21),(17,21)), L((8,3),(8,8),(12,12),(16,8),(16,3)), L((8,21),(8,16),(12,12),(16,16),(16,21))],
 "ic_var": [R(4,6,16,12), L((8.5,9.5),(11,12),(8.5,14.5)), L((13.5,14.5),(16,14.5))],
 "ic_loop": [L((19,8),(16.5,5),(11,4),(6,7.5),(5,12)), L((19,4.5),(19,8.5),(15,8.5)), L((5,16),(7.5,19),(13,20),(18,16.5),(19,12)), L((5,19.5),(5,15.5),(9,15.5))],
 "ic_if": [P((12,3.5),(20.5,12),(12,20.5),(3.5,12)), L((12,8.5),(12,13)), C(12,16,0.9)],
 "ic_http": [L((7,20),(7,6)), L((4,9),(7,5.5),(10,9)), L((17,4),(17,18)), L((14,15),(17,18.5),(20,15))],
 "ic_file_write": [L((6,3),(14,3),(18.5,7.5),(18.5,21),(6,21),(6,3)), L((14,3),(14,7.5),(18.5,7.5)), L((9,13),(15.5,13)), L((9,16.5),(14,16.5))],
 "ic_zip": [R(6,3.5,12,17), L((12,3.5),(12,7)), L((10.5,7),(13.5,7)), L((12,10),(12,13)), L((10.5,13),(13.5,13)), L((12,16),(12,18))],
 "ic_qr": [R(4,4,6.5,6.5), R(13.5,4,6.5,6.5), R(4,13.5,6.5,6.5), C(7.2,7.2,1.2), C(16.8,7.2,1.2), C(7.2,16.8,1.2), L((14,14),(17,14),(17,17)), L((20,14),(20,20),(14,20))],
 "ic_alarm": [C(12,13.5,7), L((12,9.5),(12,13.5),(15,15)), L((5.5,4),(3.5,6.5)), L((18.5,4),(20.5,6.5))],
 "ic_dnd": [C(12,12,8.5), L((6,6),(18,18))],
 "ic_airplane": [P((12,3),(14,9),(20.5,13),(20.5,15.5),(14,13.5),(14,18),(16.5,20),(16.5,21.5),(12,20.5),(7.5,21.5),(7.5,20),(10,18),(10,13.5),(3.5,15.5),(3.5,13),(10,9))],
 "ic_usb": [L((12,21),(12,10)), P((9.5,10),(14.5,10),(12,5.5)), C(7,7,2), L((7,9),(7,13),(12,15)), R(15.5,5,4,4), L((17.5,9),(17.5,13),(12,15))],
 "ic_shield": [L((12,3),(19,5.5),(19,12),(16,18),(12,21),(8,18),(5,12),(5,5.5),(12,3)), L((9,12),(11.2,14.2),(15,9.8))],
 "ic_home": [L((4,11),(12,4),(20,11)), L((6.5,9.5),(6.5,20),(17.5,20),(17.5,9.5)), R(10,14.5,4,5.5)],
 "ic_search": [C(10.5,10.5,6.5), L((15.5,15.5),(20.5,20.5))],
 "ic_plus": [L((12,5),(12,19)), L((5,12),(19,12))],
 "ic_check": [L((4.5,12.5),(9.5,17.5),(19.5,6.5))],
 "ic_warning": [P((12,4),(21,20),(3,20)), L((12,10),(12,15)), C(12,17.6,0.9)],
 "ic_star": [P((12,3.5),(14.7,9.3),(21,10),(16.3,14.3),(17.8,20.5),(12,17.2),(6.2,20.5),(7.7,14.3),(3,10),(9.3,9.3))],
 "ic_heart": [L((12,20.5),(5,14),(4,9),(6.5,5.5),(10,5.5),(12,8),(14,5.5),(17.5,5.5),(20,9),(19,14),(12,20.5))],
 "ic_music": [L((9,18.5),(9,6),(19,4),(19,16)), C(6.5,18.5,2.6), C(16.5,16,2.6)],
 "ic_wifi_off": [L((4,10),(8,6.5),(12,5),(16,6.5),(20,10)), C(12,17.5,1.4), L((4,4),(20,20))],
 "ic_eye": [L((3,12),(7,6.5),(12,5),(17,6.5),(21,12),(17,17.5),(12,19),(7,17.5),(3,12)), C(12,12,3)],
 "ic_key": [C(8,14,4.5), L((11.5,10.5),(20,3)), L((16.5,6.5),(19,9)), L((14,9),(16,11))],
 "ic_mail": [R(3.5,6,17,12), L((4,7),(12,13),(20,7))],
 "ic_share": [C(6,12,2.6), C(17.5,5.5,2.6), C(17.5,18.5,2.6), L((8.3,10.8),(15.2,6.7)), L((8.3,13.2),(15.2,17.3))],
 "ic_download": [L((12,4),(12,15)), L((7,10.5),(12,15.5),(17,10.5)), L((4.5,19.5),(19.5,19.5))],
 "ic_upload": [L((12,15),(12,4)), L((7,8.5),(12,3.5),(17,8.5)), L((4.5,19.5),(19.5,19.5))],
 "ic_trash": [L((5,6.5),(19,6.5)), L((9,6.5),(9.8,3.5),(14.2,3.5),(15,6.5)), L((7,6.5),(8,20),(16,20),(17,6.5)), L((10.5,10),(10.5,16.5)), L((13.5,10),(13.5,16.5))],
 "ic_edit": [L((4.5,19.5),(5.5,14.5),(16,4),(20,8),(9.5,18.5),(4.5,19.5)), L((13.5,6.5),(17.5,10.5))],
 "ic_copy": [R(9,9,11,11), L((5,15),(5,4.5),(15.5,4.5))],
 "ic_language": [C(12,12,8.5), L((7,9),(17,9)), L((12,6),(9.5,12),(12,18)), L((12,6),(14.5,12),(12,18))],
 "ic_palette": [C(12,12,8.5), C(8.5,9.5,1.3), C(15,8.5,1.3), C(16.5,13.5,1.3), L((9,16.5),(12,15),(14,17.5),(12,20.5))],
 "ic_backup": [L((5,12),(8,5.5),(15,4.5),(19.5,9)), L((19.5,5),(19.5,9.5),(15,9.5)), L((19,12),(16,18.5),(9,19.5),(4.5,15)), L((4.5,19),(4.5,14.5),(9,14.5))],
 "ic_help": [C(12,12,8.5), L((9.8,9.5),(10.5,7.2),(13,6.8),(14.8,8.5),(14,11),(12,12.5),(12,14.5)), C(12,17.3,0.9)],
 "ic_log": [R(5.5,3.5,13,17), L((9,8.5),(15,8.5)), L((9,12),(15,12)), L((9,15.5),(13,15.5))],
 "ic_block": [R(4,4,7,7), R(13,13,7,7), L((11,7.5),(16.5,7.5),(16.5,13)), L((13,16.5),(7.5,16.5),(7.5,11))],
 "ic_widget": [R(4,4,16,16), L((4,12),(20,12)), L((12,4),(12,12)), C(8,16,1.4)],
 "ic_tile": [R(4.5,4.5,6.5,6.5), R(13,4.5,6.5,6.5), R(4.5,13,6.5,6.5), P((16.2,13),(19.5,16.2),(16.2,19.5),(13,16.2))],
}

def main_icons():
    d = os.path.join(ROOT,"res/drawable"); os.makedirs(d, exist_ok=True)
    total = 0
    for name, paths in sorted(ICONS.items()):
        body = "\n".join(
            f'    <path android:pathData="{p}" android:strokeColor="#2EC4B6" '
            f'android:strokeWidth="1.8" android:strokeLineCap="round" '
            f'android:strokeLineJoin="round" android:fillColor="#00000000"/>'
            for p in paths)
        xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
               '<!-- MDAuto original geometric icon (own design). Tint via ImageView colorFilter/tint if needed. -->\n'
               '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
               '    android:width="24dp" android:height="24dp"\n'
               '    android:viewportWidth="24" android:viewportHeight="24">\n'
               + body + '\n</vector>\n')
        p = os.path.join(d, name + ".xml")
        open(p,"w").write(xml); total += len(xml)
    # every template icon must exist
    for t in T: assert t[3] in ICONS, t[3]
    print("icons", len(ICONS), total, sorted(ICONS))

# ---------------- sounds ----------------
SR = 22050
def tone(freq, dur, vol=0.6, kind="sine", attack=0.008, decay=None):
    n = int(SR*dur); out=[]
    decay = decay if decay is not None else dur
    for i in range(n):
        t = i/SR
        env = min(1.0, t/attack) * math.exp(-3.0*t/decay)
        if kind=="bell":
            v = (math.sin(2*math.pi*freq*t) + 0.45*math.sin(2*math.pi*freq*2.76*t)
                 + 0.18*math.sin(2*math.pi*freq*5.4*t)) / 1.63
        elif kind=="soft":
            v = (math.sin(2*math.pi*freq*t) + 0.25*math.sin(2*math.pi*freq*2*t)) / 1.25
        elif kind=="pulse":
            v = math.sin(2*math.pi*freq*t) * (1 if (t*8)%1 < 0.6 else 0.15)
        else:
            v = math.sin(2*math.pi*freq*t)
        out.append(vol*env*v)
    return out

def seq(notes):  # notes: (freq, start, dur, vol, kind)
    total = max(s+d for _,s,d,_,_ in notes)
    buf = [0.0]*int(SR*total)
    for f,s,d,v,k in notes:
        seg = tone(f,d,v,k)
        off = int(SR*s)
        for i,x in enumerate(seg):
            if off+i < len(buf): buf[off+i] += x
    return buf

SOUNDS = {
 "mdauto_chime_soft":    seq([(880,0,0.9,0.55,"bell"),(1318.5,0.18,1.0,0.45,"bell")]),
 "mdauto_chime_bright":  seq([(1046.5,0,0.7,0.5,"bell"),(1568,0.12,0.7,0.45,"bell"),(2093,0.24,0.9,0.4,"bell")]),
 "mdauto_bell_gentle":   seq([(659.3,0,1.6,0.6,"bell"),(987.8,0.35,1.4,0.35,"bell")]),
 "mdauto_alarm_rise":    seq([(523.3+i*65.4, i*0.22, 0.45, 0.55, "soft") for i in range(8)]),
 "mdauto_alarm_pulse":   seq([(880,0,1.6,0.6,"pulse"),(880,1.7,1.6,0.6,"pulse")]),
 "mdauto_notify_pop":    seq([(740,0,0.16,0.65,"soft"),(1108.7,0.09,0.28,0.55,"soft")]),
 "mdauto_notify_two_tone": seq([(987.8,0,0.32,0.55,"soft"),(1318.5,0.2,0.5,0.55,"soft")]),
 "mdauto_success":       seq([(523.3,0,0.5,0.5,"soft"),(659.3,0.13,0.5,0.5,"soft"),(784,0.26,0.5,0.5,"soft"),(1046.5,0.39,0.9,0.55,"bell")]),
 "mdauto_warning":       seq([(587.3,0,0.28,0.6,"soft"),(587.3,0.34,0.28,0.6,"soft"),(466.2,0.68,0.55,0.6,"soft")]),
 "mdauto_morning":       seq([(523.3,0,0.6,0.5,"bell"),(659.3,0.3,0.6,0.5,"bell"),(784,0.6,0.6,0.5,"bell"),(659.3,0.95,0.6,0.45,"bell"),(880,1.3,1.1,0.5,"bell")]),
 "mdauto_tick":          seq([(1568,0,0.09,0.5,"sine")]),
 "mdauto_done":          seq([(784,0,0.35,0.5,"soft"),(1046.5,0.16,0.6,0.5,"bell")]),
}

def main_sounds():
    d = os.path.join(ROOT,"res/raw"); os.makedirs(d, exist_ok=True)
    for name, buf in sorted(SOUNDS.items()):
        peak = max(0.001, max(abs(x) for x in buf)); gain = 0.88/peak
        frames = b"".join(struct.pack("<h", int(max(-1,min(1,x*gain))*32767)) for x in buf)
        p = os.path.join(d, name + ".wav")
        with wave.open(p,"wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes(frames)
        print("sound", name, round(len(buf)/SR,2), "s", os.path.getsize(p))

if __name__ == "__main__":
    main_templates(); main_icons(); main_sounds()

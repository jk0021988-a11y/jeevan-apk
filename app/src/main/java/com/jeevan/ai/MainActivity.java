package com.jeevan.ai;
import android.Manifest;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.telephony.SmsManager;
import android.view.KeyEvent;
import android.webkit.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;

public class MainActivity extends AppCompatActivity {
    WebView wv; TextToSpeech tts; SpeechRecognizer sr;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestPermissions(new String[]{
            Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.CAMERA, Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS, Manifest.permission.ACCESS_FINE_LOCATION
        }, 1);
        if (!Settings.canDrawOverlays(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        else startService(new Intent(this, BubbleService.class));

        tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("hi", "IN")); });
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float r) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int e) { runOnUiThread(() -> wv.evaluateJavascript("document.getElementById('st').textContent='Say Hey Jeevan';", null)); }
            @Override public void onResults(Bundle r) {
                ArrayList<String> list = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty()) {
                    String txt = list.get(0).replace("'", "\\'");
                    runOnUiThread(() -> wv.evaluateJavascript("runCmd('" + txt + "');", null));
                }
            }
            @Override public void onPartialResults(Bundle p) {}
            @Override public void onEvent(int t, Bundle p) {}
        });

        wv = new WebView(this); setContentView(wv);
        WebSettings ws = wv.getSettings(); ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setAllowFileAccess(true);
        wv.setWebChromeClient(new WebChromeClient() { @Override public void onPermissionRequest(PermissionRequest r) { r.grant(r.getResources()); } });
        wv.addJavascriptInterface(new Bridge(), "AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
        handleIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); handleIntent(intent); }
    private void handleIntent(Intent i) {
        if (i == null) return;
        if (i.hasExtra("cmd")) {
            String c = i.getStringExtra("cmd").replace("'", "\\'");
            new Handler(Looper.getMainLooper()).postDelayed(() -> wv.evaluateJavascript("runCmd('" + c + "');", null), 600);
        }
        if (i.hasExtra("auto_wa_target")) new Bridge().sendWhatsApp(i.getStringExtra("auto_wa_target"), i.getStringExtra("auto_wa_msg"));
    }

    public void startListening() {
        runOnUiThread(() -> {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            sr.startListening(i);
        });
    }

    private String findContactNumber(String name) {
        try {
            Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", new String[]{"%" + name + "%"}, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
                String num = c.getString(idx); c.close(); return num;
            }
        } catch (Exception e) {}
        return "";
    }
    public class Bridge {
        @JavascriptInterface public void listenVoice() { startListening(); }
        @JavascriptInterface public void speak(String txt) { tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, null); }
        @JavascriptInterface public String getLastNotif() { return JeevanNotifService.lastMsg; }

        @JavascriptInterface public String getClipboard() {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
                return cs != null ? cs.toString() : "क्लिपबोर्ड खाली है";
            }
            return "क्लिपबोर्ड खाली है";
        }

        @JavascriptInterface public String getSystemHealth() {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            int pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
            long freeGB = (stat.getAvailableBlocksLong() * stat.getBlockSizeLong()) / (1024L * 1024L * 1024L);
            return "बैटरी " + pct + " प्रतिशत है और " + freeGB + " जीबी स्टोरेज खाली है।";
        }

        @JavascriptInterface public void setAutoReply(boolean on, String replyText) {
            getSharedPreferences("jeevan_prefs", MODE_PRIVATE).edit().putBoolean("auto_reply", on).putString("reply_text", replyText).apply();
        }

        @JavascriptInterface public String addCalendarEvent(String title) {
            Intent i = new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, title);
            startActivity(i); return "कैलेंडर में '" + title + "' खोला";
        }

        @JavascriptInterface public String openApp(String name) {
            try {
                String q = name.toLowerCase().trim();
                if (q.contains("camera") || q.contains("कैमरा")) { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); return "कैमरा खोल दिया"; }
                if (q.contains("wifi") || q.contains("वाईफाई")) { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); return "Wi-Fi सेटिंग्स खोल दी"; }
                if (q.contains("bluetooth") || q.contains("ब्लूटूथ")) { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); return "Bluetooth सेटिंग्स खोल दी"; }
                if (q.contains("hotspot") || q.contains("हॉटस्पॉट")) { startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)); return "Hotspot सेटिंग्स खोल दी"; }
                PackageManager pm = getPackageManager();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    String label = pm.getApplicationLabel(ai).toString().toLowerCase();
                    if (label.contains(q) || ai.packageName.toLowerCase().contains(q)) {
                        Intent launch = pm.getLaunchIntentForPackage(ai.packageName);
                        if (launch != null) { startActivity(launch); speak(name + " खोल दिया"); return name + " खोल दिया"; }
                    }
                }
                return name + " नहीं मिला";
            } catch (Exception e) { return "Error: " + e.getMessage(); }
        }

        @JavascriptInterface public String navigateTo(String place) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(place)));
            i.setPackage("com.google.android.apps.maps"); startActivity(i);
            speak(place + " का रास्ता लगा दिया है"); return place + " के लिए Maps शुरू";
        }

        @JavascriptInterface public String webSearch(String query) {
            String u = "https://www." + "google." + "com/search?q=" + Uri.encode(query);
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
            speak(query + " सर्च कर दिया है"); return "Google पर " + query + " खोला";
        }

        @JavascriptInterface public String sendWhatsApp(String target, String msg) {
            String d = target.replaceAll("\\D", "");
            if (d.length() < 10) { String f = findContactNumber(target); if (!f.isEmpty()) d = f.replaceAll("\\D", ""); }
            if (d.length() >= 10) {
                if (d.length() == 10) d = "91" + d;
                String u = "https://api." + "whatsapp." + "com/send?phone=" + d + "&text=" + Uri.encode(msg);
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u)); i.setPackage("com.whatsapp"); startActivity(i);
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (JeevanAccService.instance != null && !JeevanAccService.instance.clickText("Send")) JeevanAccService.instance.clickText("भेजें");
                }, 3500);
            } else {
                openApp("whatsapp");
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (JeevanAccService.instance != null) {
                        JeevanAccService.instance.clickText(target);
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            JeevanAccService.instance.typeInFocused(msg);
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                if (!JeevanAccService.instance.clickText("Send")) JeevanAccService.instance.clickText("भेजें");
                            }, 1000);
                        }, 1500);
                    }
                }, 2500);
            }
            speak("WhatsApp मैसेज भेज दिया"); return "WhatsApp मैसेज भेज दिया";
        }

        @JavascriptInterface public String sendSMS(String target, String msg) {
            String num = target.replaceAll("\\D", "");
            if (num.length() < 10) num = findContactNumber(target).replaceAll("\\D", "");
            if (num.isEmpty()) return "नंबर नहीं मिला";
            SmsManager.getDefault().sendTextMessage(num, null, msg, null, null);
            speak("SMS भेज दिया"); return target + " को SMS भेज दिया";
        }

        @JavascriptInterface public String triggerSOS(String num) {
            if (num == null || num.isEmpty()) num = "112";
            sendSMS(num, "EMERGENCY SOS! Mujhe turant madad chahiye. - JEEVAN AI");
            callNum(num); return "Emergency SOS सक्रिय!";
        }

        @JavascriptInterface public String playYoutube(String song) {
            Intent i = new Intent(Intent.ACTION_SEARCH); i.setPackage("com.google.android.youtube");
            i.putExtra("query", song); i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i);
            speak("YouTube पर " + song + " चला दिया"); return "YouTube पर " + song + " चला दिया";
        }

        @JavascriptInterface public String setAlarm(int h, int m) {
            startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
            speak("अलार्म सेट कर दिया"); return h + ":" + m + " का अलार्म सेट कर दिया";
        }

        @JavascriptInterface public String setTimer(int sec) {
            startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, sec).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
            speak("टाइमर लगा दिया"); return sec + " सेकंड का टाइमर लगा दिया";
        }

        @JavascriptInterface public String callNum(String target) {
            String num = target.replaceAll("\\D", "");
            if (num.length() < 5) num = findContactNumber(target).replaceAll("\\D", "");
            if (num.isEmpty()) return target + " का नंबर नहीं मिला";
            startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num)));
            speak(target + " को कॉल लगा दी"); return target + " को कॉल लगा दी";
        }

        @JavascriptInterface public String control(String act, String st) {
            try {
                if (act.contains("home") && JeevanAccService.instance != null) { JeevanAccService.instance.goHome(); return "होम स्क्रीन"; }
                if (act.contains("back") && JeevanAccService.instance != null) { JeevanAccService.instance.goBack(); return "बैक कर दिया"; }
                if (act.contains("recent") && JeevanAccService.instance != null) { JeevanAccService.instance.recents(); return "रीसेंट ऐप्स"; }
                if (act.contains("notif") && JeevanAccService.instance != null) { JeevanAccService.instance.notifications(); return "नोटिफिकेशन"; }
                if (act.contains("scroll") && JeevanAccService.instance != null) { JeevanAccService.instance.scrollDown(); return "स्क्रॉल कर दिया"; }
                if (act.contains("screenshot") && JeevanAccService.instance != null) { JeevanAccService.instance.takeShot(); return "स्क्रीनशॉट ले लिया"; }
                if (act.contains("read") && JeevanAccService.instance != null) { return JeevanAccService.instance.readScreen(); }
                if (act.contains("click") && JeevanAccService.instance != null) { return JeevanAccService.instance.clickText(st) ? st + " पर क्लिक कर दिया" : st + " नहीं दिखा"; }
                if (act.contains("type") && JeevanAccService.instance != null) { return JeevanAccService.instance.typeInFocused(st) ? "टाइप कर दिया" : "बॉक्स नहीं मिला"; }
                if (act.contains("media")) {
                    AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                    int code = st.equals("next") ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
                    am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code)); am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
                    return "मीडिया कंट्रोल";
                }







                if (act.contains("volume")) {
                    AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, st.equals("down") ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
                    return "आवाज बदल दी";
                }
                if (act.contains("torch")) {
                    CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
                    cm.setTorchMode(cm.getCameraIdList()[0], !st.equals("off"));
                    speak("टॉर्च बदल दी"); return "टॉर्च बदल दी";
                }
            } catch (Exception e) {}
            return "कमांड पूरी हुई";
        }
    }
}

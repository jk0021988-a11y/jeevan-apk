package com.jeevan.ai;
import android.Manifest;
import android.content.Intent;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;

public class MainActivity extends AppCompatActivity {
    WebView wv;
    TextToSpeech tts;
    SpeechRecognizer sr;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.CAMERA}, 1);
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else {
            startService(new Intent(this, BubbleService.class));
        }

        tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("hi", "IN")); });
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float r) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int e) { runOnUiThread(() -> wv.evaluateJavascript("document.getElementById('st').textContent='Tap orb to speak';", null)); }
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

        wv = new WebView(this);
        setContentView(wv);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        wv.addJavascriptInterface(new Bridge(), "AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
    }

    public void startListening() {
        runOnUiThread(() -> {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            sr.startListening(i);
        });
    }

    public class Bridge {
        @JavascriptInterface public void listenVoice() { startListening(); }
        @JavascriptInterface public void speak(String txt) { tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, null); }
        @JavascriptInterface public String openApp(String name) {
            try {
                String n = name.toLowerCase();
                String pkg = n.contains("whatsapp") ? "com.whatsapp" : n.contains("chatgpt") ? "com.openai.chatgpt" : n.contains("youtube") ? "com.google.android.youtube" : n.contains("insta") ? "com.instagram.android" : n.contains("chrome") ? "com.android.chrome" : n.contains("setting") ? "com.android.settings" : "";
                Intent i = !pkg.isEmpty() ? getPackageManager().getLaunchIntentForPackage(pkg) : null;
                if (i != null) { startActivity(i); speak(name + " खोल दिया"); return name + " खोल दिया"; }
                return name + " नहीं मिला";
            } catch (Exception e) { return "Error: " + e.getMessage(); }
        }
        @JavascriptInterface public String sendWhatsApp(String num, String msg) {
            String d = num.replaceAll("\\D", "");
            if (d.length() == 10) d = "91" + d;
            String u = "https://api.whatsapp." + "com/send?phone=" + d + "&text=" + Uri.encode(msg);
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
            i.setPackage("com.whatsapp");
            startActivity(i);
            new Handler(Looper.getMainLooper()).postDelayed(() -> { if (JeevanAccService.instance != null) JeevanAccService.instance.clickSend(); }, 3500);
            speak("WhatsApp मैसेज भेज दिया");
            return "WhatsApp मैसेज भेज दिया";
        }
        @JavascriptInterface public String callNum(String num) {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num)));
            speak("कॉल लगा दी");
            return num + " पर कॉल लगा दी";
        }
        @JavascriptInterface public String control(String act, String st) {
            try {
                if (act.contains("home") && JeevanAccService.instance != null) { JeevanAccService.instance.goHome(); return "होम स्क्रीन"; }
                if (act.contains("back") && JeevanAccService.instance != null) { JeevanAccService.instance.goBack(); return "बैक कर दिया"; }
                if (act.contains("screenshot") && JeevanAccService.instance != null) { JeevanAccService.instance.takeShot(); return "स्क्रीनशॉट ले लिया"; }
                if (act.contains("torch")) {
                    CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
                    cm.setTorchMode(cm.getCameraIdList()[0], !st.equals("off"));
                    speak("टॉर्च बदल दी");
                    return "टॉर्च बदल दी";
                }
            } catch (Exception e) {}
            return "कमांड पूरी हुई";
        }
    }
}

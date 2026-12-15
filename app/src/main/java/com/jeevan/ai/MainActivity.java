package com.jeevan.ai;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.webkit.*;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.CAMERA}, 1);
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else {
            startService(new Intent(this, BubbleService.class));
        }

        WebView wv = new WebView(this);
        setContentView(wv);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        wv.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest r) { r.grant(r.getResources()); }
        });
        wv.addJavascriptInterface(new Bridge(), "AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
    }

    public class Bridge {
        @JavascriptInterface public String openApp(String name) {
            try {
                String n = name.toLowerCase();
                String pkg = n.contains("whatsapp") ? "com.whatsapp" : n.contains("chatgpt") ? "com.openai.chatgpt" : n.contains("youtube") ? "com.google.android.youtube" : n.contains("insta") ? "com.instagram.android" : n.contains("chrome") ? "com.android.chrome" : "";
                Intent i = !pkg.isEmpty() ? getPackageManager().getLaunchIntentForPackage(pkg) : null;
                if (i != null) { startActivity(i); return name + " खोल दिया"; }
                return name + " नहीं मिला";
            } catch (Exception e) { return "Error: " + e.getMessage(); }
        }
        @JavascriptInterface public String sendWhatsApp(String num, String msg) {
            String d = num.replaceAll("\\D", "");
            if (d.length() == 10) d = "91" + d;
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp." + "com/send?phone=" + d + "&text=" + Uri.encode(msg)));
            i.setPackage("com.whatsapp");
            startActivity(i);
            new Handler(Looper.getMainLooper()).postDelayed(() -> { if (JeevanAccService.instance != null) JeevanAccService.instance.clickSend(); }, 3500);
            return "WhatsApp मैसेज भेज दिया";
        }
        @JavascriptInterface public String callNum(String num) {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num)));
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
                    return "टॉर्च बदल दी";
                }
            } catch (Exception e) {}
            return "कमांड पूरी हुई";
        }
    }
}

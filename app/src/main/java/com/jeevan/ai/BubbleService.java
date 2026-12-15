package com.jeevan.ai;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.telecom.TelecomManager;
import android.view.*;
import android.widget.TextView;
import java.util.*;
public class BubbleService extends Service {
    WindowManager wm; TextView tv; SpeechRecognizer sr; TextToSpeech tts; boolean awake = false; Handler h = new Handler(Looper.getMainLooper());
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel("j_ch", "JEEVAN", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        startForeground(1, new Notification.Builder(this, "j_ch").setContentTitle("JEEVAN Pro").setSmallIcon(android.R.drawable.ic_btn_speak_now).build());
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tv = new TextView(this); tv.setText("JEEVAN"); tv.setTextColor(Color.WHITE); tv.setTextSize(11f); tv.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColors(new int[]{0xFF38BDF8, 0xFF8B5CF6}); tv.setBackground(g);
        tts = new TextToSpeech(this, s -> { if (s == 0) tts.setLanguage(new Locale("hi", "IN")); });
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) { tv.setText(awake ? "SUN..." : "JEEVAN"); }
            @Override public void onBeginningOfSpeech() {} @Override public void onRmsChanged(float r) {} @Override public void onBufferReceived(byte[] b) {} @Override public void onEndOfSpeech() {}
            @Override public void onError(int e) { loop(600); }
            @Override public void onResults(Bundle r) {
                ArrayList<String> l = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (l != null && !l.isEmpty()) {
                    String raw = l.get(0), low = raw.toLowerCase();
                    if (low.contains("uthao")) { try { ((TelecomManager)getSystemService(TELECOM_SERVICE)).acceptRingingCall(); } catch (Exception e) {} loop(1500); return; }
                    if (low.contains("kaat do")) { try { if (Build.VERSION.SDK_INT >= 28) ((TelecomManager)getSystemService(TELECOM_SERVICE)).endCall(); } catch (Exception e) {} loop(1500); return; }
                    if (!awake && (low.contains("jeevan") || low.contains("जीवन"))) { awake = true; tts.speak("जी बॉस", 0, null, null); loop(900); return; }
                    if (awake) {
                        if (low.contains("stop") || low.contains("chup")) { awake = false; loop(800); return; }
                        Intent i = new Intent(BubbleService.this, MainActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP); i.putExtra("cmd", raw); startActivity(i); loop(2500); return;
                    }
                }
                loop(400);
            }
            @Override public void onPartialResults(Bundle p) {} @Override public void onEvent(int t, Bundle p) {}
        });
        int sz = (int)(70 * getResources().getDisplayMetrics().density);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(sz, sz, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START; p.x = 30; p.y = 260;
        tv.setOnTouchListener(new View.OnTouchListener() {
            int ix, iy; float tx, ty; long t0;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == 0) { ix = p.x; iy = p.y; tx = e.getRawX(); ty = e.getRawY(); t0 = System.currentTimeMillis(); }
                else if (e.getAction() == 2) { p.x = ix + (int)(e.getRawX() - tx); p.y = iy + (int)(e.getRawY() - ty); wm.updateViewLayout(tv, p); }
                else if (e.getAction() == 1 && System.currentTimeMillis() - t0 < 220) { awake = true; tts.speak("जी बॉस", 0, null, null); loop(700); }
                return true;
            }
        });
        wm.addView(tv, p); loop(1000);
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && i.hasExtra("ring")) { awake = true; tts.speak("कॉल आ रहा है, उठाऊँ?", 0, null, null); loop(2000); }
        return START_STICKY;
    }
    void loop(long d) { h.removeCallbacksAndMessages(null); h.postDelayed(() -> { try { Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form"); i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"); sr.startListening(i); } catch (Exception e) {} }, d); }
    @Override public void onDestroy() { super.onDestroy(); if (tv != null) wm.removeView(tv); if (sr != null) sr.destroy(); }
}

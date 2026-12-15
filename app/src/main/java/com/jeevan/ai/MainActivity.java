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
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.ANSWER_PHONE_CALLS,Manifest.permission.CAMERA,Manifest.permission.SEND_SMS,Manifest.permission.READ_CONTACTS,Manifest.permission.ACCESS_FINE_LOCATION},1);
        if(!Settings.canDrawOverlays(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));
        else startService(new Intent(this,BubbleService.class));
        tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("hi","IN"));});
        sr=SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener(){
            @Override public void onReadyForSpeech(Bundle p){}
            @Override public void onBeginningOfSpeech(){}
            @Override public void onRmsChanged(float r){}
            @Override public void onBufferReceived(byte[] b){}
            @Override public void onEndOfSpeech(){}
            @Override public void onError(int e){runOnUiThread(()->wv.evaluateJavascript("document.getElementById('st').textContent='Say Hey Jeevan';",null));}
            @Override public void onResults(Bundle r){ArrayList<String> l=r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(l!=null&&!l.isEmpty()){String t=l.get(0).replace("'","\\'");runOnUiThread(()->wv.evaluateJavascript("runCmd('"+t+"');",null));}}
            @Override public void onPartialResults(Bundle p){}
            @Override public void onEvent(int t,Bundle p){}
        });
        wv=new WebView(this);setContentView(wv);
        WebSettings ws=wv.getSettings();ws.setJavaScriptEnabled(true);ws.setDomStorageEnabled(true);ws.setAllowFileAccess(true);
        wv.setWebChromeClient(new WebChromeClient(){@Override public void onPermissionRequest(PermissionRequest r){r.grant(r.getResources());}});
        wv.addJavascriptInterface(new Bridge(),"AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
        handleIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);handleIntent(i);}
    private void handleIntent(Intent i){
        if(i==null)return;
        if(i.hasExtra("cmd")){String c=i.getStringExtra("cmd").replace("'","\\'");new Handler(Looper.getMainLooper()).postDelayed(()->wv.evaluateJavascript("runCmd('"+c+"');",null),600);}
        if(i.hasExtra("auto_wa_target"))new Bridge().sendWhatsApp(i.getStringExtra("auto_wa_target"),i.getStringExtra("auto_wa_msg"));
    }
    public void startListening(){runOnUiThread(()->{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");sr.startListening(i);});}
    private String findContactNumber(String n){try{Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,null,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" LIKE ?",new String[]{"%"+n+"%"},null);if(c!=null&&c.moveToFirst()){int x=c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);String v=c.getString(x);c.close();return v;}}catch(Exception e){}return "";}
    public class Bridge {
        @JavascriptInterface public void listenVoice(){startListening();}
        @JavascriptInterface public void speak(String t){tts.speak(t,TextToSpeech.QUEUE_FLUSH,null,null);}
        @JavascriptInterface public String getLastNotif(){return JeevanNotifService.lastMsg;}
        @JavascriptInterface public String getClipboard(){ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm!=null&&cm.hasPrimaryClip()&&cm.getPrimaryClip().getItemCount()>0){CharSequence cs=cm.getPrimaryClip().getItemAt(0).getText();return cs!=null?cs.toString():"Empty";}return "Empty";}
        @JavascriptInterface public String getSystemHealth(){BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);int p=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);StatFs s=new StatFs(Environment.getDataDirectory().getPath());long g=(s.getAvailableBlocksLong()*s.getBlockSizeLong())/(1024L*1024L*1024L);return "Battery "+p+"% aur "+g+"GB free hai.";}
        @JavascriptInterface public void setAutoReply(boolean o,String r){getSharedPreferences("jeevan_prefs",MODE_PRIVATE).edit().putBoolean("auto_reply",o).putString("reply_text",r).apply();}
        @JavascriptInterface public String addCalendarEvent(String t){startActivity(new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,t));return "Calendar event: "+t;}
        @JavascriptInterface public String navigateTo(String p){Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("google.navigation:q="+Uri.encode(p)));i.setPackage("com.google.android.apps.maps");startActivity(i);return "Maps: "+p;}
        @JavascriptInterface public String webSearch(String q){startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www."+"google."+"com/search?q="+Uri.encode(q))));return "Searched: "+q;}
        @JavascriptInterface public String openApp(String n){try{String q=n.toLowerCase().trim();if(q.contains("camera")){startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));return "Camera opened";}if(q.contains("wifi")){startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));return "WiFi settings";}if(q.contains("bluetooth")){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return "Bluetooth settings";}PackageManager pm=getPackageManager();for(ApplicationInfo a:pm.getInstalledApplications(0)){if(pm.getApplicationLabel(a).toString().toLowerCase().contains(q)||a.packageName.toLowerCase().contains(q)){Intent l=pm.getLaunchIntentForPackage(a.packageName);if(l!=null){startActivity(l);speak(n+" khol diya");return n+" khol diya";}}}return n+" nahi mila";}catch(Exception e){return e.getMessage();}}
        @JavascriptInterface public String sendWhatsApp(String t,String m){String d=t.replaceAll("\\D","");if(d.length()<10){String f=findContactNumber(t);if(!f.isEmpty())d=f.replaceAll("\\D","");}if(d.length()>=10){if(d.length()==10)d="91"+d;Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://api."+"whatsapp."+"com/send?phone="+d+"&text="+Uri.encode(m)));i.setPackage("com.whatsapp");startActivity(i);new Handler(Looper.getMainLooper()).postDelayed(()->{if(JeevanAccService.instance!=null&&!JeevanAccService.instance.clickText("Send"))JeevanAccService.instance.clickText("भेजें");},3500);}else{openApp("whatsapp");}speak("WhatsApp bhej diya");return "WhatsApp bhej diya";}
        @JavascriptInterface public String sendSMS(String t,String m){String n=t.replaceAll("\\D","");if(n.length()<10)n=findContactNumber(t).replaceAll("\\D","");if(n.isEmpty())return "Number nahi mila";SmsManager.getDefault().sendTextMessage(n,null,m,null,null);return "SMS bhej diya";}
        @JavascriptInterface public String triggerSOS(String n){if(n==null||n.isEmpty())n="112";sendSMS(n,"EMERGENCY SOS! Help needed.");callNum(n);return "SOS Active!";}
        @JavascriptInterface public String playYoutube(String s){Intent i=new Intent(Intent.ACTION_SEARCH);i.setPackage("com.google.android.youtube");i.putExtra("query",s);i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);return "YouTube: "+s;}
        @JavascriptInterface public String setAlarm(int h,int m){startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,h).putExtra(AlarmClock.EXTRA_MINUTES,m).putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Alarm set";}
        @JavascriptInterface public String setTimer(int s){startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,s).putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Timer set";}
        @JavascriptInterface public String callNum(String t){String n=t.replaceAll("\\D","");if(n.length()<5)n=findContactNumber(t).replaceAll("\\D","");if(n.isEmpty())return "Number nahi mila";startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+n)));return "Calling "+t;}
        @JavascriptInterface public String control(String a,String s){try{if(a.contains("home")&&JeevanAccService.instance!=null){JeevanAccService.instance.goHome();return "Home";}if(a.contains("back")&&JeevanAccService.instance!=null){JeevanAccService.instance.goBack();return "Back";}if(a.contains("recent")&&JeevanAccService.instance!=null){JeevanAccService.instance.recents();return "Recents";}if(a.contains("scroll")&&JeevanAccService.instance!=null){JeevanAccService.instance.scrollDown();return "Scrolled";}if(a.contains("screenshot")&&JeevanAccService.instance!=null){JeevanAccService.instance.takeShot();return "Screenshot";}if(a.contains("read")&&JeevanAccService.instance!=null){return JeevanAccService.instance.readScreen();}if(a.contains("click")&&JeevanAccService.instance!=null){return JeevanAccService.instance.clickText(s)?"Clicked "+s:"Not found";}if(a.contains("type")&&JeevanAccService.instance!=null){return JeevanAccService.instance.typeInFocused(s)?"Typed":"No input";}if(a.contains("media")){AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);int c=s.equals("next")?KeyEvent.KEYCODE_MEDIA_NEXT:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,c));am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,c));return "Media";}if(a.contains("volume")){AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);am.adjustStreamVolume(AudioManager.STREAM_MUSIC,s.equals("down")?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_RAISE,AudioManager.FLAG_SHOW_UI);return "Volume";}if(a.contains("torch")){CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE);cm.setTorchMode(cm.getCameraIdList()[0],!s.equals("off"));return "Torch";}}catch(Exception e){}return "Done";}
    }
}
        @JavascriptInterface public String playYoutube(String s){Intent i=new Intent(Intent.ACTION_SEARCH);i.setPackage("com.google.android.youtube");i.putExtra("query",s);i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);return "YouTube: "+s;}
        @JavascriptInterface public String setAlarm(int h,int m){startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,h).putExtra(AlarmClock.EXTRA_MINUTES,m).putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Alarm set";}
        @JavascriptInterface public String setTimer(int s){startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,s).putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Timer set";}
        @JavascriptInterface public String callNum(String t){String n=t.replaceAll("\\D","");if(n.length()<5)n=findContactNumber(t).replaceAll("\\D","");if(n.isEmpty())return "Number nahi mila";startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+n)));return "Calling "+t;}
        @JavascriptInterface public String control(String a,String s){try{if(a.contains("home")&&JeevanAccService.instance!=null){JeevanAccService.instance.goHome();return "Home";}if(a.contains("back")&&JeevanAccService.instance!=null){JeevanAccService.instance.goBack();return "Back";}if(a.contains("recent")&&JeevanAccService.instance!=null){JeevanAccService.instance.recents();return "Recents";}if(a.contains("scroll")&&JeevanAccService.instance!=null){JeevanAccService.instance.scrollDown();return "Scrolled";}if(a.contains("screenshot")&&JeevanAccService.instance!=null){JeevanAccService.instance.takeShot();return "Screenshot";}if(a.contains("read")&&JeevanAccService.instance!=null){return JeevanAccService.instance.readScreen();}if(a.contains("click")&&JeevanAccService.instance!=null){return JeevanAccService.instance.clickText(s)?"Clicked "+s:"Not found";}if(a.contains("type")&&JeevanAccService.instance!=null){return JeevanAccService.instance.typeInFocused(s)?"Typed":"No input";}if(a.contains("media")){AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);int c=s.equals("next")?KeyEvent.KEYCODE_MEDIA_NEXT:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,c));am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,c));return "Media";}if(a.contains("volume")){AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);am.adjustStreamVolume(AudioManager.STREAM_MUSIC,s.equals("down")?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_RAISE,AudioManager.FLAG_SHOW_UI);return "Volume";}if(a.contains("torch")){CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE);cm.setTorchMode(cm.getCameraIdList()[0],!s.equals("off"));return "Torch";}}catch(Exception e){}return "Done";}
    }
}

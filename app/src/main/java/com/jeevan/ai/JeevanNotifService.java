package com.jeevan.ai;
import android.app.Notification;
import android.service.notification.*;
public class JeevanNotifService extends NotificationListenerService {
    public static String lastMsg = "कोई नया मैसेज नहीं है";
    @Override public void onNotificationPosted(StatusBarNotification s) {
        if (s == null || s.getNotification() == null) return;
        String t = s.getNotification().extras.getString(Notification.EXTRA_TITLE, "");
        CharSequence m = s.getNotification().extras.getCharSequence(Notification.EXTRA_TEXT, "");
        if (!t.isEmpty() && m != null) lastMsg = t + ": " + m.toString();
    }
}

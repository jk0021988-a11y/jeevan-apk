package com.jeevan.ai;
import android.content.*;
import android.telephony.TelephonyManager;
public class CallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (TelephonyManager.EXTRA_STATE_RINGING.equals(i.getStringExtra(TelephonyManager.EXTRA_STATE))) {
            Intent s = new Intent(c, BubbleService.class);
            s.putExtra("ring", i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER));
            c.startService(s);
        }
    }
}

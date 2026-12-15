package com.jeevan.ai;
import android.app.Service;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.*;
import android.widget.TextView;

public class BubbleService extends Service {
    private WindowManager wm;
    private View bubble;
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        TextView tv = new TextView(this);
        tv.setText("JEEVAN");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColors(new int[]{0xFF38BDF8, 0xFF8B5CF6, 0xFF3B0764});
        gd.setStroke(4, 0xFF06B6D4);
        tv.setBackground(gd);
        bubble = tv;

        int size = (int) (74 * getResources().getDisplayMetrics().density);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = 40; p.y = 300;

        bubble.setOnTouchListener(new View.OnTouchListener() {
            int ix, iy; float tx, ty; long t0;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        ix = p.x; iy = p.y; tx = e.getRawX(); ty = e.getRawY(); t0 = System.currentTimeMillis(); return true;
                    case MotionEvent.ACTION_MOVE:
                        p.x = ix + (int)(e.getRawX() - tx); p.y = iy + (int)(e.getRawY() - ty);
                        wm.updateViewLayout(bubble, p); return true;
                    case MotionEvent.ACTION_UP:
                        if (System.currentTimeMillis() - t0 < 200) {
                            Intent i = new Intent(BubbleService.this, MainActivity.class);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(i);
                        }
                        return true;
                }
                return false;
            }
        });
        wm.addView(bubble, p);
    }
    @Override public void onDestroy() { super.onDestroy(); if (bubble != null) wm.removeView(bubble); }
}

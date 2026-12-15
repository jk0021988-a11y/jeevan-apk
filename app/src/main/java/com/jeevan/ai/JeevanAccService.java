package com.jeevan.ai;
import android.accessibilityservice.*;
import android.graphics.Path;
import android.os.Bundle;
import android.view.accessibility.*;
public class JeevanAccService extends AccessibilityService {
    public static JeevanAccService instance;
    @Override public void onServiceConnected() { instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    public void goHome() { performGlobalAction(GLOBAL_ACTION_HOME); }
    public void goBack() { performGlobalAction(GLOBAL_ACTION_BACK); }
    public void recents() { performGlobalAction(GLOBAL_ACTION_RECENTS); }
    public void takeShot() { if (android.os.Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT); }
    public void scrollDown() { Path p = new Path(); p.moveTo(500, 1400); p.lineTo(500, 400); dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 300)).build(), null, null); }
    public boolean clickText(String t) { AccessibilityNodeInfo r = getRootInActiveWindow(); if (r == null) return false; for (AccessibilityNodeInfo n : r.findAccessibilityNodeInfosByText(t)) { AccessibilityNodeInfo c = n; while (c != null) { if (c.isClickable() && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true; c = c.getParent(); } } return false; }
    public boolean typeInFocused(String t) { AccessibilityNodeInfo r = getRootInActiveWindow(); if (r == null) return false; AccessibilityNodeInfo f = r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT); if (f != null) { Bundle b = new Bundle(); b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t); return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b); } return false; }
    public String readScreen() { AccessibilityNodeInfo r = getRootInActiveWindow(); if (r == null) return "Empty"; StringBuilder s = new StringBuilder(); col(r, s); return s.toString(); }
    private void col(AccessibilityNodeInfo n, StringBuilder s) { if (n == null || s.length() > 1500) return; if (n.getText() != null) s.append(n.getText()).append(" | "); for (int i = 0; i < n.getChildCount(); i++) col(n.getChild(i), s); }
}

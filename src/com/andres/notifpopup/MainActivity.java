// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

public class MainActivity extends Activity {
    private TextView status;
    private Button toggle, silent, timeout;
    private LinearLayout repliesBox;
    private int pendingDelete = -1;
    private static final int REQ_ADD = 10;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int w = getResources().getDisplayMetrics().widthPixels;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.BLACK);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding((int) (w * .12), (int) (w * .15), (int) (w * .12), (int) (w * .2));

        TextView t = new TextView(this);
        t.setText("Notif Popup");
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        col.addView(t);

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        status.setTextColor(0xFFBDC1C6);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 12, 0, 12);
        col.addView(status);

        toggle = pill();
        toggle.setOnClickListener(v -> { Prefs.setEnabled(this, !Prefs.enabled(this)); refresh(); });
        col.addView(toggle);

        silent = pill();
        silent.setOnClickListener(v -> { Prefs.setIncludeSilent(this, !Prefs.includeSilent(this)); refresh(); });
        col.addView(silent);

        timeout = pill();
        timeout.setOnClickListener(v -> {
            int[] opts = {10, 20, 30, 60};
            int cur = Prefs.timeoutSec(this), next = opts[0];
            for (int k = 0; k < opts.length; k++) if (opts[k] == cur) next = opts[(k + 1) % opts.length];
            Prefs.setTimeoutSec(this, next); refresh();
        });
        col.addView(timeout);

        Button grant = pill();
        grant.setText("Notification access");
        grant.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); } catch (Exception ignored) {}
        });
        col.addView(grant);

        Button overlay = pill();
        overlay.setText("Display over apps");
        overlay.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
        });
        col.addView(overlay);

        TextView rh = new TextView(this);
        rh.setText("Quick replies (tap twice to delete)");
        rh.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        rh.setTextColor(0xFF9AA0A6);
        rh.setGravity(Gravity.CENTER);
        rh.setPadding(0, 24, 0, 6);
        col.addView(rh);
        repliesBox = new LinearLayout(this);
        repliesBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(repliesBox);
        Button add = pill();
        add.setText("+ Add reply");
        add.setOnClickListener(v -> {
            try { startActivityForResult(Replies.keyboardIntent("New quick reply"), REQ_ADD); } catch (Exception ignored) {}
        });
        col.addView(add);

        sv.addView(col);
        setContentView(sv);
    }

    private Button pill() {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFF303134);
        d.setCornerRadius(60);
        b.setBackground(d);
        b.setPadding(24, 18, 24, 18);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = 10;
        b.setLayoutParams(lp);
        return b;
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean listener = flat != null && flat.contains(new ComponentName(this, NotifListener.class).flattenToString());
        boolean ov = Settings.canDrawOverlays(this);
        status.setText("Notification access: " + (listener ? "OK" : "MISSING")
                + "\nPop-up permission: " + (ov ? "OK" : "MISSING"));
        toggle.setText(Prefs.enabled(this) ? "Popups: ON" : "Popups: OFF");
        silent.setText(Prefs.includeSilent(this) ? "Silent notifs: shown" : "Silent notifs: hidden");
        timeout.setText("Auto-close: " + Prefs.timeoutSec(this) + "s");
        renderReplies();
    }

    private void renderReplies() {
        repliesBox.removeAllViews();
        List<String> l = Replies.list(this);
        for (int k = 0; k < l.size(); k++) {
            final int idx = k;
            Button b = pill();
            b.setAllCaps(false);
            b.setText(idx == pendingDelete ? "Delete \"" + l.get(idx) + "\"?" : l.get(idx));
            b.setOnClickListener(v -> {
                if (pendingDelete == idx) {
                    List<String> cur = Replies.list(this);
                    cur.remove(idx);
                    Replies.save(this, cur);
                    pendingDelete = -1;
                } else pendingDelete = idx;
                renderReplies();
            });
            repliesBox.addView(b);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_ADD || res != RESULT_OK) return;
        String t = Replies.resultText(data);
        if (t == null || t.trim().isEmpty()) return;
        List<String> cur = Replies.list(this);
        cur.add(t.trim());
        Replies.save(this, cur);
        renderReplies();
    }
}

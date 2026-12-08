// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.RemoteInput;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PopupActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable closer = this::finishAndRemoveTask;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ScrollView scroll;
    private LinearLayout body;
    private Item item;
    private int screenW;
    private int generation;
    private static final int DEFAULT_ACCENT = 0xFF1A73E8;
    private int accent = DEFAULT_ACCENT, onAccent = Color.WHITE, labelColor = 0xFF8AB4F8, bubbleColor = 0xFF202124;

    private static double luminance(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        screenW = getResources().getDisplayMetrics().widthPixels;
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setFillViewport(true);
        scroll.setFocusable(true);
        scroll.setFocusableInTouchMode(true);
        setContentView(scroll);
        bind(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        bind(intent);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void bind(Intent i) {
        Item it = NotifListener.items.get(i.getStringExtra("key"));
        if (it == null) { finishAndRemoveTask(); return; }
        item = it;
        generation++;
        int side = (int) (screenW * 0.12f);
        accent = it.color != 0 ? (it.color | 0xFF000000) : DEFAULT_ACCENT;
        onAccent = luminance(accent) > 0.5 ? Color.BLACK : Color.WHITE;
        labelColor = luminance(accent) < 0.2 ? blend(accent, Color.WHITE, 0.45f) : accent;
        bubbleColor = blend(0xFF1C1C1E, accent, 0.18f);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(side, (int) (screenW * 0.10f), side, (int) (screenW * 0.22f));

        if (it.largeIcon != null) {
            ImageView av = new ImageView(this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
            });
            av.setClipToOutline(true);
            body.addView(av, new LinearLayout.LayoutParams(dp(36), dp(36)));
            it.largeIcon.loadDrawableAsync(this, av::setImageDrawable, h);
        }

        TextView app = tv(13, labelColor, true);
        app.setGravity(Gravity.CENTER);
        app.setText(it.app);
        body.addView(app);
        TextView time = tv(12, 0xFF9AA0A6, false);
        time.setGravity(Gravity.CENTER);
        time.setText(DateFormat.getTimeFormat(this).format(it.when));
        body.addView(time);

        if (!it.title.isEmpty()) {
            TextView t = tv(17, Color.WHITE, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(6), 0, dp(4));
            t.setText(it.title);
            body.addView(t);
        }

        if (!it.msgs.isEmpty()) {
            for (Item.Msg m : it.msgs) addMessage(m);
        } else if (!it.text.isEmpty()) {
            TextView t = tv(16, 0xFFE8EAED, false);
            t.setLineSpacing(0, 1.1f);
            t.setText(it.text);
            body.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }

        if (it.picture != null) {
            addImage().setImageBitmap(it.picture);
        } else if (it.pictureIcon != null) {
            ImageView iv = addImage();
            it.pictureIcon.loadDrawableAsync(this, iv::setImageDrawable, h);
        }

        if (it.reply != null) addReplySection();

        Button open = btn(it.open != null ? "Open chat" : "Open app", accent);
        open.setTextColor(onAccent);
        open.setOnClickListener(v -> openNotification());
        addButton(open, 12);
        Button clear = btn("Clear", 0xFF3C4043);
        clear.setOnClickListener(v -> {
            NotifListener l = NotifListener.instance;
            if (l != null) try { l.cancelNotification(item.key); } catch (Exception ignored) {}
            finishAndRemoveTask();
        });
        addButton(clear, 6);
        Button close = btn("Close", 0xFF3C4043);
        close.setOnClickListener(v -> finishAndRemoveTask());
        addButton(close, 6);

        scroll.removeAllViews();
        scroll.addView(body);
        scroll.scrollTo(0, 0);
        scroll.requestFocus();
        armTimeout();
    }

    private void addMessage(Item.Msg m) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bubbleColor);
        bg.setCornerRadius(dp(14));
        row.setBackground(bg);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        body.addView(row, lp);

        if (!m.sender.isEmpty() && !m.sender.equals(item.title)) {
            TextView s = tv(13, labelColor, true);
            s.setText(m.sender);
            row.addView(s);
        }
        if (m.isImage()) {
            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
            ilp.topMargin = dp(4);
            row.addView(iv, ilp);
            loadUri(m.uri, iv);
        }
        if (!m.text.isEmpty()) {
            TextView t = tv(15, 0xFFE8EAED, false);
            t.setLineSpacing(0, 1.1f);
            t.setText(m.text);
            row.addView(t);
        }
    }

    private static final int REQ_KEYBOARD = 1, REQ_VOICE = 2;

    private void addReplySection() {
        TextView hdr = tv(12, 0xFF9AA0A6, true);
        hdr.setText("Quick reply");
        hdr.setGravity(Gravity.CENTER);
        hdr.setPadding(0, dp(12), 0, 0);
        body.addView(hdr, new LinearLayout.LayoutParams(-1, -2));

        for (String r : Replies.list(this)) {
            Button b = btn(r, bubbleColor);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            b.setOnClickListener(v -> sendReply(r, RemoteInput.SOURCE_CHOICE));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(38));
            lp.topMargin = dp(5);
            body.addView(b, lp);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button kb = btn("⌨ Write", 0xFF3C4043);
        kb.setOnClickListener(v -> launchInput(Replies.keyboardIntent("Reply to " + item.title), REQ_KEYBOARD));
        Button mic = btn("🎤 Voice", 0xFF3C4043);
        mic.setOnClickListener(v -> launchInput(Replies.voiceIntent(), REQ_VOICE));
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, dp(44), 1f);
        a.rightMargin = dp(3);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b2.leftMargin = dp(3);
        row.addView(kb, a);
        row.addView(mic, b2);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = dp(8);
        body.addView(row, rl);
    }

    private void launchInput(Intent i, int req) {
        try {
            h.removeCallbacks(closer);       // don't auto-close while the user is typing/talking
            startActivityForResult(i, req);
        } catch (Exception e) {
            Toast.makeText(this, "Input not available", Toast.LENGTH_SHORT).show();
            armTimeout();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        armTimeout();
        if (res != RESULT_OK) return;
        String text = Replies.resultText(data);
        if (text != null && !text.trim().isEmpty())
            sendReply(text.trim(), req == REQ_VOICE ? RemoteInput.SOURCE_FREE_FORM_INPUT : RemoteInput.SOURCE_FREE_FORM_INPUT);
    }

    private void sendReply(String text, int source) {
        try {
            Replies.send(this, item, text, source);
            Toast.makeText(this, "Sent: " + text, Toast.LENGTH_SHORT).show();
            Log.i(NotifListener.TAG, "reply sent to " + item.key);
        } catch (Exception e) {
            Log.w(NotifListener.TAG, "reply failed", e);
            Toast.makeText(this, "Couldn't send", Toast.LENGTH_SHORT).show();
            return;
        }
        finishAndRemoveTask();
    }

    private ImageView addImage() {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        body.addView(iv, lp);
        return iv;
    }

    private void loadUri(Uri uri, ImageView target) {
        final int gen = generation;
        io.execute(() -> {
            Bitmap bmp = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
                int sample = 1;
                while (o.outWidth / (sample * 2) >= screenW) sample *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = sample;
                try (InputStream in = getContentResolver().openInputStream(uri)) { bmp = BitmapFactory.decodeStream(in, null, o2); }
            } catch (Exception e) {
                Log.w(NotifListener.TAG, "image load failed " + uri + ": " + e);
            }
            final Bitmap result = bmp;
            h.post(() -> {
                if (gen != generation || isDestroyed()) return;
                if (result != null) target.setImageBitmap(result);
                else target.setVisibility(View.GONE);
            });
        });
    }

    private void addButton(Button b, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.topMargin = dp(topDp);
        body.addView(b, lp);
    }

    private TextView tv(float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button btn(String label, int bg) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(22));
        b.setBackground(d);
        return b;
    }

    private void armTimeout() {
        h.removeCallbacks(closer);
        h.postDelayed(closer, Prefs.timeoutSec(this) * 1000L);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) { armTimeout(); return super.dispatchTouchEvent(ev); }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) { armTimeout(); return super.dispatchGenericMotionEvent(ev); }

    private void openNotification() {
        boolean ok = false;
        if (item.open != null) {
            try {
                Bundle opts = null;
                if (Build.VERSION.SDK_INT >= 34) {
                    ActivityOptions o = ActivityOptions.makeBasic();
                    o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    opts = o.toBundle();
                }
                item.open.send(this, 0, null, null, null, null, opts);
                ok = true;
            } catch (Exception e) { Log.w(NotifListener.TAG, "open failed", e); }
        }
        if (!ok) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(item.pkg);
            if (launch != null) try { startActivity(launch); } catch (Exception ignored) {}
        }
        finishAndRemoveTask();
    }

    @Override
    protected void onDestroy() { h.removeCallbacks(closer); io.shutdownNow(); super.onDestroy(); }
}

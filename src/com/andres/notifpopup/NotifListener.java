// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class NotifListener extends NotificationListenerService {
    static final String TAG = "NotifPopup";
    static NotifListener instance;
    static final Map<String, Item> items = new ConcurrentHashMap<>();
    private final Map<String, Integer> lastHash = new HashMap<>();

    @Override public void onListenerConnected() { instance = this; Log.i(TAG, "listener connected"); }
    @Override public void onListenerDisconnected() { instance = null; }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        lastHash.remove(sbn.getKey());
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try { handle(sbn); } catch (Throwable t) { Log.e(TAG, "handle failed", t); }
    }

    private void handle(StatusBarNotification sbn) {
        if (!Prefs.enabled(this)) return;
        if (getPackageName().equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (sbn.isOngoing()) return;
        if ((n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        if (Notification.CATEGORY_TRANSPORT.equals(n.category)
                || Notification.CATEGORY_PROGRESS.equals(n.category)
                || Notification.CATEGORY_SERVICE.equals(n.category)) return;

        RankingMap rm = getCurrentRanking();
        Ranking r = new Ranking();
        if (rm != null && rm.getRanking(sbn.getKey(), r)) {
            int minImp = Prefs.includeSilent(this) ? NotificationManager.IMPORTANCE_LOW
                                                   : NotificationManager.IMPORTANCE_DEFAULT;
            if (r.getImportance() < minImp) return;
            if (!r.matchesInterruptionFilter()) return;
        }

        Item it = build(sbn);
        if (it.title.isEmpty() && it.text.isEmpty() && it.msgs.isEmpty()) return;

        // Dedupe: only pop when the visible content actually changed.
        StringBuilder sig = new StringBuilder(it.title).append('\0').append(it.text);
        for (Item.Msg m : it.msgs) sig.append('\0').append(m.time).append(m.text).append(m.uri);
        int h = sig.toString().hashCode();
        Integer prev = lastHash.get(sbn.getKey());
        if (prev != null && prev == h) return;
        lastHash.put(sbn.getKey(), h);
        if (prev != null && (n.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0) return;

        if (it.lastFromMe) { Log.d(TAG, "skip own message " + it.key); return; }
        items.put(it.key, it);
        wakeScreen();

        Intent i = new Intent(this, PopupActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        i.putExtra("key", it.key);
        Log.i(TAG, "popup " + it.key + " msgs=" + it.msgs.size() + " open=" + it.debugOpen);
        startActivity(i);
    }

    private Item build(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        Bundle ex = n.extras;
        Item it = new Item();
        it.key = sbn.getKey();
        it.pkg = sbn.getPackageName();
        it.when = n.when != 0 ? n.when : sbn.getPostTime();

        String conv = str(ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        it.title = !conv.isEmpty() ? conv : str(ex.getCharSequence(Notification.EXTRA_TITLE_BIG));
        if (it.title.isEmpty()) it.title = str(ex.getCharSequence(Notification.EXTRA_TITLE));

        String app = appLabel(it.pkg);
        String sub = str(ex.getCharSequence(Notification.EXTRA_SUB_TEXT));
        it.app = sub.isEmpty() ? app : app + " · " + sub;

        // MessagingStyle messages (WhatsApp, Google Messages, ...)
        Parcelable[] msgs = ex.getParcelableArray(Notification.EXTRA_MESSAGES);
        String self = str(ex.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME));
        Object mu = ex.get(Notification.EXTRA_MESSAGING_PERSON);
        String selfName = mu instanceof Person ? str(((Person) mu).getName()) : "";
        if (msgs != null) {
            int start = Math.max(0, msgs.length - 8);
            for (int k = start; k < msgs.length; k++) {
                if (!(msgs[k] instanceof Bundle)) continue;
                Bundle b = (Bundle) msgs[k];
                Item.Msg m = new Item.Msg();
                m.text = str(b.getCharSequence("text"));
                CharSequence s = b.getCharSequence("sender");
                Object p = b.get("sender_person");
                if (s == null && p instanceof Person) s = ((Person) p).getName();
                m.sender = str(s);
                m.mime = b.getString("type");
                Object u = b.get("uri");
                if (u instanceof Uri) m.uri = (Uri) u;
                m.time = b.getLong("time");
                m.fromMe = (s == null && p == null)
                        || (!m.sender.isEmpty() && (m.sender.equals(self) || m.sender.equals(selfName)));
                if (!m.text.isEmpty() || m.uri != null) it.msgs.add(m);
            }
        }

        if (!it.msgs.isEmpty()) it.lastFromMe = it.msgs.get(it.msgs.size() - 1).fromMe;

        String big = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (!big.isEmpty()) it.text = big;
        else {
            CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) {
                StringBuilder sb = new StringBuilder();
                for (CharSequence l : lines) { if (sb.length() > 0) sb.append('\n'); sb.append(l); }
                it.text = sb.toString();
            } else it.text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
        }

        Object pic = ex.get(Notification.EXTRA_PICTURE);
        if (pic instanceof Bitmap) it.picture = (Bitmap) pic;
        else if (pic instanceof Icon) it.pictureIcon = (Icon) pic;
        Object picIcon = ex.get("android.pictureIcon");
        if (it.picture == null && picIcon instanceof Icon) it.pictureIcon = (Icon) picIcon;
        it.largeIcon = n.getLargeIcon();
        it.color = n.color;

        pickOpenIntent(n, it);
        pickReplyAction(n, it);
        return it;
    }

    /**
     * Find the intent that opens the conversation. Uses contentIntent when present;
     * WhatsApp on Wear has none and instead exposes an "Open on watch" action.
     */
    private void pickOpenIntent(Notification n, Item it) {
        if (n.contentIntent != null) { it.open = n.contentIntent; it.debugOpen = "content"; return; }
        if (n.actions == null) return;
        Notification.Action best = null;
        int bestScore = 0;
        for (Notification.Action a : n.actions) {
            if (a.actionIntent == null) continue;
            if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) continue;
            String t = a.title == null ? "" : a.title.toString().toLowerCase(Locale.ROOT);
            if (t.contains("teléfono") || t.contains("telefono") || t.contains("phone")) continue;
            int score = 0;
            if (t.contains("reloj") || t.contains("watch")) score += 2;
            if (t.contains("abrir") || t.contains("open") || t.contains("ver") || t.contains("view")) score += 1;
            if (score > bestScore) { bestScore = score; best = a; }
        }
        if (best != null) { it.open = best.actionIntent; it.debugOpen = "action:" + best.title; }
    }

    private void pickReplyAction(Notification n, Item it) {
        if (n.actions == null) return;
        for (Notification.Action a : n.actions) {
            android.app.RemoteInput[] ris = a.getRemoteInputs();
            if (a.actionIntent == null || ris == null) continue;
            for (android.app.RemoteInput ri : ris) {
                if (ri.getAllowFreeFormInput()) {
                    it.reply = a.actionIntent;
                    it.replyInputs = ris;
                    it.replyKey = ri.getResultKey();
                    return;
                }
            }
        }
    }

    private void wakeScreen() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        @SuppressWarnings("deprecation")
        PowerManager.WakeLock wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP
                        | PowerManager.ON_AFTER_RELEASE, "notifpopup:wake");
        wl.acquire(3000);
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return pkg; }
    }

    static String str(CharSequence cs) { return cs == null ? "" : cs.toString().trim(); }
}

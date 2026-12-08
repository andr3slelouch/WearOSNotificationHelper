// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.app.PendingIntent;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/** Snapshot of a notification, handed from the listener to the popup (same process). */
final class Item {
    String key, pkg, app, title, text;
    long when;
    int color;               // app accent colour from Notification.color (0 = none)
    final List<Msg> msgs = new ArrayList<>();
    Bitmap picture;          // BigPictureStyle bitmap
    Icon pictureIcon;        // BigPictureStyle icon (API 31+)
    Icon largeIcon;          // avatar / contact photo
    PendingIntent open;      // what "Open" fires
    PendingIntent reply;     // action that accepts a RemoteInput text reply
    android.app.RemoteInput[] replyInputs;
    String replyKey;
    boolean lastFromMe;      // newest message was sent by the user (e.g. our own reply)
    String debugOpen;

    static final class Msg {
        String sender, text, mime;
        Uri uri;
        long time;
        boolean fromMe;
        boolean isImage() {
            return uri != null && (mime == null || mime.startsWith("image/"));
        }
    }
}

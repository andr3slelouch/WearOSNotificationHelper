// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("prefs", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return p(c).getBoolean("enabled", true); }
    static void setEnabled(Context c, boolean v) { p(c).edit().putBoolean("enabled", v).apply(); }
    static int timeoutSec(Context c) { return p(c).getInt("timeout", 20); }
    static void setTimeoutSec(Context c, int v) { p(c).edit().putInt("timeout", v).apply(); }
    static boolean includeSilent(Context c) { return p(c).getBoolean("silent", false); }
    static void setIncludeSilent(Context c, boolean v) { p(c).edit().putBoolean("silent", v).apply(); }
}

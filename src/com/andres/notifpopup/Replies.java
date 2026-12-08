// SPDX-License-Identifier: GPL-3.0-or-later
// Notif Popup - full-screen notification popups for Wear OS
// Copyright (C) 2026 andr3slelouch

package com.andres.notifpopup;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Predefined quick replies + helpers for keyboard/voice input and sending replies. */
final class Replies {
    static final String ACTION_WEAR_INPUT = "android.support.wearable.input.action.REMOTE_INPUT";
    static final String EXTRA_WEAR_INPUTS = "android.support.wearable.input.extra.REMOTE_INPUTS";
    static final String EXTRA_WEAR_TITLE = "android.support.wearable.input.extra.TITLE";
    static final String INPUT_KEY = "notifpopup_text";
    private static final String SEP = "\u001F";
    private static final List<String> DEFAULTS =
            Arrays.asList("Ok", "Sí", "No", "👍", "Voy en camino", "Te llamo luego");

    static List<String> list(Context c) {
        String raw = c.getSharedPreferences("prefs", Context.MODE_PRIVATE).getString("replies", null);
        if (raw == null) return new ArrayList<>(DEFAULTS);
        List<String> out = new ArrayList<>();
        if (!raw.isEmpty()) out.addAll(Arrays.asList(raw.split(SEP)));
        return out;
    }

    static void save(Context c, List<String> l) {
        c.getSharedPreferences("prefs", Context.MODE_PRIVATE).edit().putString("replies", String.join(SEP, l)).apply();
    }

    /** Wear system input screen (keyboard, handwriting, voice, emoji). */
    static Intent keyboardIntent(String title) {
        Intent i = new Intent(ACTION_WEAR_INPUT);
        i.putExtra(EXTRA_WEAR_INPUTS, new RemoteInput[]{
                new RemoteInput.Builder(INPUT_KEY).setLabel(title).setAllowFreeFormInput(true).build()});
        i.putExtra(EXTRA_WEAR_TITLE, title);
        return i;
    }

    static Intent voiceIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your reply");
        return i;
    }

    /** Extracts typed/spoken text from either input screen's result. */
    static String resultText(Intent data) {
        if (data == null) return null;
        Bundle r = RemoteInput.getResultsFromIntent(data);
        if (r != null && r.getCharSequence(INPUT_KEY) != null) return r.getCharSequence(INPUT_KEY).toString();
        ArrayList<String> speech = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (speech != null && !speech.isEmpty()) return speech.get(0);
        return null;
    }

    /** Sends text through the notification's own reply action (as if replied from the notification). */
    static void send(Context c, Item it, String text, int source) throws PendingIntent.CanceledException {
        Intent fill = new Intent();
        Bundle results = new Bundle();
        results.putCharSequence(it.replyKey, text);
        RemoteInput.addResultsToIntent(it.replyInputs, fill, results);
        RemoteInput.setResultsSource(fill, source);
        Bundle opts = null;
        if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions o = ActivityOptions.makeBasic();
            o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            opts = o.toBundle();
        }
        it.reply.send(c, 0, fill, null, null, null, opts);
    }
}

# Notif Popup for Wear OS

Show every incoming notification **full-screen and instantly** on your Wear OS watch.
You can read it, reply, or open the chat without tapping or swiping first.

Tested on a **Google Pixel Watch (1st gen), Wear OS 5.1 (Android 15 / API 35)**.

## The problem

When a notification arrives on Wear OS (the Pixel Watch on Wear OS 5.x in particular), the watch
doesn't show you the message. It shows a small preview, or only an indicator. To read the
notification you have to:

1. raise your wrist and wake the screen,
2. tap the preview, or swipe up into the notification list,
3. find the notification and open it.

By then the moment has often passed, and on a busy day you repeat that gesture dozens of times.

Other watches handle this differently. A **Samsung Galaxy Watch**, for example, wakes the screen and
shows the full notification as soon as it arrives, so a glance at your wrist is enough. Wear OS on the
Pixel Watch has no setting for this.

Some "notification helper" apps try to fix it, but on recent Wear OS versions they usually fail:

- Android blocks apps from opening a screen from the background, so the popup never appears.
- WhatsApp's watch notifications have no normal tap action, so their "Open" buttons do nothing.

**Notif Popup** fixes this. Each new notification wakes the screen and shows the full content right
away. You can scroll it with the crown, answer with a quick reply, the keyboard or your voice, or jump
straight into the chat.

## Features

- **Instant full-screen popup**: wakes the display (even from ambient / screen-off) and shows the app,
  time, title and full text.
- **Conversations**: for WhatsApp, Google Messages and other chat apps, it shows the last messages,
  each with its sender and the contact's photo.
- **App colors**: the popup uses the color of the app that sent the notification (WhatsApp green, and so on).
- **Open chat**: opens the exact conversation. For WhatsApp it uses the notification's
  "Open on watch" action, because WhatsApp sets no normal tap action. Other apps use their normal tap action.
- **Reply without opening the app**:
  - one-tap quick replies that you set yourself (defaults: *Ok, Sí, No, 👍, Voy en camino, Te llamo luego*),
  - **Write**: the Wear OS input screen (keyboard, handwriting, emoji, voice),
  - **Voice**: speech-to-text directly.

  Replies go through the notification's own reply action, the same as replying from the notification
  shade, so this works with any app whose notifications can be replied to.
- **Clear / Close** buttons, swipe-to-dismiss, and auto-close after a delay you choose (10/20/30/60 s).
  The timer pauses while you type or speak.
- **Big-picture notifications**: their images are shown.
- **Smart filtering**: skips silent, ongoing (music, timers, downloads), foreground-service and group
  summary notifications. It respects Do Not Disturb, doesn't pop up again for updates with the same
  content, and doesn't pop up for your own replies.
- **No internet permission.** Nothing leaves your watch.

## Known limitations

- **WhatsApp photos are not shown.** The WhatsApp watch app sends only the text "📷 Photo". The image
  itself isn't in the notification, so no app on the watch can display it. A future phone companion app
  could send the image over to the watch.
- The quick-reply and "Open chat" detection was tuned for WhatsApp and Google Messages. Other apps
  fall back to their normal tap action, or to launching the app.
- The watch's own small notification preview may still appear briefly underneath the popup.
- Currently there is no Play Store build. You install it with `adb` (see below).

## Requirements

- A Wear OS 3+ watch (min API 30) with **developer options and ADB debugging** enabled
  (USB or wireless debugging).
- On your computer:
  - the Android SDK with **build-tools** and a **platform** (android-35/36 recommended),
  - JDK 11 or newer,
  - `adb`, `zip`.

  Gradle and Android Studio are not needed.

## Build

```bash
./build.sh
```

The script finds the SDK from `ANDROID_SDK`, `ANDROID_SDK_ROOT`, `ANDROID_HOME` or `~/Android/Sdk`,
and uses the newest build-tools and platform it finds. It signs with the standard Android debug key.
To sign with your own key, set `KEYSTORE`, `KEYSTORE_PASS` and `KEY_ALIAS`.

## Install

Pair and connect the watch with ADB first (Settings → Developer options → Wireless debugging):

```bash
adb pair <watch-ip>:<pairing-port>
adb connect <watch-ip>:<port>
```

Then:

```bash
./install.sh            # or: ./install.sh <adb-serial> if several devices are connected
```

`install.sh` installs the APK and grants the two permissions the app needs:

| Permission | Why | Granted with |
|---|---|---|
| Notification access | Read incoming notifications | `cmd notification allow_listener` |
| Display over other apps | Open the popup from the background (Android blocks this otherwise) | `appops set … SYSTEM_ALERT_WINDOW allow` |

It also adds the app to the battery-optimization allowlist, so it keeps working while the watch is idle.

You can also grant the permissions on the watch: open **Notif Popup** and use the
*Notification access* and *Display over apps* buttons.

## Usage

Open **Notif Popup** from the watch's app list to:

- turn popups on or off,
- show or hide silent notifications,
- change the auto-close delay,
- manage quick replies: **+ Add reply** opens the keyboard/voice screen. To delete a reply, tap it
  once, then tap again to confirm,
- check that both permissions are granted.

To try it without waiting for a real message:

```bash
adb shell cmd notification post -S bigtext -t "Hello" test "This should pop up instantly"
```

## How it works

| File | Role |
|---|---|
| `NotifListener.java` | `NotificationListenerService`. It filters notifications, collects the title, text, messages, images, colors and the open/reply actions, wakes the screen and starts the popup. |
| `PopupActivity.java` | The full-screen popup, which can show over the lock screen and turns the screen on. It draws the conversation, quick replies, the keyboard/voice buttons and Open/Clear/Close. |
| `Replies.java` | Stores your quick replies and starts the Wear OS input / speech screens. It sends replies through the notification's `RemoteInput` action. |
| `MainActivity.java` | The settings screen. |
| `Item.java`, `Prefs.java` | Data model and settings storage. |

The whole UI is built in code with no external libraries, which keeps the build down to `aapt2` +
`javac` + `d8` + `apksigner`.

## Contributing

Issues and pull requests are welcome, especially:

- testing on other watches (Galaxy Watch on Wear OS, TicWatch, etc.),
- better "Open" and reply detection for more messaging apps,
- translations of the UI strings.

## License

Copyright (C) 2026 andr3slelouch

This program is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
[LICENSE](LICENSE) file for details.

WhatsApp, Google Messages, Pixel Watch, Galaxy Watch and Wear OS are trademarks of their respective
owners. This project is not affiliated with or endorsed by any of them.

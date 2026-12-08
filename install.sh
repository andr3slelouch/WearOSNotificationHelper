#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Installs NotifPopup.apk on a watch connected with adb and grants the permissions it needs.
# Usage: ./install.sh [adb-serial]   (serial only needed if several devices are connected)
set -euo pipefail
cd "$(dirname "$0")"
ADB=(adb)
[ $# -ge 1 ] && ADB=(adb -s "$1")
PKG=com.andres.notifpopup
"${ADB[@]}" install -r NotifPopup.apk
"${ADB[@]}" shell cmd notification allow_listener "$PKG/$PKG.NotifListener"
"${ADB[@]}" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
"${ADB[@]}" shell cmd deviceidle whitelist "+$PKG" >/dev/null || true
echo "Installed and permissions granted."

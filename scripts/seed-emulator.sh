#!/usr/bin/env bash
set -u
export MSYS_NO_PATHCONV=1
S="${1:?usage: seed-emulator.sh <serial> [app id]}"
N=dev.tessera.launcher
P="${2:-$N.preview}"
a() { adb -s "$S" shell "$@"; }
a cmd package set-home-activity $P/$N.MainActivity
a appops set $P GET_USAGE_STATS allow
a pm grant $P android.permission.READ_CONTACTS
a pm grant $P android.permission.READ_CALENDAR
a pm grant $P android.permission.ACCESS_COARSE_LOCATION
a cmd notification allow_listener $P/$N.notify.TesseraNotificationListener

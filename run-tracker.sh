#!/usr/bin/env bash
# Launcher used by cron to open the ClickUp tracker GUI on the user's desktop.
# Works from wherever the project lives: paths are relative to this script.

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR="$DIR/target/clickup-tracker-1.0.0-jar-with-dependencies.jar"
LOG="$DIR/reminder.log"
JAVA="${JAVA:-java}"   # setup-cron.sh passes the full path, since cron's PATH is minimal

# cron has no desktop environment, so find the display ourselves.
export DISPLAY="${DISPLAY:-:0}"
if [ -z "$XAUTHORITY" ]; then
    for f in "/run/user/$(id -u)/gdm/Xauthority" \
             /run/user/"$(id -u)"/.mutter-Xwaylandauth.* \
             "$HOME/.Xauthority"; do
        if [ -f "$f" ]; then export XAUTHORITY="$f"; break; fi
    done
fi

echo "[$(date '+%F %T')] launching tracker" >> "$LOG"
"$JAVA" -jar "$JAR" >> "$LOG" 2>&1

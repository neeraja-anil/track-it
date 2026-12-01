#!/usr/bin/env bash
# Launcher used by cron to open the ClickUp tracker GUI on the user's X session.
export DISPLAY="${DISPLAY:-:0}"
export XAUTHORITY="${XAUTHORITY:-/run/user/$(id -u)/gdm/Xauthority}"

JAR="/code/clickup-tracker/target/clickup-tracker-1.0.0-jar-with-dependencies.jar"
LOG="/code/clickup-tracker/reminder.log"

echo "[$(date '+%F %T')] launching tracker" >> "$LOG"
/usr/bin/java -jar "$JAR" >> "$LOG" 2>&1

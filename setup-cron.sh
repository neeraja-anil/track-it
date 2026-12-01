#!/usr/bin/env bash
# Sets up (or removes) the daily cron reminder for the ClickUp Time Tracker.
#
#   ./setup-cron.sh                 weekdays at 17:00 (default)
#   ./setup-cron.sh 18:30           weekdays at 18:30
#   ./setup-cron.sh 18:30 daily     every day at 18:30
#   ./setup-cron.sh --status        show the current reminder
#   ./setup-cron.sh --remove        remove the reminder
#
# Safe to run again: it replaces its own entry and leaves other cron jobs alone.

set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LAUNCHER="$DIR/run-tracker.sh"
JAR="$DIR/target/clickup-tracker-1.0.0-jar-with-dependencies.jar"
MARKER="# clickup-tracker-reminder"

current_crontab() { crontab -l 2>/dev/null || true; }
# Drops our entry, plus entries added by hand before this script existed.
without_ours()    { current_crontab | grep -v -F -e "$MARKER" -e "$LAUNCHER" -e "ClickUp time-tracker reminder" || true; }

case "${1:-}" in
    -h|--help)
        sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'
        exit 0 ;;
    --status)
        if current_crontab | grep -q -F "$MARKER"; then
            echo "Reminder is set:"; current_crontab | grep -F "$MARKER"
        else
            echo "No reminder set."
        fi
        exit 0 ;;
    --remove)
        without_ours | crontab -
        echo "Reminder removed. Other cron jobs were left as they were."
        exit 0 ;;
esac

TIME="${1:-17:00}"
DAYS="${2:-weekdays}"

# --- validate time -----------------------------------------------------------
if [[ ! "$TIME" =~ ^([01]?[0-9]|2[0-3]):([0-5][0-9])$ ]]; then
    echo "Invalid time '$TIME'. Use 24-hour HH:MM, e.g. 17:00 or 9:30." >&2
    exit 1
fi
HOUR=$((10#${BASH_REMATCH[1]}))
MIN=$((10#${BASH_REMATCH[2]}))

case "$DAYS" in
    weekdays) DOW="1-5"; DAYS_TEXT="weekdays" ;;
    daily)    DOW="*";   DAYS_TEXT="every day" ;;
    *) echo "Invalid days '$DAYS'. Use 'weekdays' or 'daily'." >&2; exit 1 ;;
esac

# --- check prerequisites -----------------------------------------------------
command -v crontab >/dev/null || { echo "crontab not found. Install cron first." >&2; exit 1; }

JAVA_BIN="$(command -v java || true)"
if [ -z "$JAVA_BIN" ]; then
    echo "java not found. Install Java 17 or newer." >&2; exit 1
fi
JAVA_BIN="$(readlink -f "$JAVA_BIN")"

if [ ! -f "$JAR" ]; then
    if command -v mvn >/dev/null; then
        echo "App isn't built yet. Building with Maven..."
        (cd "$DIR" && mvn -q clean package)
    else
        echo "App isn't built ($JAR missing) and Maven isn't installed." >&2
        echo "Install Maven and run 'mvn clean package' in $DIR." >&2
        exit 1
    fi
fi

chmod +x "$LAUNCHER"

# --- install -----------------------------------------------------------------
LINE="$MIN $HOUR * * $DOW JAVA=$(printf '%q' "$JAVA_BIN") $(printf '%q' "$LAUNCHER") $MARKER"
{ without_ours; echo "$LINE"; } | crontab -

printf 'Reminder set: %s at %02d:%02d.\n' "$DAYS_TEXT" "$HOUR" "$MIN"
echo "  $LINE"
echo
echo "Check it any time:  $0 --status"
echo "Remove it:          $0 --remove"
echo "Launch log:         $DIR/reminder.log"

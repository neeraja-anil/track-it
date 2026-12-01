# ClickUp Time Tracker

A small desktop app for logging time against your ClickUp tasks. Paste your
personal API token, pick a workspace and one of your tasks, type how long you
worked, and click **Log Time**. The entry shows up in ClickUp like any other
time entry.

<!-- TODO: take a screenshot of the app window and save it as docs/screenshot.png -->
![ClickUp Time Tracker window](docs/screenshot.png)

It works with any ClickUp account. Nothing in the code is tied to a specific
company, workspace or user.

## Why this exists

Some people log their time in ClickUp every day, like responsible adults.
This app is not for them.

This app is for eggheads like me, who once went **an entire month** without
logging a single minute, then spent a whole afternoon playing detective with
their own calendar: *"What did I do on the 7th? Did the 7th even happen?"*

So I did what any self-respecting developer does when faced with a personal
flaw: instead of building the habit, I built a tool. At 5 PM every workday it
pops up on my screen, the polite version of a colleague tapping me on the
shoulder and saying *"Log your time."* I type the hours, click a button, and
I'm done.

And if it pops up and you just close it without logging anything? Honestly, I
can't help you. I built a reminder, not a babysitter. 🤷

If you already remember to log your time, close this tab: you don't need it.
If you're reading this because you've just been reminded that timesheets are
due... welcome, you're among friends.

## Requirements

- Java 17 or newer (`java -version`)
- Maven 3.6 or newer, only if you want to build from source (`mvn -v`)
- A desktop session. This is a Swing GUI, so it needs a screen to open on.

## Build

```bash
cd /path/to/clickup-tracker
mvn clean package
```

This produces two jars in `target/`:

| Jar | Use it? |
|---|---|
| `clickup-tracker-1.0.0-jar-with-dependencies.jar` | **Yes.** Self-contained and runs on its own. |
| `clickup-tracker-1.0.0.jar` | No. It doesn't include the JSON library and fails on start. |

## Run

```bash
java -jar target/clickup-tracker-1.0.0-jar-with-dependencies.jar
```

To build and run in one step without packaging:

```bash
mvn compile exec:java
```

## Usage

1. **Get your API token.** In ClickUp, open your avatar → **Settings** →
   **Apps**, then generate or copy your personal API token. It starts with `pk_`.
2. **API Token:** paste the token into the first field.
3. Click **Connect & Load Teams**. The **Workspace** list fills with every
   workspace your token can see. Pick one.
4. Click **Load My Tasks**. The **Task** list fills with the open tasks
   assigned to you in that workspace, shown as `[List name] Task name (task id)`.
5. **Duration:** enter how long you worked. Accepted formats:

   | You type | Logged as |
   |---|---|
   | `1h 30m` | 1 hour 30 minutes |
   | `45m` | 45 minutes |
   | `90` | 90 minutes (a bare number means minutes) |
   | `2h` | 2 hours |
   | `1h30m15s` | 1 hour 30 minutes 15 seconds |

6. **Note** (optional): a description saved on the time entry.
7. Click **Log Time**. The status line at the bottom confirms the entry or
   shows the error ClickUp returned.

### Saved settings

After you connect, the app saves your token and the selected workspace to
`~/.clickup-tracker.properties`, so next time you only need to click
**Connect & Load Teams**. The file is readable only by your user account, but
the token is stored as plain text. Delete the file to sign out:

```bash
rm ~/.clickup-tracker.properties
```

Never share or commit this file.

## Daily reminder with cron (Linux)

You can have the app pop up automatically, for example at the end of every
workday, so you don't forget to log your time.

### 1. Set up the launcher script

cron runs jobs without your desktop environment, so a GUI app started directly
from cron has nowhere to open. `run-tracker.sh` sets the display variables
first and writes output to `reminder.log`:

```bash
#!/usr/bin/env bash
export DISPLAY="${DISPLAY:-:0}"
export XAUTHORITY="${XAUTHORITY:-/run/user/$(id -u)/gdm/Xauthority}"

JAR="/code/clickup-tracker/target/clickup-tracker-1.0.0-jar-with-dependencies.jar"
LOG="/code/clickup-tracker/reminder.log"

echo "[$(date '+%F %T')] launching tracker" >> "$LOG"
/usr/bin/java -jar "$JAR" >> "$LOG" 2>&1
```

If your copy of the project is somewhere else, change `JAR` and `LOG` to your
paths. Check that `/usr/bin/java` is correct with `which java`. Then make the
script executable:

```bash
chmod +x run-tracker.sh
```

**Find your display values.** In a terminal inside your desktop session, run:

```bash
echo $DISPLAY
echo $XAUTHORITY
```

If these differ from the defaults in the script (`:0` and
`/run/user/<uid>/gdm/Xauthority`), put your values in the script. On GNOME
with Wayland, `XAUTHORITY` is often a file like
`/run/user/<uid>/.mutter-Xwaylandauth.XXXXXX`, and its name changes after each
login. In that case, use a pattern:

```bash
export XAUTHORITY=$(ls /run/user/$(id -u)/.mutter-Xwaylandauth.* 2>/dev/null | head -1)
```

Before scheduling it, test the script from a terminal. The app window should
open.

```bash
./run-tracker.sh
```

### 2. Add the cron job

Open your crontab:

```bash
crontab -e
```

Add a line like this. It runs at 5:00 PM, Monday to Friday:

```cron
# ClickUp time-tracker reminder: weekdays at 5:00 PM
0 17 * * 1-5 /path/to/clickup-tracker/run-tracker.sh
```

The five fields are `minute hour day-of-month month day-of-week`. Other
examples:

| Schedule | Line |
|---|---|
| Every weekday at 6:30 PM | `30 18 * * 1-5 /path/to/run-tracker.sh` |
| Every day at 5:00 PM | `0 17 * * * /path/to/run-tracker.sh` |
| Weekdays at 1 PM and 6 PM | `0 13,18 * * 1-5 /path/to/run-tracker.sh` |

cron uses the machine's local time zone. Check your entry with:

```bash
crontab -l
```

### 3. Check that it ran

Each run adds a line to `reminder.log`:

```bash
tail reminder.log
```

```
[2026-12-01 17:00:01] launching tracker
```

Java errors, such as display problems, are written to the same file.

### Remove the schedule

Run `crontab -e` and delete the line, or remove it in one step:

```bash
crontab -l | grep -v run-tracker.sh | crontab -
```

This removes only the tracker line and keeps your other cron jobs. Run
`crontab -l` afterwards to confirm.

### macOS and Windows

cron and `run-tracker.sh` are for Linux. On other systems, schedule the plain
`java -jar .../clickup-tracker-1.0.0-jar-with-dependencies.jar` command
instead:

- **macOS:** a launchd agent in `~/Library/LaunchAgents` with a
  `StartCalendarInterval`. No display setup is needed.
- **Windows:** Task Scheduler → *Create Basic Task* → action *Start a program*
  with `javaw.exe` and the argument `-jar C:\path\to\clickup-tracker-1.0.0-jar-with-dependencies.jar`.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `Connect failed: ClickUp API 401` | The token is wrong or was regenerated. Paste the current token from ClickUp settings. |
| `Loaded 0 task(s)` | You have no open tasks assigned to you in that workspace. Check that you picked the right workspace. |
| `Invalid duration` | Use formats like `1h 30m`, `45m` or `90`. See the table under Usage. |
| `NoClassDefFoundError: org/json/...` | You ran the plain jar. Use `clickup-tracker-1.0.0-jar-with-dependencies.jar`. |
| `UnsupportedClassVersionError` | Your Java is older than 17. Install Java 17 or newer. |
| Cron fires (a line appears in `reminder.log`) but no window opens; the log shows `HeadlessException` or `Can't connect to X11 window server` | `DISPLAY` or `XAUTHORITY` in `run-tracker.sh` is wrong. See *Find your display values* above. |
| Nothing in `reminder.log` at the scheduled time | The cron job didn't run. Check `crontab -l`, check that the script path is correct and executable, and check that the machine was awake. cron doesn't catch up on runs missed while the machine was asleep or off. |

## Limitations

- **Only your open, assigned tasks are listed.** You can't log time on
  unassigned tasks, closed tasks or tasks assigned only to someone else.
- **No backdating.** Each entry is recorded as ending at the moment you click
  **Log Time**. Logging `2h` for yesterday's work records it as the last two
  hours of today. Adjust the entry in ClickUp afterwards if you need to.
- **Up to about 2,100 tasks.** Task loading stops after 21 pages of 100.

## Project structure

```
clickup-tracker/
├── pom.xml                  # Maven build (Java 17, org.json, fat-jar assembly)
├── run-tracker.sh           # Launcher used by cron (sets DISPLAY/XAUTHORITY, logs output)
├── reminder.log             # Created by run-tracker.sh
└── src/main/java/com/clickup/tracker/
    ├── App.java             # Swing window and button handlers
    ├── ClickUpClient.java   # ClickUp API v2 calls: user, teams, tasks, time entries
    ├── Config.java          # Reads and writes ~/.clickup-tracker.properties
    └── DurationParser.java  # Turns "1h 30m" / "45m" / "90" into milliseconds
```

### ClickUp API endpoints used

| Action | Endpoint |
|---|---|
| Identify the user | `GET /api/v2/user` |
| List workspaces | `GET /api/v2/team` |
| List my open tasks | `GET /api/v2/team/{team_id}/task?assignees[]={user_id}&subtasks=true&include_closed=false` |
| Log time | `POST /api/v2/team/{team_id}/time_entries` |

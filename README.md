# ClickUp Time Tracker

A daily reminder that pops up at the end of every workday and nags you to log
your time in ClickUp, then lets you log it right there: pick one of your tasks,
type how long you worked, and click **Fine. Log my time.** The entry shows up
in ClickUp like any other time entry.

<!-- TODO: take a screenshot of the app window and save it as docs/screenshot.png -->
![ClickUp Time Tracker window](docs/img.png)

It works with any ClickUp account. Nothing in the code is tied to a specific
company, workspace or user.

## Why this exists

Some people log their time in ClickUp every day, like responsible adults.
This app is not for them.

This app is for eggheads like me, who once went **an entire month** without
logging a single minute, then spent a whole afternoon playing detective with
their own calendar: *"What did I do on the 7th? Did the 7th even happen?"*

So I did what any self-respecting developer does when faced with a personal
flaw: instead of building the habit, I built a tool. At the end of every workday it
pops up on my screen, the polite version of a colleague tapping me on the
shoulder and saying *"Log your time."* I type the hours, click a button, and
I'm done.

And if it pops up and you just close it without logging anything? Honestly, I
can't help you. I built a reminder, not a babysitter. 🤷

If you already remember to log your time, close this tab: you don't need it.
If you're reading this because you've just been reminded that timesheets are
due... welcome, you're among friends.

## Quick start: set up the daily reminder

The reminder is the main feature: once it's set up, the app pops up on its
own at the end of every workday, and you log your time right there.

You need Linux with a desktop session, cron, and Java 17+ (Maven too, if the
app isn't built yet: the script builds it for you).

From the project folder, in a terminal inside your desktop session, run:

```bash
./setup-cron.sh
```

That's it: the app now opens at **17:00, Monday to Friday**. Other options:

| Command | What it does |
|---|---|
| `./setup-cron.sh 19:08` | Weekdays at 19:08 (24-hour time). My setting: late enough that I'm actually done for the day. |
| `./setup-cron.sh 18:30` | Weekdays at 18:30 |
| `./setup-cron.sh 18:30 daily` | Every day at 18:30 |
| `./setup-cron.sh --status` | Show the current reminder |
| `./setup-cron.sh --remove` | Remove the reminder |

The script:
- checks that Java and cron are installed,
- builds the app with Maven if it isn't built yet,
- replaces any earlier tracker entry instead of adding a second one, and never
  touches your other cron jobs,
- passes the full path to `java`, because cron's `PATH` is very short.

Run it again whenever you want to change the time. If you move the project
folder, run it again from the new location.

How it works, how to check it ran, and other systems: see
[Daily reminder with cron](#daily-reminder-with-cron-linux).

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
3. Click **Let me in**. The **Workspace** list fills with every
   workspace your token can see. Pick one.
4. Click **Show me my tasks**. The **Task** list fills with the open tasks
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
7. Click **Fine. Log my time.** The status line at the bottom confirms the entry or
   shows the error ClickUp returned.

### The "days since" banner

The banner at the top counts the workdays (Monday to Friday) since you last
logged time, and it isn't shy about it:

| Banner | Means |
|---|---|
| Grey, ∞ | You've never logged time with this app. |
| Green, "Already logged today." | You're done. Overachiever. |
| Yellow, 1–2 days | A gentle nudge, with a random line. |
| Red, 3+ days | "This is how the Great Month started." |

The counter only knows about time logged **through this app**. Time you enter
directly in ClickUp doesn't count.

If you try to close the window without logging anything, the app asks once
whether you're sure. Close it again and it lets you go: it's a reminder, not a
babysitter.

### Saved settings

After you connect, the app saves your token and the selected workspace to
`~/.clickup-tracker.properties`, so next time you only need to click
**Let me in**. After each successful log it also saves the date as
`lastLoggedDate`, which the banner uses. The file is readable only by your user
account, but the token is stored as plain text. Delete the file to sign out
(this also resets the banner to ∞):

```bash
rm ~/.clickup-tracker.properties
```

Never share or commit this file.

## Daily reminder with cron (Linux)

Setup is one command: see [Quick start](#quick-start-set-up-the-daily-reminder).
This section explains what happens behind it.

### How it works

cron runs jobs without your desktop environment, so a GUI app started directly
from cron has nowhere to open. The cron job runs `run-tracker.sh`, which:

1. finds the jar and log file next to itself, so the project can live anywhere,
2. sets `DISPLAY` (default `:0`) and finds your `XAUTHORITY` file: GNOME on
   X11 (`/run/user/<uid>/gdm/Xauthority`), GNOME on Wayland
   (`/run/user/<uid>/.mutter-Xwaylandauth.*`), or `~/.Xauthority`,
3. writes a line to `reminder.log` and starts the app.

For example, `./setup-cron.sh 19:08` creates this entry:

```cron
8 19 * * 1-5 JAVA=/usr/lib/jvm/java-17-openjdk-amd64/bin/java /path/to/clickup-tracker/run-tracker.sh # clickup-tracker-reminder
```

The five fields are `minute hour day-of-month month day-of-week`. cron uses
the machine's local time zone. If you prefer to edit the crontab by hand
(`crontab -e`), keep the `# clickup-tracker-reminder` marker at the end so
`setup-cron.sh --status` and `--remove` can find it.

If your display isn't `:0`, check `echo $DISPLAY` in a desktop terminal and
put that value in the cron line before `JAVA=`, e.g. `DISPLAY=:1 JAVA=...`.

### Check that it ran

Each run adds a line to `reminder.log`:

```bash
tail reminder.log
```

```
[2026-12-02 19:08:01] launching tracker
```

Java errors, such as display problems, are written to the same file.

To see it work without waiting, test the launcher directly. The app window
should open:

```bash
./run-tracker.sh
```

### Remove the schedule

```bash
./setup-cron.sh --remove
```

This removes only the tracker entry and keeps your other cron jobs.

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
  **Fine. Log my time.** Logging `2h` for yesterday's work records it as the last two
  hours of today. Adjust the entry in ClickUp afterwards if you need to.
- **Up to about 2,100 tasks.** Task loading stops after 21 pages of 100.

## Project structure

```
clickup-tracker/
├── pom.xml                  # Maven build (Java 17, org.json, fat-jar assembly)
├── setup-cron.sh            # Sets up / removes the daily cron reminder
├── run-tracker.sh           # Launcher used by cron (finds the display, logs output)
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

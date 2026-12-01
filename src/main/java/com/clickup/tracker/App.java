package com.clickup.tracker;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public class App extends JFrame {
    private static final String[] LINES = {
            "Your timesheet called. It misses you.",
            "It's log o'clock. You know what that means.",
            "Future you will thank present you. Probably.",
            "Remember the Great Month of Not Logging? Let's not.",
            "This will take 10 seconds. Your excuses take longer.",
    };
    private static final String NOTE_PLACEHOLDER = "what did you actually do?";

    private final Config config = new Config();
    private final String randomLine = LINES[ThreadLocalRandom.current().nextInt(LINES.length)];

    private final JPasswordField tokenField = new JPasswordField();
    private final JComboBox<TeamItem> teamBox = new JComboBox<>();
    private final JComboBox<ClickUpClient.Task> taskBox = new JComboBox<>();
    private final JTextField durationField = new JTextField();
    private final JTextArea noteArea = new JTextArea(4, 30) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (!getText().isEmpty()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Color.GRAY);
            g2.setFont(getFont().deriveFont(Font.ITALIC));
            Insets in = getInsets();
            g2.drawString(NOTE_PLACEHOLDER, in.left, in.top + g2.getFontMetrics().getAscent());
            g2.dispose();
        }
    };
    private final JLabel status = new JLabel(" ");
    private final JButton connectBtn = new JButton("Let me in");
    private final JButton loadTasksBtn = new JButton("Show me my tasks");
    private final JButton logBtn = new JButton("Fine. Log my time.");

    private final JPanel banner = new JPanel();
    private final JLabel bannerBig = new JLabel();
    private final JLabel bannerSmall = new JLabel();

    private ClickUpClient client;
    private long currentUserId;
    private boolean loggedThisSession = false;
    private boolean nagged = false;

    public App() {
        super("Hey. You. Log your time.");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { onClose(); }
        });
        setSize(620, 620);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(4, 4, 4, 4);
        c.gridx = 0; c.gridy = 0; c.weightx = 0;
        root.add(new JLabel("API Token:"), c);
        c.gridx = 1; c.weightx = 1; c.gridwidth = 2;
        root.add(tokenField, c);

        c.gridx = 0; c.gridy = 1; c.weightx = 0; c.gridwidth = 1;
        root.add(new JLabel("Workspace:"), c);
        c.gridx = 1; c.weightx = 1;
        root.add(teamBox, c);
        c.gridx = 2; c.weightx = 0;
        root.add(connectBtn, c);

        c.gridx = 0; c.gridy = 2;
        root.add(new JLabel("Task:"), c);
        c.gridx = 1; c.weightx = 1;
        root.add(taskBox, c);
        c.gridx = 2; c.weightx = 0;
        root.add(loadTasksBtn, c);

        c.gridx = 0; c.gridy = 3;
        root.add(new JLabel("Duration:"), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1;
        root.add(durationField, c);
        c.gridx = 1; c.gridy = 4; c.gridwidth = 2;
        JLabel hint = new JLabel("Be honest. \"8h of meetings\" fools no one. ('1h 30m', '45m', '90')");
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, 11f));
        hint.setForeground(Color.GRAY);
        root.add(hint, c);

        c.gridx = 0; c.gridy = 5; c.gridwidth = 1; c.weightx = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        root.add(new JLabel("Note:"), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1; c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        noteArea.setLineWrap(true); noteArea.setWrapStyleWord(true);
        noteArea.setMargin(new Insets(4, 6, 4, 6));
        root.add(new JScrollPane(noteArea), c);

        c.gridx = 0; c.gridy = 6; c.gridwidth = 3; c.weighty = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        root.add(logBtn, c);

        c.gridy = 7;
        status.setForeground(new Color(0x2E7D32));
        root.add(status, c);

        banner.setLayout(new BoxLayout(banner, BoxLayout.Y_AXIS));
        banner.setBorder(new EmptyBorder(12, 16, 12, 16));
        bannerBig.setFont(bannerBig.getFont().deriveFont(Font.BOLD, 18f));
        bannerSmall.setFont(bannerSmall.getFont().deriveFont(Font.ITALIC, 13f));
        banner.add(bannerBig);
        banner.add(Box.createVerticalStrut(4));
        banner.add(bannerSmall);
        JPanel bannerWrap = new JPanel(new BorderLayout());
        bannerWrap.setBorder(new EmptyBorder(12, 16, 0, 16));
        bannerWrap.add(banner, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout());
        content.add(bannerWrap, BorderLayout.NORTH);
        content.add(root, BorderLayout.CENTER);
        setContentPane(content);
        refreshBanner();

        tokenField.setText(config.getToken());
        teamBox.setEnabled(false);
        taskBox.setEnabled(false);
        loadTasksBtn.setEnabled(false);
        logBtn.setEnabled(false);

        connectBtn.addActionListener(e -> connect());
        loadTasksBtn.addActionListener(e -> loadTasks());
        logBtn.addActionListener(e -> logTime());
        teamBox.addActionListener(e -> {
            loadTasksBtn.setEnabled(teamBox.getSelectedItem() != null);
        });
    }

    private void setStatus(String msg, boolean error) {
        status.setForeground(error ? new Color(0xC62828) : new Color(0x2E7D32));
        status.setText(msg);
    }

    /** Monday–Friday days strictly after {@code last}, up to and including {@code today}. */
    static int workdaysSince(LocalDate last, LocalDate today) {
        int n = 0;
        for (LocalDate d = last.plusDays(1); !d.isAfter(today); d = d.plusDays(1)) {
            DayOfWeek w = d.getDayOfWeek();
            if (w != DayOfWeek.SATURDAY && w != DayOfWeek.SUNDAY) n++;
        }
        return n;
    }

    private void refreshBanner() {
        Optional<LocalDate> last = config.getLastLoggedDate();
        Color bg, fg;
        String big, small;
        if (last.isEmpty()) {
            bg = new Color(0xDDDDDD); fg = new Color(0x424242);
            big = "Days since you last logged time: ∞";
            small = "First time? Welcome, friend.";
        } else {
            int days = workdaysSince(last.get(), LocalDate.now());
            if (days == 0) {
                bg = new Color(0xE8F5E9); fg = new Color(0x2E7D32);
                big = "Already logged today.";
                small = "Overachiever.";
            } else if (days <= 2) {
                bg = new Color(0xFFF8E1); fg = new Color(0x8D6E00);
                big = "Days since you last logged time: " + days;
                small = randomLine;
            } else {
                bg = new Color(0xFFEBEE); fg = new Color(0xC62828);
                big = days + " days.";
                small = "This is how the Great Month started.";
            }
        }
        banner.setBackground(bg);
        bannerBig.setForeground(fg);
        bannerSmall.setForeground(fg);
        bannerBig.setText(big);
        bannerSmall.setText(small);
    }

    private void onClose() {
        if (loggedThisSession || nagged) System.exit(0);
        nagged = true;
        Object[] options = {"Okay fine, I'll log", "I'll regret this later"};
        int choice = JOptionPane.showOptionDialog(this,
                "Closing without logging? Bold move.", "Wait.",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[0]);
        if (choice == 1) System.exit(0);
    }

    private void connect() {
        String token = new String(tokenField.getPassword()).trim();
        if (token.isEmpty()) { setStatus("No token, no entry. Paste your ClickUp API token.", true); return; }
        setStatus("Connecting...", false);
        connectBtn.setEnabled(false);
        new SwingWorker<Void, Void>() {
            String err;
            JSONArray teams;
            long uid;
            @Override protected Void doInBackground() {
                try {
                    client = new ClickUpClient(token);
                    JSONObject user = client.getUser();
                    uid = user.getLong("id");
                    teams = client.getTeams();
                } catch (Exception ex) { err = ex.getMessage(); }
                return null;
            }
            @Override protected void done() {
                connectBtn.setEnabled(true);
                if (err != null) { setStatus("ClickUp said no. " + err, true); return; }
                currentUserId = uid;
                teamBox.removeAllItems();
                String savedTeam = config.getTeamId();
                int selectIdx = 0;
                for (int i = 0; i < teams.length(); i++) {
                    JSONObject t = teams.getJSONObject(i);
                    TeamItem ti = new TeamItem(t.getString("id"), t.getString("name"));
                    teamBox.addItem(ti);
                    if (ti.id.equals(savedTeam)) selectIdx = i;
                }
                if (teamBox.getItemCount() > 0) teamBox.setSelectedIndex(selectIdx);
                teamBox.setEnabled(true);
                loadTasksBtn.setEnabled(teamBox.getSelectedItem() != null);
                config.save(token, ((TeamItem) teamBox.getSelectedItem()).id);
                setStatus("You're in. Pick a workspace and load your tasks.", false);
            }
        }.execute();
    }

    private void loadTasks() {
        TeamItem team = (TeamItem) teamBox.getSelectedItem();
        if (team == null || client == null) return;
        config.save(new String(tokenField.getPassword()).trim(), team.id);
        setStatus("Loading tasks...", false);
        loadTasksBtn.setEnabled(false);
        new SwingWorker<List<ClickUpClient.Task>, Void>() {
            String err;
            @Override protected List<ClickUpClient.Task> doInBackground() {
                try { return client.getTasksForUser(team.id, currentUserId); }
                catch (Exception ex) { err = ex.getMessage(); return null; }
            }
            @Override protected void done() {
                loadTasksBtn.setEnabled(true);
                if (err != null) { setStatus("Couldn't fetch your tasks. " + err, true); return; }
                try {
                    List<ClickUpClient.Task> tasks = get();
                    taskBox.removeAllItems();
                    for (ClickUpClient.Task t : tasks) taskBox.addItem(t);
                    taskBox.setEnabled(!tasks.isEmpty());
                    logBtn.setEnabled(!tasks.isEmpty());
                    if (tasks.isEmpty()) {
                        setStatus("0 tasks assigned to you. Either you're very efficient or very hidden.", false);
                    } else {
                        setStatus(tasks.size() + " tasks. Pick the one you actually worked on.", false);
                    }
                } catch (Exception ex) { setStatus("Error: " + ex.getMessage(), true); }
            }
        }.execute();
    }

    private void logTime() {
        ClickUpClient.Task task = (ClickUpClient.Task) taskBox.getSelectedItem();
        TeamItem team = (TeamItem) teamBox.getSelectedItem();
        if (task == null || team == null) { setStatus("Pick a task first. Time has to go somewhere.", true); return; }
        String raw = durationField.getText().trim();
        if (raw.isEmpty()) { setStatus("You worked... nothing? Enter a duration like 1h 30m.", true); return; }
        // "0", "0m", "0h 0m": digits present but none of them non-zero.
        boolean allZero = raw.matches(".*\\d.*") && !raw.matches(".*[1-9].*");
        long ms;
        try { ms = DurationParser.parseToMillis(raw); }
        catch (Exception ex) {
            setStatus(allZero ? "Zero minutes? Nice try. Enter how long you actually worked."
                              : "\"" + raw + "\" is not a duration. Try 1h 30m, 45m or 90.", true);
            return;
        }
        if (ms <= 0) { setStatus("Zero minutes? Nice try. Enter how long you actually worked.", true); return; }
        String note = noteArea.getText();
        logBtn.setEnabled(false);
        setStatus("Logging time...", false);
        new SwingWorker<Void, Void>() {
            String err;
            @Override protected Void doInBackground() {
                try { client.logTime(team.id, task.id(), ms, note); }
                catch (Exception ex) { err = ex.getMessage(); }
                return null;
            }
            @Override protected void done() {
                logBtn.setEnabled(true);
                if (err != null) { setStatus("That didn't work, so it's not logged yet. " + err, true); return; }
                loggedThisSession = true;
                config.setLastLoggedDate(LocalDate.now());
                refreshBanner();
                long mins = ms / 60_000;
                setStatus("✔ Logged " + mins + " min on " + task.name() + ". Look at you, adulting.", false);
                durationField.setText("");
                noteArea.setText("");
            }
        }.execute();
    }

    private record TeamItem(String id, String name) {
        @Override public String toString() { return name + " (" + id + ")"; }
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new App().setVisible(true));
    }
}

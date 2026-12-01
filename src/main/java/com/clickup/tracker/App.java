package com.clickup.tracker;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

public class App extends JFrame {
    private final Config config = new Config();

    private final JPasswordField tokenField = new JPasswordField();
    private final JComboBox<TeamItem> teamBox = new JComboBox<>();
    private final JComboBox<ClickUpClient.Task> taskBox = new JComboBox<>();
    private final JTextField durationField = new JTextField();
    private final JTextArea noteArea = new JTextArea(4, 30);
    private final JLabel status = new JLabel(" ");
    private final JButton connectBtn = new JButton("Connect & Load Teams");
    private final JButton loadTasksBtn = new JButton("Load My Tasks");
    private final JButton logBtn = new JButton("Log Time");

    private ClickUpClient client;
    private long currentUserId;

    public App() {
        super("ClickUp Time Tracker");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(620, 520);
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
        JLabel hint = new JLabel("e.g. '1h 30m', '45m', '90' (minutes), '2h 15m'");
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, 11f));
        hint.setForeground(Color.GRAY);
        root.add(hint, c);

        c.gridx = 0; c.gridy = 5; c.gridwidth = 1; c.weightx = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        root.add(new JLabel("Note:"), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1; c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        noteArea.setLineWrap(true); noteArea.setWrapStyleWord(true);
        root.add(new JScrollPane(noteArea), c);

        c.gridx = 0; c.gridy = 6; c.gridwidth = 3; c.weighty = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        root.add(logBtn, c);

        c.gridy = 7;
        status.setForeground(new Color(0x2E7D32));
        root.add(status, c);

        setContentPane(root);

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

    private void connect() {
        String token = new String(tokenField.getPassword()).trim();
        if (token.isEmpty()) { setStatus("Enter an API token", true); return; }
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
                if (err != null) { setStatus("Connect failed: " + err, true); return; }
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
                setStatus("Connected as user " + uid + ". Pick a workspace and load tasks.", false);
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
                if (err != null) { setStatus("Load failed: " + err, true); return; }
                try {
                    List<ClickUpClient.Task> tasks = get();
                    taskBox.removeAllItems();
                    for (ClickUpClient.Task t : tasks) taskBox.addItem(t);
                    taskBox.setEnabled(!tasks.isEmpty());
                    logBtn.setEnabled(!tasks.isEmpty());
                    setStatus("Loaded " + tasks.size() + " task(s).", false);
                } catch (Exception ex) { setStatus("Error: " + ex.getMessage(), true); }
            }
        }.execute();
    }

    private void logTime() {
        ClickUpClient.Task task = (ClickUpClient.Task) taskBox.getSelectedItem();
        TeamItem team = (TeamItem) teamBox.getSelectedItem();
        if (task == null || team == null) { setStatus("Pick a task first", true); return; }
        long ms;
        try { ms = DurationParser.parseToMillis(durationField.getText()); }
        catch (Exception ex) { setStatus(ex.getMessage(), true); return; }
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
                if (err != null) { setStatus("Log failed: " + err, true); return; }
                long mins = ms / 60_000;
                setStatus("Logged " + mins + " min on " + task.name() + ".", false);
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

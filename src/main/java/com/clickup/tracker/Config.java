package com.clickup.tracker;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.Properties;

public class Config {
    private static final Path FILE = Paths.get(System.getProperty("user.home"), ".clickup-tracker.properties");
    private final Properties props = new Properties();

    public Config() {
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) { props.load(in); }
            catch (IOException ignored) {}
        }
    }

    public String getToken()  { return props.getProperty("token", ""); }
    public String getTeamId() { return props.getProperty("teamId", ""); }

    public void save(String token, String teamId) {
        props.setProperty("token", token);
        props.setProperty("teamId", teamId);
        store();
    }

    /** Date of the last successful log through this app; empty if never logged or unreadable. */
    public Optional<LocalDate> getLastLoggedDate() {
        String v = props.getProperty("lastLoggedDate");
        if (v == null || v.isBlank()) return Optional.empty();
        try { return Optional.of(LocalDate.parse(v.trim())); }
        catch (DateTimeParseException e) { return Optional.empty(); }
    }

    public void setLastLoggedDate(LocalDate date) {
        props.setProperty("lastLoggedDate", date.toString());
        store();
    }

    private void store() {
        try (OutputStream out = Files.newOutputStream(FILE)) {
            props.store(out, "ClickUp Tracker");
            try { FILE.toFile().setReadable(false, false); FILE.toFile().setReadable(true, true); } catch (Exception ignored) {}
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

package com.clickup.tracker;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class ClickUpClient {
    private static final String BASE = "https://api.clickup.com/api/v2";
    private final String token;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).build();

    public ClickUpClient(String token) {
        this.token = token;
    }

    private HttpRequest.Builder req(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .header("Authorization", token)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(30));
    }

    private String send(HttpRequest r) throws Exception {
        HttpResponse<String> resp = http.send(r, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("ClickUp API " + resp.statusCode() + ": " + resp.body());
        }
        return resp.body();
    }

    /** Returns the authenticated user's id. */
    public JSONObject getUser() throws Exception {
        String body = send(req("/user").GET().build());
        return new JSONObject(body).getJSONObject("user");
    }

    /** Returns list of teams (workspaces). */
    public JSONArray getTeams() throws Exception {
        String body = send(req("/team").GET().build());
        return new JSONObject(body).getJSONArray("teams");
    }

    /** Fetch tasks assigned to a user in a team. */
    public List<Task> getTasksForUser(String teamId, long userId) throws Exception {
        List<Task> out = new ArrayList<>();
        int page = 0;
        while (true) {
            String path = "/team/" + teamId + "/task?page=" + page
                    + "&assignees[]=" + userId
                    + "&subtasks=true"
                    + "&include_closed=false"
                    + "&order_by=updated";
            String body = send(req(path).GET().build());
            JSONArray tasks = new JSONObject(body).getJSONArray("tasks");
            if (tasks.isEmpty()) break;
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.getJSONObject(i);
                String name = t.getString("name");
                String id = t.getString("id");
                String listName = t.optJSONObject("list") != null
                        ? t.getJSONObject("list").optString("name", "") : "";
                out.add(new Task(id, name, listName));
            }
            if (tasks.length() < 100) break;
            page++;
            if (page > 20) break; // safety
        }
        return out;
    }

    /** Log time on a task. durationMs = milliseconds. */
    public void logTime(String teamId, String taskId, long durationMs, String note) throws Exception {
        JSONObject body = new JSONObject();
        body.put("description", note == null ? "" : note);
        body.put("duration", durationMs);
        body.put("start", System.currentTimeMillis() - durationMs);
        body.put("tid", taskId);
        String path = "/team/" + teamId + "/time_entries";
        HttpRequest r = req(path)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        send(r);
    }

    public record Task(String id, String name, String listName) {
        @Override public String toString() {
            return (listName.isEmpty() ? "" : "[" + listName + "] ") + name + "  (" + id + ")";
        }
    }
}

package com.macronis.zen.bale;

import javax.net.ssl.HttpsURLConnection;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

public class BaleClient {

    private final String token;
    private final String apiBase;
    private final int timeoutMs;
    private final AtomicLong lastUpdateId = new AtomicLong(0);
    private final AtomicLong lastPollTime = new AtomicLong(0);

    public BaleClient(String token, String apiBase, int timeoutSeconds) {
        this.token = token;
        this.apiBase = apiBase.endsWith("/") ? apiBase.substring(0, apiBase.length() - 1) : apiBase;
        this.timeoutMs = timeoutSeconds * 1000;
    }

    public BaleApiResponse sendMessage(String chatId, String text) {
        if (token == null || token.isEmpty()) {
            return BaleApiResponse.error("Bot token is not configured. Set 'bale.token' in config.yml");
        }
        if (chatId == null || chatId.isEmpty()) {
            return BaleApiResponse.error("Chat ID is empty");
        }
        if (text == null) {
            return BaleApiResponse.error("Message text is null");
        }
        if (text.length() > 4096) {
            text = text.substring(0, 4093) + "...";
        }

        String urlStr = apiBase + "/bot" + token + "/sendMessage";
        String body = "chat_id=" + URLEncoder.encode(chatId, StandardCharsets.UTF_8)
                + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8)
                + "&parse_mode=HTML";

        return executeWithRetry(urlStr, body, "sendMessage");
    }

    public String getUpdates(long offset, int timeout) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        try {
            String urlStr = apiBase + "/bot" + token + "/getUpdates"
                    + "?timeout=" + timeout
                    + "&offset=" + offset
                    + "&allowed_updates=" + URLEncoder.encode("[\"message\"]", StandardCharsets.UTF_8);

            URL url = URI.create(urlStr).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout((timeout + 5) * 1000);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code == 200) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    return sb.toString();
                }
            } else {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream() != null ? conn.getErrorStream() : conn.getInputStream(),
                                StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    return "HTTP " + code + ": " + sb;
                }
            }
        } catch (IOException e) {
            return "IO_ERROR: " + e.getMessage();
        }
    }

    private BaleApiResponse executeWithRetry(String urlStr, String body, String operation) {
        int maxAttempts = 4;
        long backoffMs = 1000;
        BaleApiResponse lastResponse = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            lastResponse = executePost(urlStr, body);
            if (lastResponse.isOk()) {
                return lastResponse;
            }

            if (!shouldRetry(lastResponse.getStatusCode())) {
                return lastResponse;
            }

            if (attempt < maxAttempts) {
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return BaleApiResponse.error("Interrupted during retry backoff");
                }
                backoffMs *= 2;
            }
        }
        return lastResponse;
    }

    private boolean shouldRetry(int statusCode) {
        return statusCode == 429 || statusCode == 500 || statusCode == 502
                || statusCode == 503 || statusCode == 504 || statusCode == -1;
    }

    private BaleApiResponse executePost(String urlStr, String body) {
        try {
            URL url = URI.create(urlStr).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            if (conn instanceof HttpsURLConnection) {
                conn.setRequestMethod("POST");
            }
            conn.setDoOutput(true);
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "ZenBaleBridge/1.0");

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String response = readStream(conn.getInputStream());
                return BaleApiResponse.success(code, response);
            } else {
                String error = readStream(conn.getErrorStream() != null ? conn.getErrorStream() : conn.getInputStream());
                return BaleApiResponse.failure(code, parseErrorMessage(code, error, body));
            }
        } catch (IOException e) {
            return BaleApiResponse.error("Network error: " + e.getClass().getSimpleName() + " - " + e.getMessage());
        }
    }

    private String readStream(java.io.InputStream stream) throws IOException {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private String parseErrorMessage(int code, String errorBody, String request) {
        String preview = request.length() > 100 ? request.substring(0, 100) + "..." : request;
        if (code == 401) {
            return "[401 Unauthorized] Invalid bot token. Check 'bale.token' in config.yml";
        } else if (code == 400) {
            if (errorBody.contains("chat not found")) {
                return "[400 Bad Request] Chat/group not found. Check 'bale.group-id' in config.yml";
            } else if (errorBody.contains("message is too long")) {
                return "[400 Bad Request] Message exceeds Bale's maximum length (4096 chars)";
            } else if (errorBody.contains("message text is empty")) {
                return "[400 Bad Request] Message text is empty after formatting";
            }
            return "[400 Bad Request] " + errorBody;
        } else if (code == 403) {
            return "[403 Forbidden] Bot was kicked from the group or lacks permission to send messages";
        } else if (code == 404) {
            return "[404 Not Found] Invalid API endpoint or bot token. Request: " + preview;
        } else if (code == 429) {
            return "[429 Too Many Requests] Rate limited by Bale. Will retry with backoff";
        } else if (code >= 500) {
            return "[" + code + " Server Error] Bale server error. Will retry. Body: " + errorBody;
        }
        return "[" + code + "] " + errorBody;
    }

    public long getLastUpdateId() {
        return lastUpdateId.get();
    }

    public void setLastUpdateId(long id) {
        lastUpdateId.set(id);
    }

    public long getLastPollTime() {
        return lastPollTime.get();
    }

    public void setLastPollTime(long time) {
        lastPollTime.set(time);
    }
}
package com.macronis.zen.bale;

import java.util.List;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BaleUpdate {
    private static final Pattern UPDATE_ID = Pattern.compile("\"update_id\"\\s*:\\s*(\\d+)");
    private static final Pattern MESSAGE_ID = Pattern.compile("\"message_id\"\\s*:\\s*(\\d+)");
    private static final Pattern USER_ID = Pattern.compile("\"from\"\\s*:\\s*\\{[^{}]*?\"id\"\\s*:\\s*(\\d+)");
    private static final Pattern USERNAME = Pattern.compile("\"username\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern FIRST_NAME = Pattern.compile("\"first_name\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern LAST_NAME = Pattern.compile("\"last_name\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern DATE = Pattern.compile("\"date\"\\s*:\\s*(\\d+)");

    public static List<BaleMessage> parse(String json) {
        List<BaleMessage> messages = new ArrayList<>();
        if (json == null || json.isEmpty()) return messages;

        if (!json.contains("\"result\"")) return messages;
        if (!json.contains("\"update_id\"")) return messages;

        String[] updateBlocks = json.split("\"update_id\"");
        for (int i = 1; i < updateBlocks.length; i++) {
            String block = "\"" + updateBlocks[i];
            try {
                BaleMessage msg = parseSingle(block);
                if (msg != null) messages.add(msg);
            } catch (Exception ignored) {
            }
        }
        return messages;
    }

    private static BaleMessage parseSingle(String block) {
        Long updateId = extractLong(block, UPDATE_ID);
        if (updateId == null) return null;

        Long messageId = extractLong(block, MESSAGE_ID);
        Long userId = extractLong(block, USER_ID);
        String username = extractString(block, USERNAME);
        String firstName = extractString(block, FIRST_NAME);
        String lastName = extractString(block, LAST_NAME);
        String text = extractString(block, TEXT);
        Long date = extractLong(block, DATE);

        if (text == null || text.isEmpty()) return null;
        text = unescape(text);

        return new BaleMessage(
                updateId,
                messageId != null ? messageId : 0L,
                userId != null ? userId : 0L,
                username,
                firstName,
                lastName,
                text,
                date != null ? date : 0L
        );
    }

    private static Long extractLong(String block, Pattern pattern) {
        Matcher m = pattern.matcher(block);
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private static String extractString(String block, Pattern pattern) {
        Matcher m = pattern.matcher(block);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t");
    }
}
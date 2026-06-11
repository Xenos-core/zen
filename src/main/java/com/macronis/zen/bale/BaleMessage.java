package com.macronis.zen.bale;

public class BaleMessage {
    private final long updateId;
    private final long messageId;
    private final long userId;
    private final String username;
    private final String firstName;
    private final String lastName;
    private final String text;
    private final long timestamp;

    public BaleMessage(long updateId, long messageId, long userId, String username,
                       String firstName, String lastName, String text, long timestamp) {
        this.updateId = updateId;
        this.messageId = messageId;
        this.userId = userId;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.text = text;
        this.timestamp = timestamp;
    }

    public long getUpdateId() { return updateId; }
    public long getMessageId() { return messageId; }
    public long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getText() { return text; }
    public long getTimestamp() { return timestamp; }

    public String getDisplayName() {
        if (username != null && !username.isEmpty()) return "@" + username;
        StringBuilder sb = new StringBuilder();
        if (firstName != null) sb.append(firstName);
        if (lastName != null) sb.append(" ").append(lastName);
        return sb.toString().trim();
    }
}
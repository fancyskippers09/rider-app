package com.fancyskippers.riderapp.model;

/**
 * Single message bubble displayed in the Riders Bot assistant chat.
 */
public class ChatMessage {
    public final String text;
    public final boolean fromUser;
    public final long timestampMs;
    public final HotspotZone actionZone;

    public ChatMessage(String text, boolean fromUser, long timestampMs, HotspotZone actionZone) {
        this.text = text;
        this.fromUser = fromUser;
        this.timestampMs = timestampMs;
        this.actionZone = actionZone;
    }
}

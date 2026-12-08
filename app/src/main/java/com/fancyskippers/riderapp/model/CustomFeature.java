package com.fancyskippers.riderapp.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * User-configurable future feature or custom tool entry displayed in the sidebar.
 */
public class CustomFeature {
    private final String id;
    private final String title;
    private final String description;
    private final String valueNote;
    private final boolean enabled;

    public CustomFeature(
            String id,
            String title,
            String description,
            String valueNote,
            boolean enabled
    ) {
        this.id = id;
        this.title = title == null ? "" : title.trim();
        this.description = description == null ? "" : description.trim();
        this.valueNote = valueNote == null ? "" : valueNote.trim();
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getValueNote() {
        return valueNote;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("title", title);
        obj.put("description", description);
        obj.put("valueNote", valueNote);
        obj.put("enabled", enabled);
        return obj;
    }

    public static CustomFeature fromJson(JSONObject obj) throws JSONException {
        return new CustomFeature(
                obj.getString("id"),
                obj.getString("title"),
                obj.optString("description", ""),
                obj.optString("valueNote", ""),
                obj.optBoolean("enabled", true)
        );
    }
}

package com.monsef64.materialcord.core.model;

import cc.nnproject.json.JSONObject;

/** A reaction summary attached to a Discord message. */
public class MessageReaction {
    public final String name;
    public final String id;
    public final boolean animated;
    public int count;
    public boolean me;

    public MessageReaction(JSONObject data) {
        count = data.getInt("count", 0);
        me = data.getBoolean("me", false);

        JSONObject emoji = data.getObject("emoji");
        name = emoji.getString("name", "?");
        id = emoji.getString("id", null);
        animated = emoji.getBoolean("animated", false);
    }

    public MessageReaction(String name) {
        this.name = name;
        this.id = null;
        this.animated = false;
        this.count = 1;
        this.me = true;
    }

    /** Discord route representation, e.g. a Unicode emoji or name:id. */
    public String getRouteValue() {
        return id == null ? name : name + ":" + id;
    }

    public String getLabel() {
        return id == null ? name : ":" + name + ":";
    }
}

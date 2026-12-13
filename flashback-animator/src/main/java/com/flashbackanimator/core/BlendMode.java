package com.flashbackanimator.core;

/** ADD layers the offset over the recorded motion; REPLACE ignores the recorded motion of that part. */
public enum BlendMode {
    ADD("add", "Add to recorded motion"),
    REPLACE("replace", "Replace recorded motion");

    private final String id;
    private final String label;

    BlendMode(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String id() { return id; }
    public String label() { return label; }

    public static BlendMode byId(String id) {
        return REPLACE.id.equals(id) ? REPLACE : ADD;
    }
}

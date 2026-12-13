package com.flashbackanimator.core;

/** The animatable player model parts. Overlay parts are children of a base part in the vanilla model. */
public enum BodyPart {
    HEAD("head", "Head", null),
    BODY("body", "Body", null),
    LEFT_ARM("left_arm", "Left Arm", null),
    RIGHT_ARM("right_arm", "Right Arm", null),
    LEFT_LEG("left_leg", "Left Leg", null),
    RIGHT_LEG("right_leg", "Right Leg", null),
    HAT("hat", "Hat", HEAD),
    JACKET("jacket", "Jacket", BODY),
    LEFT_SLEEVE("left_sleeve", "Left Sleeve", LEFT_ARM),
    RIGHT_SLEEVE("right_sleeve", "Right Sleeve", RIGHT_ARM),
    LEFT_PANTS("left_pants", "Left Pants", LEFT_LEG),
    RIGHT_PANTS("right_pants", "Right Pants", RIGHT_LEG);

    private final String id;
    private final String label;
    private final BodyPart parent;

    BodyPart(String id, String label, BodyPart parent) {
        this.id = id;
        this.label = label;
        this.parent = parent;
    }

    public String id() { return id; }
    public String label() { return label; }
    public BodyPart parent() { return parent; }
    public boolean isOverlay() { return parent != null; }

    public static BodyPart byId(String id) {
        for (BodyPart part : values()) {
            if (part.id.equals(id)) return part;
        }
        return null;
    }
}

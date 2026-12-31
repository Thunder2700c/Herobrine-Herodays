package com.incursion.entity.base;

public enum HeroStance {
    FOLLOW(0, "Follow"),
    AGGRESSIVE(1, "Aggressive"),
    HOLD(2, "Hold Position");

    private final int id;
    private final String displayName;

    HeroStance(int id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public int id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public HeroStance next() {
        HeroStance[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static HeroStance byId(int id) {
        for (HeroStance stance : values()) {
            if (stance.id == id) {
                return stance;
            }
        }
        return FOLLOW;
    }
}

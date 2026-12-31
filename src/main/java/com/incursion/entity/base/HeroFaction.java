package com.incursion.entity.base;

public enum HeroFaction {
    EARTH_PRIME(0),
    EARTH_B_RIVAL(1),
    COALITION_ALLY(2);

    private final int id;

    HeroFaction(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static HeroFaction byId(int id) {
        return switch (id) {
            case 1 -> EARTH_B_RIVAL;
            case 2 -> COALITION_ALLY;
            default -> EARTH_PRIME;
        };
    }

    public boolean isAlliedWithPlayer() {
        return this == EARTH_PRIME || this == COALITION_ALLY;
    }
}

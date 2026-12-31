package com.incursion.entity.base;

public enum HeroCombatState {
    ACTIVE(0),
    STAGGERED(1),
    DOWNED(2);

    private final int id;

    HeroCombatState(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static HeroCombatState byId(int id) {
        return switch (id) {
            case 1 -> STAGGERED;
            case 2 -> DOWNED;
            default -> ACTIVE;
        };
    }
}

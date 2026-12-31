package com.incursion.state;

public enum IncursionPhase {
    DORMANT(0),
    INCURSION_ACTIVE(1),
    RECRUITING(2),
    CLASH(3),
    MEGAWAR(4),
    VICTORY(5);

    private final int index;

    IncursionPhase(int index) {
        this.index = index;
    }

    public int index() {
        return index;
    }

    public static IncursionPhase byIndex(int index) {
        for (IncursionPhase phase : values()) {
            if (phase.index == index) {
                return phase;
            }
        }
        return DORMANT;
    }

    public static IncursionPhase byNameOrIndex(String raw) {
        try {
            return byIndex(Integer.parseInt(raw));
        } catch (NumberFormatException ignored) {
        }
        for (IncursionPhase phase : values()) {
            if (phase.name().equalsIgnoreCase(raw)) {
                return phase;
            }
        }
        return null;
    }
}

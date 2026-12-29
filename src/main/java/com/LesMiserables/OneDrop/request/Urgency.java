package com.LesMiserables.OneDrop.request;

/** How soon blood is needed. Each level limits how far ahead the deadline may be. */
public enum Urgency {
    LOW(Integer.MAX_VALUE),
    MEDIUM(7),
    HIGH(3),
    CRITICAL(1);

    private final int maxDaysAhead;

    Urgency(int maxDaysAhead) {
        this.maxDaysAhead = maxDaysAhead;
    }

    public int maxDaysAhead() {
        return maxDaysAhead;
    }
}

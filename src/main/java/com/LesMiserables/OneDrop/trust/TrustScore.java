package com.LesMiserables.OneDrop.trust;

/** A simple reputation from confirmed history only. It is not identity or medical verification. */
public record TrustScore(int score, String level, long donations, long received) {
    private static final int PER_DONATION = 20;
    private static final int PER_RECEIPT = 10;

    public static TrustScore of(long donations, long received) {
        int score = (int) Math.min(100, donations * PER_DONATION + received * PER_RECEIPT);
        String level = score == 0 ? "New" : score < 40 ? "Active" : score < 80 ? "Trusted" : "Highly trusted";
        return new TrustScore(score, level, donations, received);
    }
}

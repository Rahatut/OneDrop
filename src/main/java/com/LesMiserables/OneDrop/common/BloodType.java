package com.LesMiserables.OneDrop.common;

import java.util.Arrays;
import java.util.Optional;

/** The eight ABO/Rh groups and the red cell compatibility rule between them. */
public enum BloodType {
    O_NEG("O-", false, false, false),
    O_POS("O+", false, false, true),
    A_NEG("A-", true, false, false),
    A_POS("A+", true, false, true),
    B_NEG("B-", false, true, false),
    B_POS("B+", false, true, true),
    AB_NEG("AB-", true, true, false),
    AB_POS("AB+", true, true, true);

    private final String label;
    private final boolean a;
    private final boolean b;
    private final boolean rh;

    BloodType(String label, boolean a, boolean b, boolean rh) {
        this.label = label;
        this.a = a;
        this.b = b;
        this.rh = rh;
    }

    public String label() {
        return label;
    }

    public static Optional<BloodType> fromLabel(String label) {
        if (label == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(type -> type.label.equalsIgnoreCase(label.trim()))
                .findFirst();
    }

    /** A donor may not carry an antigen that the recipient lacks. */
    public boolean canDonateTo(BloodType recipient) {
        return (!a || recipient.a) && (!b || recipient.b) && (!rh || recipient.rh);
    }
}

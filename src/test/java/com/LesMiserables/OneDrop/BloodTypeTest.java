package com.LesMiserables.OneDrop;

import com.LesMiserables.OneDrop.common.BloodType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BloodTypeTest {

    private static String donorsFor(BloodType recipient) {
        return Arrays.stream(BloodType.values())
                .filter(donor -> donor.canDonateTo(recipient))
                .map(BloodType::label)
                .collect(Collectors.joining(" "));
    }

    @Test
    void compatibilityMatchesTheRedCellChart() {
        assertEquals("O-", donorsFor(BloodType.O_NEG));
        assertEquals("O- O+", donorsFor(BloodType.O_POS));
        assertEquals("O- A-", donorsFor(BloodType.A_NEG));
        assertEquals("O- O+ A- A+", donorsFor(BloodType.A_POS));
        assertEquals("O- B-", donorsFor(BloodType.B_NEG));
        assertEquals("O- O+ B- B+", donorsFor(BloodType.B_POS));
        assertEquals("O- A- B- AB-", donorsFor(BloodType.AB_NEG));
        assertEquals("O- O+ A- A+ B- B+ AB- AB+", donorsFor(BloodType.AB_POS));
    }
}

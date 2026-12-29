package com.LesMiserables.OneDrop;

import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Phone;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.recipient.Recipient;
import com.LesMiserables.OneDrop.request.Request;
import com.LesMiserables.OneDrop.request.Status;
import com.LesMiserables.OneDrop.request.Urgency;
import com.LesMiserables.OneDrop.user.Role;
import com.LesMiserables.OneDrop.user.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules for requests and donors, without starting Spring or a database. */
class RequestRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 29, 12, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private static User user(String email) {
        return new User(email, "hash", Role.BOTH, email, "01700000000");
    }

    // The database normally assigns ids.
    private static Donor donor(long id, String email, String bloodType, LocalDate lastDonation) {
        Donor donor = new Donor(user(email), bloodType, lastDonation);
        try {
            Field field = Donor.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(donor, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return donor;
    }

    private static Request request(Urgency urgency, LocalDateTime requiredBy) {
        return new Request(new Recipient(user("patient@example.com")), "Patient", BloodType.A_POS, "DMCH", "Dhaka",
                "01700000009", urgency, 23.7, 90.4, requiredBy, NOW);
    }

    private static Request open() {
        return request(Urgency.HIGH, NOW.plusDays(2));
    }

    @Test
    void urgencyLimitsHowFarAheadTheDeadlineMayBe() {
        request(Urgency.CRITICAL, NOW.plusDays(1));
        request(Urgency.HIGH, NOW.plusDays(3));
        request(Urgency.MEDIUM, NOW.plusDays(7));
        request(Urgency.LOW, NOW.plusDays(90));
        assertThrows(ApiException.class, () -> request(Urgency.CRITICAL, NOW.plusDays(2)));
        assertThrows(ApiException.class, () -> request(Urgency.MEDIUM, NOW.plusDays(8)));
        assertThrows(ApiException.class, () -> request(Urgency.LOW, NOW.minusMinutes(1)));
        assertThrows(ApiException.class, () -> open().reschedule(NOW.plusDays(4), NOW));
    }

    @Test
    void donorsWaitMoreThanNinetyDays() {
        Donor recent = donor(1, "d@example.com", "O-", TODAY.minusDays(90));
        assertFalse(recent.isEligibleOn(TODAY));
        assertEquals(TODAY.plusDays(1), recent.nextEligibleDate(TODAY));
        assertTrue(recent.isEligibleOn(TODAY.plusDays(1)));
        assertThrows(ApiException.class, () -> open().accept(recent, NOW));
    }

    @Test
    void onlyASuitableDonorCanAccept() {
        assertThrows(ApiException.class, () -> open().accept(donor(1, "d@example.com", "B+", null), NOW));
        assertThrows(ApiException.class, () -> open().accept(donor(1, "patient@example.com", "O-", null), NOW));
        assertThrows(ApiException.class,
                () -> open().accept(donor(1, "d@example.com", "O-", null), NOW.plusDays(3)));
    }

    @Test
    void matchWithdrawAndDonate() {
        Donor donor = donor(1, "d@example.com", "O-", null);
        Request request = open();
        assertThrows(ApiException.class, () -> request.fulfil(NOW));

        request.accept(donor, NOW);
        assertTrue(request.sharesContacts());
        assertThrows(ApiException.class, () -> request.accept(donor(2, "e@example.com", "O-", null), NOW));
        assertThrows(ApiException.class, () -> request.withdraw(donor(2, "e@example.com", "O-", null)));

        request.withdraw(donor);
        assertEquals(Status.PENDING, request.getStatus());

        request.accept(donor, NOW);
        request.fulfil(NOW);
        assertEquals(Status.FULFILLED, request.getStatus());
        assertEquals(TODAY, donor.getLastDonationDate());
        assertThrows(ApiException.class, request::cancel);
    }

    @Test
    void lateConfirmationIsDatedToTheDayTheBloodWasNeeded() {
        Donor donor = donor(1, "d@example.com", "O-", null);
        Request request = open();
        request.accept(donor, NOW);
        request.fulfil(NOW.plusDays(4));
        assertEquals(TODAY.plusDays(2), donor.getLastDonationDate());
    }

    @Test
    void cancellingKeepsTheDonorButHidesContacts() {
        Donor donor = donor(1, "d@example.com", "O-", null);
        Request request = open();
        request.accept(donor, NOW);
        request.cancel();
        assertEquals(donor, request.getMatchedDonor());
        assertFalse(request.sharesContacts());
        assertFalse(request.isOpenForDonors(NOW));
    }

    @Test
    void phoneNumbersAreStoredInOneFormat() {
        assertEquals("+8801712345678", Phone.normalize("+880 1712-345678"));
        assertThrows(ApiException.class, () -> Phone.normalize("12345"));
        assertThrows(ApiException.class, () -> Phone.normalize("call me"));
    }
}

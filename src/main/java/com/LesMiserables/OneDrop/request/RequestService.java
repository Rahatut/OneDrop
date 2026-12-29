package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Geo;
import com.LesMiserables.OneDrop.common.Phone;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorService;
import com.LesMiserables.OneDrop.recipient.RecipientService;
import com.LesMiserables.OneDrop.request.dto.CreateRequest;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Finds the people and rows involved, and locks them. The rules for changing a request are in
 * {@link Request}. Every method acts for the signed-in user, identified by email.
 */
@Service
@Transactional
public class RequestService {
    private final RequestRepository requests;
    private final RecipientService recipients;
    private final DonorService donors;
    private final Clock clock;

    public RequestService(RequestRepository requests, RecipientService recipients, DonorService donors, Clock clock) {
        this.requests = requests;
        this.recipients = recipients;
        this.donors = donors;
        this.clock = clock;
    }

    // ----- recipient actions -----

    public RequestResponse create(String email, CreateRequest dto) {
        BloodType bloodType = BloodType.fromLabel(dto.bloodType())
                .orElseThrow(() -> ApiException.badRequest("Unknown blood type"));

        Request request = new Request(recipients.getByEmail(email), dto.patientName().trim(), bloodType,
                dto.hospital().trim(), dto.city().trim(), Phone.normalize(dto.contactNumber()), dto.urgency(),
                dto.latitude(), dto.longitude(), dto.requiredBy(), now());
        return RequestResponse.forRecipient(requests.save(request));
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> mine(String email) {
        return requests.findByRecipient_IdOrderByCreatedAtDesc(recipients.getByEmail(email).getId()).stream()
                .map(RequestResponse::forRecipient)
                .toList();
    }

    public RequestResponse reschedule(String email, Long id, LocalDateTime requiredBy) {
        Request request = ownedBy(email, id);
        request.reschedule(requiredBy, now());
        return RequestResponse.forRecipient(request);
    }

    public RequestResponse cancel(String email, Long id) {
        Request request = ownedBy(email, id);
        request.cancel();
        return RequestResponse.forRecipient(request);
    }

    public RequestResponse complete(String email, Long id) {
        Request request = ownedBy(email, id);
        request.fulfil(now());
        return RequestResponse.forRecipient(request);
    }

    public void delete(String email, Long id) {
        Request request = ownedBy(email, id);
        if (request.getStatus() == Status.MATCHED) {
            throw ApiException.badRequest("Cancel this request first, so the donor can see what happened");
        }
        if (request.getStatus() == Status.FULFILLED) {
            throw ApiException.badRequest("Fulfilled requests are part of a donor's history and are kept");
        }
        requests.delete(request);
    }

    // ----- donor actions -----

    /** Open requests this donor's blood can serve, nearest first when a position is given. */
    @Transactional(readOnly = true)
    public List<RequestResponse> available(String email, Double latitude, Double longitude, double radiusKm) {
        boolean byDistance = checkPosition(latitude, longitude, radiusKm);
        Donor donor = donors.getByEmail(email);

        var matches = requests
                .findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status.PENDING, now()).stream()
                .filter(r -> r.canBeServedBy(donor) && !r.isOwnedBy(donor))
                .map(r -> RequestResponse.forBrowsing(r, byDistance && r.getLatitude() != null
                        ? Geo.distanceKm(latitude, longitude, r.getLatitude(), r.getLongitude())
                        : null));

        if (byDistance) {
            matches = matches
                    .filter(r -> r.distanceKm() != null && r.distanceKm() <= radiusKm)
                    .sorted(Comparator.comparing(RequestResponse::distanceKm));
        }
        return matches.toList();
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> upcoming(String email) {
        return forDonor(email, Status.MATCHED);
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> history(String email) {
        return forDonor(email, Status.FULFILLED);
    }

    public RequestResponse accept(String email, Long id) {
        // Lock the donor, then the request: the check below is safe only while both are held.
        Donor donor = donors.lockByEmail(email);
        Request request = locked(id);
        if (requests.existsByMatchedDonor_IdAndStatus(donor.getId(), Status.MATCHED)) {
            throw ApiException.badRequest("Finish or withdraw from your current donation first");
        }
        request.accept(donor, now());
        return RequestResponse.forMatchedDonor(request);
    }

    public void withdraw(String email, Long id) {
        Donor donor = donors.getByEmail(email);
        locked(id).withdraw(donor);
    }

    // ----- helpers -----

    private List<RequestResponse> forDonor(String email, Status status) {
        Long donorId = donors.getByEmail(email).getId();
        return requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donorId, List.of(status)).stream()
                .map(RequestResponse::forMatchedDonor)
                .toList();
    }

    private static boolean checkPosition(Double latitude, Double longitude, double radiusKm) {
        if (latitude == null && longitude == null) {
            return false;
        }
        if (latitude == null || longitude == null
                || !(Math.abs(latitude) <= 90) || !(Math.abs(longitude) <= 180) || !(radiusKm > 0)) {
            throw ApiException.badRequest("Give a valid latitude, longitude and radius");
        }
        return true;
    }

    private Request locked(Long id) {
        return requests.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
    }

    /** Someone else's request is reported as missing, so ids cannot be probed. */
    private Request ownedBy(String email, Long id) {
        Long recipientId = recipients.getByEmail(email).getId();
        Request request = locked(id);
        if (!request.getRecipient().getId().equals(recipientId)) {
            throw ApiException.notFound("Request not found");
        }
        return request;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

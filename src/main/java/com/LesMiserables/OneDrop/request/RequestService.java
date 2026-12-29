package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.common.ApiException;
import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Geo;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorRepository;
import com.LesMiserables.OneDrop.recipient.Recipient;
import com.LesMiserables.OneDrop.recipient.RecipientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** All request rules. Every method acts for the signed-in user, identified by email. */
@Service
@Transactional
public class RequestService {
    private final RequestRepository requests;
    private final RecipientRepository recipients;
    private final DonorRepository donors;

    public RequestService(RequestRepository requests, RecipientRepository recipients, DonorRepository donors) {
        this.requests = requests;
        this.recipients = recipients;
        this.donors = donors;
    }

    // ----- recipient actions -----

    public RequestResponse create(String email, CreateRequest dto) {
        BloodType bloodType = BloodType.fromLabel(dto.bloodType())
                .orElseThrow(() -> ApiException.badRequest("Unknown blood type"));

        Request request = new Request(recipient(email), dto.patientName().trim(), bloodType.label(),
                dto.hospital().trim(), dto.city().trim(), dto.contactNumber().trim(), dto.urgency(),
                dto.latitude(), dto.longitude(), dto.requiredBy());
        return RequestResponse.forRecipient(requests.save(request));
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> mine(String email) {
        return requests.findByRecipient_IdOrderByCreatedAtDesc(recipient(email).getId()).stream()
                .map(RequestResponse::forRecipient)
                .toList();
    }

    public RequestResponse reschedule(String email, Long id, LocalDateTime requiredBy) {
        Request request = ownedByRecipient(email, id);
        request.reschedule(requiredBy);
        return RequestResponse.forRecipient(request);
    }

    public RequestResponse cancel(String email, Long id) {
        Request request = ownedByRecipient(email, id);
        request.cancel();
        return RequestResponse.forRecipient(request);
    }

    public RequestResponse complete(String email, Long id) {
        Request request = ownedByRecipient(email, id);
        request.fulfil();
        return RequestResponse.forRecipient(request);
    }

    public void delete(String email, Long id) {
        Request request = ownedByRecipient(email, id);
        if (request.getStatus() == Status.FULFILLED) {
            throw ApiException.badRequest("Fulfilled requests are part of a donor's history and are kept");
        }
        requests.delete(request);
    }

    // ----- donor actions -----

    /** Open requests this donor's blood can serve, nearest first when a position is given. */
    @Transactional(readOnly = true)
    public List<RequestResponse> available(String email, Double latitude, Double longitude, double radiusKm) {
        Donor donor = donor(email);
        boolean byDistance = latitude != null && longitude != null;

        var matches = requests
                .findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status.PENDING, LocalDateTime.now()).stream()
                .filter(r -> compatible(donor, r))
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
        Donor donor = donors.findByIdForUpdate(donor(email).getId())
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
        Request request = locked(id);

        if (!donor.isEligibleToDonate()) {
            throw ApiException.badRequest("You can donate again from " + donor.nextEligibleDate());
        }
        if (requests.existsByMatchedDonor_IdAndStatus(donor.getId(), Status.MATCHED)) {
            throw ApiException.badRequest("Finish or withdraw from your current donation first");
        }
        if (!compatible(donor, request)) {
            throw ApiException.badRequest("Your blood type is not compatible with this request");
        }
        if (request.getRequiredBy().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("This request has expired");
        }
        if (request.getRecipient().getUser().getId().equals(donor.getUser().getId())) {
            throw ApiException.badRequest("You cannot accept your own request");
        }
        request.accept(donor);
        return RequestResponse.forMatchedDonor(request);
    }

    public void withdraw(String email, Long id) {
        Donor donor = donor(email);
        Request request = locked(id);
        if (request.getMatchedDonor() == null
                || !Objects.equals(request.getMatchedDonor().getId(), donor.getId())) {
            throw ApiException.forbidden("You are not matched to this request");
        }
        request.withdraw();
    }

    // ----- helpers -----

    private List<RequestResponse> forDonor(String email, Status status) {
        return requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donor(email).getId(), List.of(status))
                .stream()
                .map(RequestResponse::forMatchedDonor)
                .toList();
    }

    private static boolean compatible(Donor donor, Request request) {
        var from = BloodType.fromLabel(donor.getBloodType());
        var to = BloodType.fromLabel(request.getBloodType());
        return from.isPresent() && to.isPresent() && from.get().canDonateTo(to.get());
    }

    private Donor donor(String email) {
        return donors.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Donor profile not found"));
    }

    private Recipient recipient(String email) {
        return recipients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Recipient profile not found"));
    }

    private Request locked(Long id) {
        return requests.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
    }

    /** Someone else's request is reported as missing, so ids cannot be probed. */
    private Request ownedByRecipient(String email, Long id) {
        Long recipientId = recipient(email).getId();
        Request request = locked(id);
        if (!request.getRecipient().getId().equals(recipientId)) {
            throw ApiException.notFound("Request not found");
        }
        return request;
    }
}

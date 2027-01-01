package com.LesMiserables.OneDrop.request;

import com.LesMiserables.OneDrop.common.BloodType;
import com.LesMiserables.OneDrop.common.Geo;
import com.LesMiserables.OneDrop.common.Phone;
import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.donor.Donor;
import com.LesMiserables.OneDrop.donor.DonorService;
import com.LesMiserables.OneDrop.organization.Organization;
import com.LesMiserables.OneDrop.organization.StaffService;
import com.LesMiserables.OneDrop.recipient.RecipientService;
import com.LesMiserables.OneDrop.request.dto.CreateRequest;
import com.LesMiserables.OneDrop.request.dto.OrganizationNeed;
import com.LesMiserables.OneDrop.request.dto.RequestResponse;
import com.LesMiserables.OneDrop.trust.TrustScore;
import com.LesMiserables.OneDrop.trust.TrustService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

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
    private final StaffService staff;
    private final TrustService trust;
    private final RequestViews views;
    private final RequestAlerts alerts;
    private final Clock clock;

    public RequestService(RequestRepository requests, RecipientService recipients, DonorService donors,
                          StaffService staff, TrustService trust, RequestViews views, RequestAlerts alerts,
                          Clock clock) {
        this.requests = requests;
        this.recipients = recipients;
        this.donors = donors;
        this.staff = staff;
        this.trust = trust;
        this.views = views;
        this.alerts = alerts;
        this.clock = clock;
    }

    // ----- recipient actions -----

    public RequestResponse create(String email, CreateRequest dto) {
        Request request = new Request(recipients.getByEmail(email), dto.patientName().trim(),
                bloodType(dto.bloodType()), dto.hospital().trim(), dto.city().trim(),
                Phone.normalize(dto.contactNumber()), dto.urgency(), dto.latitude(), dto.longitude(),
                dto.requiredBy(), now());
        return views.forRequester(requests.save(request));
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> mine(String email) {
        return views.forRequester(
                requests.findByRecipient_IdOrderByCreatedAtDesc(recipients.getByEmail(email).getId()));
    }

    public RequestResponse reschedule(String email, Long id, LocalDateTime requiredBy) {
        Request request = ownedBy(email, id);
        request.reschedule(requiredBy, now());
        if (request.getStatus() == Status.MATCHED) {
            alerts.rescheduled(request);
        }
        return views.forRequester(request);
    }

    public RequestResponse cancel(String email, Long id) {
        return cancel(ownedBy(email, id));
    }

    public RequestResponse complete(String email, Long id) {
        return complete(ownedBy(email, id));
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

    // ----- hospital and blood bank staff -----

    /** One request per donor needed, so each can be accepted and confirmed on its own. */
    public List<RequestResponse> createForOrganization(String email, OrganizationNeed dto) {
        Organization organization = staff.getActiveByEmail(email).getOrganization();
        BloodType bloodType = bloodType(dto.bloodType());
        String phone = dto.contactNumber() == null || dto.contactNumber().isBlank()
                ? organization.getPhone() : Phone.normalize(dto.contactNumber());
        String patient = dto.patientName() == null || dto.patientName().isBlank()
                ? "Not specified" : dto.patientName().trim();

        List<Request> created = new ArrayList<>();
        int count = dto.donorsNeeded() == null ? 1 : dto.donorsNeeded();
        for (int i = 0; i < count; i++) {
            created.add(requests.save(new Request(organization, patient, bloodType, phone, dto.urgency(),
                    dto.requiredBy(), now())));
        }
        return views.forRequester(created);
    }

    @Transactional(readOnly = true)
    public List<RequestResponse> organizationRequests(String email) {
        Long organizationId = staff.getActiveByEmail(email).getOrganization().getId();
        return views.forRequester(requests.findByOrganization_IdOrderByCreatedAtDesc(organizationId));
    }

    public RequestResponse cancelForOrganization(String email, Long id) {
        return cancel(ownedByOrganization(email, id));
    }

    public RequestResponse completeForOrganization(String email, Long id) {
        return complete(ownedByOrganization(email, id));
    }

    /** Used when the administrator switches an organization off. */
    public void cancelAllFor(Organization organization) {
        for (Long id : requests.findIdsByOrganization(organization.getId(), List.of(Status.PENDING, Status.MATCHED))) {
            Request request = locked(id);
            if (request.getStatus() == Status.PENDING || request.getStatus() == Status.MATCHED) {
                cancel(request);
            }
        }
    }

    // ----- donor actions -----

    /** Open requests this donor's blood can serve, nearest first when a position is given. */
    @Transactional(readOnly = true)
    public List<RequestResponse> available(String email, Double latitude, Double longitude, double radiusKm) {
        boolean byDistance = checkPosition(latitude, longitude, radiusKm);
        Donor donor = donors.getByEmail(email);
        Function<Long, TrustScore> scores = trust.scores();

        var matches = requests
                .findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status.PENDING, now()).stream()
                .filter(r -> r.getOrganization() == null || r.getOrganization().isActive())
                .filter(r -> r.canBeServedBy(donor) && !r.isOwnedBy(donor))
                .map(r -> views.forBrowsing(r, byDistance && r.getLatitude() != null
                        ? Geo.distanceKm(latitude, longitude, r.getLatitude(), r.getLongitude())
                        : null, scores));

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
        if (request.getOrganization() != null && !request.getOrganization().isActive()) {
            throw ApiException.badRequest("This request is no longer open");
        }
        request.accept(donor, now());
        alerts.accepted(request);
        return views.forMatchedDonor(request);
    }

    public void withdraw(String email, Long id) {
        Donor donor = donors.getByEmail(email);
        Request request = locked(id);
        request.withdraw(donor);
        alerts.withdrawn(request, donor.getUser().getFullName());
    }

    // ----- helpers -----

    private RequestResponse cancel(Request request) {
        boolean matched = request.getStatus() == Status.MATCHED;
        request.cancel();
        if (matched) {
            alerts.cancelled(request);
        }
        return views.forRequester(request);
    }

    private RequestResponse complete(Request request) {
        request.fulfil(now());
        alerts.donationConfirmed(request);
        return views.forRequester(request);
    }

    private List<RequestResponse> forDonor(String email, Status status) {
        Long donorId = donors.getByEmail(email).getId();
        return views.forMatchedDonor(
                requests.findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(donorId, List.of(status)));
    }

    private static BloodType bloodType(String label) {
        return BloodType.fromLabel(label).orElseThrow(() -> ApiException.badRequest("Unknown blood type"));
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
        if (request.getRecipient() == null || !request.getRecipient().getId().equals(recipientId)) {
            throw ApiException.notFound("Request not found");
        }
        return request;
    }

    private Request ownedByOrganization(String email, Long id) {
        Long organizationId = staff.getActiveByEmail(email).getOrganization().getId();
        Request request = locked(id);
        if (request.getOrganization() == null || !request.getOrganization().getId().equals(organizationId)) {
            throw ApiException.notFound("Request not found");
        }
        return request;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

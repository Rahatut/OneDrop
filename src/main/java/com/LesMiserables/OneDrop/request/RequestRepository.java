package com.LesMiserables.OneDrop.request;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RequestRepository extends JpaRepository<Request, Long> {

    // The entity graphs load names and phone numbers in the same query as the requests.

    @EntityGraph(attributePaths = {"recipient.user", "organization", "matchedDonor.user"})
    List<Request> findByRecipient_IdOrderByCreatedAtDesc(Long recipientId);

    @EntityGraph(attributePaths = {"recipient.user", "organization", "matchedDonor.user"})
    List<Request> findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status status, LocalDateTime time);

    @EntityGraph(attributePaths = {"recipient.user", "organization", "matchedDonor.user"})
    List<Request> findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(Long donorId, Collection<Status> statuses);

    @EntityGraph(attributePaths = {"recipient.user", "organization", "matchedDonor.user"})
    List<Request> findByRecipient_IdAndMatchedDonorIsNotNullOrderByRequiredByDesc(Long recipientId);

    boolean existsByMatchedDonor_IdAndStatus(Long donorId, Status status);

    @Query("select r.matchedDonor.id from Request r where r.status = :status")
    Set<Long> findDonorIdsByStatus(@Param("status") Status status);

    /** Locks the row so that changes to one request happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Request r where r.id = :id")
    Optional<Request> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"recipient.user", "organization", "matchedDonor.user"})
    List<Request> findByOrganization_IdOrderByCreatedAtDesc(Long organizationId);

    /** Open requests whose needed day is over, locked so nobody changes them meanwhile. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Request r where r.status in :statuses and r.requiredBy < :now")
    List<Request> lockOverdue(@Param("statuses") Collection<Status> statuses, @Param("now") LocalDateTime now);

    // Only ids, so that each row is first loaded under its lock.
    @Query("select r.id from Request r where r.organization.id = :organizationId and r.status in :statuses")
    List<Long> findIdsByOrganization(@Param("organizationId") Long organizationId,
                                     @Param("statuses") Collection<Status> statuses);

    // [user id, number of requests], used for trust scores.

    @Query("select r.matchedDonor.user.id, count(r) from Request r where r.status = :status group by r.matchedDonor.user.id")
    List<Object[]> countByDonorUser(@Param("status") Status status);

    @Query("select r.recipient.user.id, count(r) from Request r where r.status = :status group by r.recipient.user.id")
    List<Object[]> countByRecipientUser(@Param("status") Status status);
}

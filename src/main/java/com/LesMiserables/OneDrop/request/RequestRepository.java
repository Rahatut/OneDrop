package com.LesMiserables.OneDrop.request;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RequestRepository extends JpaRepository<Request, Long> {

    // The entity graphs load names and phone numbers in the same query as the requests.

    @EntityGraph(attributePaths = {"recipient.user", "matchedDonor.user"})
    List<Request> findByRecipient_IdOrderByCreatedAtDesc(Long recipientId);

    @EntityGraph(attributePaths = {"recipient.user", "matchedDonor.user"})
    List<Request> findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status status, LocalDateTime time);

    @EntityGraph(attributePaths = {"recipient.user", "matchedDonor.user"})
    List<Request> findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(Long donorId, Collection<Status> statuses);

    @EntityGraph(attributePaths = {"recipient.user", "matchedDonor.user"})
    List<Request> findByRecipient_IdAndMatchedDonorIsNotNullOrderByRequiredByDesc(Long recipientId);

    boolean existsByMatchedDonor_IdAndStatus(Long donorId, Status status);

    @Query("select r.matchedDonor.id from Request r where r.status = :status")
    Set<Long> findDonorIdsByStatus(@Param("status") Status status);

    /** Locks the row so that changes to one request happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Request r where r.id = :id")
    Optional<Request> findByIdForUpdate(@Param("id") Long id);

    // A single conditional update, so it cannot overwrite a change made at the same moment.
    @Modifying
    @Query("update Request r set r.status = :to where r.status = :from and r.requiredBy < :cutoff")
    int moveOverdue(@Param("from") Status from, @Param("to") Status to, @Param("cutoff") LocalDateTime cutoff);
}

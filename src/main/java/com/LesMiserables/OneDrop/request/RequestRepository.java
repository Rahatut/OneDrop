package com.LesMiserables.OneDrop.request;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RequestRepository extends JpaRepository<Request, Long> {
    List<Request> findByRecipient_IdOrderByCreatedAtDesc(Long recipientId);

    List<Request> findByStatusAndRequiredByAfterOrderByRequiredByAsc(Status status, LocalDateTime time);

    List<Request> findByMatchedDonor_IdAndStatusInOrderByRequiredByDesc(Long donorId, Collection<Status> statuses);

    List<Request> findByRecipient_IdAndStatusInOrderByRequiredByDesc(Long recipientId, Collection<Status> statuses);

    boolean existsByMatchedDonor_IdAndStatus(Long donorId, Status status);

    List<Request> findByStatusInAndRequiredByBefore(Collection<Status> statuses, LocalDateTime time);

    /** Locks the row so two donors cannot accept the same request. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Request r where r.id = :id")
    Optional<Request> findByIdForUpdate(@Param("id") Long id);
}

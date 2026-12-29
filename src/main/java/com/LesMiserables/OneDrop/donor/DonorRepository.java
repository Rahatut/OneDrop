package com.LesMiserables.OneDrop.donor;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DonorRepository extends JpaRepository<Donor, Long> {
    Optional<Donor> findByUser_EmailIgnoreCase(String email);

    @Override
    @EntityGraph(attributePaths = "user")
    List<Donor> findAll();

    // Only the id, so that the locked read below is the first time the row is loaded.
    @Query("select d.id from Donor d where lower(d.user.email) = lower(:email)")
    Optional<Long> findIdByEmail(@Param("email") String email);

    /** Locks the donor row so one donor cannot accept two requests at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Donor d where d.id = :id")
    Optional<Donor> findByIdForUpdate(@Param("id") Long id);
}

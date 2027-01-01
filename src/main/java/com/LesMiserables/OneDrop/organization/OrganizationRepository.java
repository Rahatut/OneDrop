package com.LesMiserables.OneDrop.organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    Optional<Organization> findByJoinCodeIgnoreCase(String joinCode);

    List<Organization> findByActiveTrueOrderByNameAsc();

    List<Organization> findAllByOrderByNameAsc();
}

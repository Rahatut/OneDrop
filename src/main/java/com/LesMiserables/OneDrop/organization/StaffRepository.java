package com.LesMiserables.OneDrop.organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StaffRepository extends JpaRepository<Staff, Long> {
    Optional<Staff> findByUser_EmailIgnoreCase(String email);

    List<Staff> findByOrganization_Id(Long organizationId);
}

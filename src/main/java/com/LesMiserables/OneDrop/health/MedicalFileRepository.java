package com.LesMiserables.OneDrop.health;

import com.LesMiserables.OneDrop.health.dto.MedicalFileInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicalFileRepository extends JpaRepository<MedicalFile, Long> {

    // Lists names and sizes without loading the file contents.
    @Query("""
            select new com.LesMiserables.OneDrop.health.dto.MedicalFileInfo(
                f.id, f.filename, f.contentType, f.byteSize, f.uploadedAt)
            from MedicalFile f where f.user.id = :userId order by f.id desc""")
    List<MedicalFileInfo> listFor(@Param("userId") Long userId);

    long countByUser_Id(Long userId);

    Optional<MedicalFile> findByIdAndUser_Id(Long id, Long userId);
}

package com.LesMiserables.OneDrop.health;

import com.LesMiserables.OneDrop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** An uploaded report. Kept in the database, because Render's disk is wiped on every deploy. */
@Entity
@Table(name = "medical_files")
public class MedicalFile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String filename;

    @Column(nullable = false)
    private String contentType;

    private long byteSize;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] data;

    protected MedicalFile() {
    }

    public MedicalFile(User user, String filename, String contentType, byte[] data, LocalDateTime uploadedAt) {
        this.user = user;
        this.filename = filename;
        this.contentType = contentType;
        this.data = data;
        this.byteSize = data.length;
        this.uploadedAt = uploadedAt;
    }

    public String getFilename() {
        return filename;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }
}

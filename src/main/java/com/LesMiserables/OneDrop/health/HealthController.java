package com.LesMiserables.OneDrop.health;

import com.LesMiserables.OneDrop.health.dto.HealthProfileData;
import com.LesMiserables.OneDrop.health.dto.MedicalFileInfo;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The signed-in user's own medical data. There is no way to ask for someone else's. */
@RestController
@RequestMapping("/api/health-profile")
public class HealthController {
    private final HealthService service;

    public HealthController(HealthService service) {
        this.service = service;
    }

    @GetMapping
    public HealthProfileData get(Authentication auth) {
        return service.get(auth.getName());
    }

    @PutMapping
    public HealthProfileData save(Authentication auth, @Valid @RequestBody HealthProfileData data) {
        return service.save(auth.getName(), data);
    }

    @GetMapping("/files")
    public List<MedicalFileInfo> files(Authentication auth) {
        return service.files(auth.getName());
    }

    @PostMapping("/files")
    public List<MedicalFileInfo> upload(Authentication auth, @RequestParam("file") MultipartFile file)
            throws IOException {
        return service.upload(auth.getName(), file.getOriginalFilename(), file.getBytes());
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> download(Authentication auth, @PathVariable Long id) {
        MedicalFile file = service.file(auth.getName(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.getFilename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .cacheControl(CacheControl.noStore())
                .body(file.getData());
    }

    @DeleteMapping("/files/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        service.delete(auth.getName(), id);
    }
}

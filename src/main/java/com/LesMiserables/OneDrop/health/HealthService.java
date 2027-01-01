package com.LesMiserables.OneDrop.health;

import com.LesMiserables.OneDrop.common.error.ApiException;
import com.LesMiserables.OneDrop.health.dto.HealthProfileData;
import com.LesMiserables.OneDrop.health.dto.HealthSummary;
import com.LesMiserables.OneDrop.health.dto.MedicalFileInfo;
import com.LesMiserables.OneDrop.user.User;
import com.LesMiserables.OneDrop.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Medical details and reports. Apart from {@link #summary}, everything is for the owner only. */
@Service
@Transactional
public class HealthService {
    private static final HealthProfileData EMPTY =
            new HealthProfileData(null, null, null, null, null, null, null, null);

    private final HealthProfileRepository profiles;
    private final MedicalFileRepository files;
    private final UserRepository users;
    private final Clock clock;

    public HealthService(HealthProfileRepository profiles, MedicalFileRepository files, UserRepository users,
                         Clock clock) {
        this.profiles = profiles;
        this.files = files;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public HealthProfileData get(String email) {
        return profiles.findByUser_Id(user(email).getId()).map(HealthProfile::data).orElse(EMPTY);
    }

    public HealthProfileData save(String email, HealthProfileData data) {
        LocalDate today = LocalDate.now(clock);
        if (data.dateOfBirth() != null && !data.dateOfBirth().isBefore(today)) {
            throw ApiException.badRequest("The date of birth must be in the past");
        }
        if (data.lastCheckup() != null && data.lastCheckup().isAfter(today)) {
            throw ApiException.badRequest("The last check-up cannot be in the future");
        }
        User user = user(email);
        HealthProfile profile = profiles.findByUser_Id(user.getId()).orElseGet(() -> new HealthProfile(user));
        profile.update(data);
        return profiles.save(profile).data();
    }

    @Transactional(readOnly = true)
    public HealthSummary summary(Long userId) {
        return profiles.findByUser_Id(userId)
                .map(p -> HealthSummary.of(p.data(), LocalDate.now(clock)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<MedicalFileInfo> files(String email) {
        return files.listFor(user(email).getId());
    }

    public List<MedicalFileInfo> upload(String email, String filename, byte[] data) {
        User user = user(email);
        if (data.length > FileRules.MAX_BYTES) {
            throw ApiException.badRequest("That file is larger than 5 MB");
        }
        String type = FileRules.detectType(data)
                .orElseThrow(() -> ApiException.badRequest("Upload a PDF, JPG or PNG file"));
        if (files.countByUser_Id(user.getId()) >= FileRules.MAX_FILES) {
            throw ApiException.badRequest("You can keep " + FileRules.MAX_FILES + " files. Delete one first.");
        }
        files.save(new MedicalFile(user, FileRules.safeName(filename), type, data, LocalDateTime.now(clock)));
        return files.listFor(user.getId());
    }

    @Transactional(readOnly = true)
    public MedicalFile file(String email, Long id) {
        return files.findByIdAndUser_Id(id, user(email).getId())
                .orElseThrow(() -> ApiException.notFound("File not found"));
    }

    public void delete(String email, Long id) {
        files.delete(file(email, id));
    }

    private User user(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Account not found"));
    }
}

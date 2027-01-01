package com.LesMiserables.OneDrop.organization;

import com.LesMiserables.OneDrop.common.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StaffService {
    private final StaffRepository staff;

    public StaffService(StaffRepository staff) {
        this.staff = staff;
    }

    /** The signed-in staff member. Fails once they are removed or their organization is switched off. */
    public Staff getActiveByEmail(String email) {
        Staff member = staff.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.forbidden("You are no longer listed as staff. Ask the administrator."));
        if (!member.getOrganization().isActive()) {
            throw ApiException.forbidden("This organization is switched off. Ask the administrator.");
        }
        return member;
    }
}

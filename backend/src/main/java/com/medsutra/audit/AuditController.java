package com.medsutra.audit;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/audit-logs")
@PreAuthorize("hasRole('HOSPITAL_ADMIN')")
public class AuditController {
    private final AuditLogRepository logs;
    private final AuthUtil auth;

    public AuditController(AuditLogRepository logs, AuthUtil auth) {
        this.logs = logs;
        this.auth = auth;
    }

    @GetMapping
    public List<AuditLog> all(Authentication x) {
        return logs.findByHospitalIdOrderByCreatedAtDesc(auth.hospitalId(x));
    }
}

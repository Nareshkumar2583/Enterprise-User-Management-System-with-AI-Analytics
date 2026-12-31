package com.example.enterprise_ai_backend.event;

import com.example.enterprise_ai_backend.model.AuditLog;
import com.example.enterprise_ai_backend.repository.AuditRepository;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Asynchronously records audit trail entries for user management events.
 */
@Component
public class UserAuditEventListener {

    private final AuditRepository auditRepository;

    public UserAuditEventListener(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Async
    @EventListener
    public void handleUserManagementEvent(UserManagementEvent event) {
        AuditLog log = new AuditLog(
                event.getActorEmail(),
                event.getTargetUserId(),
                event.getAction(),
                event.getDetails(),
                Instant.now().toString()
        );
        auditRepository.save(log);
    }
}

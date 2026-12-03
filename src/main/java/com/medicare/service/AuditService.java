package com.medicare.service;

import com.medicare.entity.AuditLog;
import com.medicare.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes important actions to the audit_logs table. */
@Service
public class AuditService {
    private final AuditLogRepository repo;
    private final CurrentUserService currentUser;

    public AuditService(AuditLogRepository repo, CurrentUserService currentUser) {
        this.repo = repo;
        this.currentUser = currentUser;
    }

    @Transactional
    public void log(String action, String entityName, Long entityId, String details) {
        AuditLog log = new AuditLog();
        log.setAction(action);
        log.setEntityName(entityName);
        log.setEntityId(entityId);
        log.setDetails(details != null && details.length() > 490 ? details.substring(0, 490) : details);
        log.setActor(currentUser.actorName());
        repo.save(log);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<AuditLog> page(org.springframework.data.domain.Pageable pageable) {
        return repo.findAllByOrderByCreatedAtDesc(pageable);
    }

}

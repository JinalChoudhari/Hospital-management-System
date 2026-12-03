package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    long countByRecipientIdAndReadFalse(Long recipientId);
    List<Notification> findTop6ByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);
    Page<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDesc(Long recipientId, Pageable pageable);
    boolean existsByRecipientIdAndMessageAndReadFalse(Long recipientId, String message);

    @Modifying
    @Query("update Notification n set n.read = true where n.recipient.id = :uid and n.read = false")
    int markAllRead(@Param("uid") Long uid);
}

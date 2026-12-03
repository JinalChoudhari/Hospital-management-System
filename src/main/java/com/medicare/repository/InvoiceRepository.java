package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);

    List<Invoice> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    Optional<Invoice> findFirstByPatientIdAndStatusOrderByCreatedAtDesc(Long patientId, PaymentStatus status);
    List<Invoice> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
    List<Invoice> findByStatusInOrderByCreatedAtDesc(Collection<PaymentStatus> statuses, Pageable pageable);
    List<Invoice> findByStatusIn(Collection<PaymentStatus> statuses);
    long countByStatusIn(Collection<PaymentStatus> statuses);

    @Query("select i from Invoice i where (:status is null or i.status = :status) and " +
           "(lower(i.invoiceNumber) like lower(concat('%', :q, '%')) or lower(i.patient.fullName) like lower(concat('%', :q, '%')) " +
           "or lower(i.patient.patientCode) like lower(concat('%', :q, '%')))")
    Page<Invoice> search(@Param("q") String q, @Param("status") PaymentStatus status, Pageable pageable);
}

package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface LabRequestRepository extends JpaRepository<LabRequest, Long> {
    List<LabRequest> findByStatusInOrderByRequestedAtAsc(Collection<LabStatus> statuses);
    List<LabRequest> findByStatusOrderByRequestedAtDesc(LabStatus status);
    List<LabRequest> findByPatientIdOrderByRequestedAtDesc(Long patientId);
    List<LabRequest> findByDoctorIdOrderByRequestedAtDesc(Long doctorId);
    List<LabRequest> findByConsultationId(Long consultationId);
    List<LabRequest> findByRequestedAtBetween(LocalDateTime from, LocalDateTime to);
    long countByStatus(LabStatus status);
    long countByDoctorIdAndStatus(Long doctorId, LabStatus status);

    @Query("select r from LabRequest r left join r.result res where r.doctor.id = :doctorId and r.status = com.medicare.enums.LabStatus.COMPLETED " +
           "and (res is null or res.reviewedAt is null) order by r.requestedAt desc")
    List<LabRequest> pendingReview(@Param("doctorId") Long doctorId);
}

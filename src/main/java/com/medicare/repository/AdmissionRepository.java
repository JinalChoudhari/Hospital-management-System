package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface AdmissionRepository extends JpaRepository<Admission, Long> {
    List<Admission> findByStatusOrderByAdmittedAtDesc(AdmissionStatus status);
    List<Admission> findByPatientIdOrderByAdmittedAtDesc(Long patientId);
    List<Admission> findByDoctorIdAndStatus(Long doctorId, AdmissionStatus status);
    Optional<Admission> findByBedIdAndStatus(Long bedId, AdmissionStatus status);
    boolean existsByPatientIdAndStatus(Long patientId, AdmissionStatus status);
    long countByStatus(AdmissionStatus status);
    List<Admission> findByAdmittedAtBetween(LocalDateTime from, LocalDateTime to);
    List<Admission> findByDischargedAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("select a from Admission a where (:status is null or a.status = :status) order by a.admittedAt desc")
    Page<Admission> filter(@Param("status") AdmissionStatus status, Pageable pageable);
}

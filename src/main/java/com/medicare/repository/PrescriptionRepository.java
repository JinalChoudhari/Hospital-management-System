package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {
    List<Prescription> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    List<Prescription> findByConsultationId(Long consultationId);
    List<Prescription> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

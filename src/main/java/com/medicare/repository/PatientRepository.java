package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    Optional<Patient> findByUser(User user);
    Optional<Patient> findByPatientCode(String code);
    long countByRegisteredAtBetween(LocalDateTime from, LocalDateTime to);
    List<Patient> findTop6ByOrderByRegisteredAtDesc();
    List<Patient> findByRegisteredAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("select p from Patient p where " +
           "(lower(p.fullName) like lower(concat('%', :q, '%')) or lower(p.patientCode) like lower(concat('%', :q, '%')) " +
           "or p.phone like concat('%', :q, '%') or lower(p.email) like lower(concat('%', :q, '%'))) " +
           "and (:active is null or p.active = :active)")
    Page<Patient> search(@Param("q") String q, @Param("active") Boolean active, Pageable pageable);

    @Query("select p from Patient p where " +
           "(lower(p.fullName) like lower(concat('%', :q, '%')) or lower(p.patientCode) like lower(concat('%', :q, '%')) " +
           "or p.phone like concat('%', :q, '%')) " +
           "and exists (select a.id from Appointment a where a.patient = p and a.doctor.id = :doctorId)")
    Page<Patient> searchForDoctor(@Param("q") String q, @Param("doctorId") Long doctorId, Pageable pageable);

    @Query("select p from Patient p where p.active = true and (lower(p.fullName) like lower(concat('%', :q, '%')) " +
           "or lower(p.patientCode) like lower(concat('%', :q, '%')) or p.phone like concat('%', :q, '%'))")
    List<Patient> quickSearch(@Param("q") String q, Pageable pageable);
}

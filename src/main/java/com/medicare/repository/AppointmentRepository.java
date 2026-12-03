package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusIn(Long doctorId, LocalDate date, Collection<AppointmentStatus> statuses);
    List<Appointment> findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(Long patientId);
    List<Appointment> findByAppointmentDateOrderByAppointmentTimeAsc(LocalDate date);
    List<Appointment> findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(Long doctorId, LocalDate date);
    List<Appointment> findByDoctorIdAndAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(
            Long doctorId, LocalDate date, Collection<AppointmentStatus> statuses);
    List<Appointment> findByDoctorIdAndStatusOrderByAppointmentDateDescAppointmentTimeDesc(Long doctorId, AppointmentStatus status, Pageable pageable);
    List<Appointment> findByPatientIdAndAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(
            Long patientId, LocalDate date, Collection<AppointmentStatus> statuses);
    List<Appointment> findByAppointmentDateBetweenAndStatusAndReminderSentFalse(LocalDate from, LocalDate to, AppointmentStatus status);
    List<Appointment> findByAppointmentDateBetween(LocalDate from, LocalDate to);
    List<Appointment> findByAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(
            LocalDate date, Collection<AppointmentStatus> statuses, Pageable pageable);

    long countByAppointmentDate(LocalDate date);
    long countByAppointmentDateAndStatus(LocalDate date, AppointmentStatus status);
    long countByAppointmentDateGreaterThanEqualAndStatusIn(LocalDate date, Collection<AppointmentStatus> statuses);
    long countByStatus(AppointmentStatus status);
    long countByDoctorIdAndStatus(Long doctorId, AppointmentStatus status);
    long countByDoctorId(Long doctorId);
    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);

    @Query("select a from Appointment a where a.appointmentDate between :from and :to " +
           "and (:doctorId is null or a.doctor.id = :doctorId) " +
           "and (:deptId is null or a.department.id = :deptId) " +
           "and (:patientId is null or a.patient.id = :patientId) " +
           "order by a.appointmentDate, a.appointmentTime")
    List<Appointment> findForCalendar(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                      @Param("doctorId") Long doctorId, @Param("deptId") Long deptId,
                                      @Param("patientId") Long patientId);
}

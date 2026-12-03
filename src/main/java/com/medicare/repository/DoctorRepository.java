package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    Optional<Doctor> findByUser(User user);
    List<Doctor> findByActiveTrueOrderByIdAsc();
    List<Doctor> findByDepartmentIdAndActiveTrue(Long departmentId);
    long countByActiveTrue();
    long countByDepartmentId(Long departmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);

    @Query("select d from Doctor d where (:deptId is null or d.department.id = :deptId) and " +
           "(lower(d.user.fullName) like lower(concat('%', :q, '%')) or lower(d.specialization) like lower(concat('%', :q, '%')))")
    Page<Doctor> search(@Param("q") String q, @Param("deptId") Long deptId, Pageable pageable);
}

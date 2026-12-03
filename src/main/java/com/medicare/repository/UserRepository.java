package com.medicare.repository;

import com.medicare.entity.*;
import com.medicare.enums.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByRoleAndStatus(Role role, AccountStatus status);

    @Query("select u from User u where (:role is null or u.role = :role) and " +
           "(lower(u.fullName) like lower(concat('%', :q, '%')) or lower(u.email) like lower(concat('%', :q, '%')))")
    Page<User> search(@Param("q") String q, @Param("role") Role role, Pageable pageable);
}

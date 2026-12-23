package com.campusbus.admin;

import com.campusbus.common.entity.User;
import com.campusbus.common.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AdminUserRepository extends JpaRepository<User, Long> {

    boolean existsByLoginIdIgnoreCase(String loginId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByAssignedStopId(Long stopId);

    @Query("""
            SELECT u FROM User u
            LEFT JOIN FETCH u.assignedRoute
            LEFT JOIN FETCH u.assignedStop
            WHERE u.id = :id
            """)
    Optional<User> findByIdWithRouteAndStop(@Param("id") Long id);

    @Query("""
            SELECT u FROM User u
            LEFT JOIN FETCH u.assignedRoute
            LEFT JOIN FETCH u.assignedStop
            WHERE u.role = :role
            ORDER BY u.loginId ASC
            """)
    List<User> findAllByRoleWithRouteAndStop(@Param("role") UserRole role);
}
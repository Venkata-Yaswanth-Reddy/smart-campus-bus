package com.campusbus.boarding;

import com.campusbus.common.entity.User;
import com.campusbus.common.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BoardingUserRepository extends JpaRepository<User, Long> {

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
            WHERE LOWER(u.loginId) = LOWER(:loginId) AND u.role = :role
            """)
    Optional<User> findByLoginIdAndRoleWithRouteAndStop(
            @Param("loginId") String loginId,
            @Param("role") UserRole role
    );
}
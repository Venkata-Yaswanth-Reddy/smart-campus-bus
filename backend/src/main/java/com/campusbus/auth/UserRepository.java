package com.campusbus.auth;

import com.campusbus.common.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("""
        SELECT u FROM User u
        LEFT JOIN FETCH u.assignedRoute
        LEFT JOIN FETCH u.assignedStop
        WHERE LOWER(u.loginId) = LOWER(:loginId)
        """)
    Optional<User> findWithAssignmentsByLoginId(@Param("loginId") String loginId);

    @Query("""
        SELECT u FROM User u
        LEFT JOIN FETCH u.assignedRoute
        LEFT JOIN FETCH u.assignedStop
        WHERE u.id = :id
        """)
    Optional<User> findWithAssignmentsById(@Param("id") Long id);
}

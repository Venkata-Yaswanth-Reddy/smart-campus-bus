package com.campusbus.tracking;

import com.campusbus.common.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TrackingUserRepository extends JpaRepository<User, Long> {

    @Query("""
            SELECT u FROM User u
            LEFT JOIN FETCH u.assignedRoute
            LEFT JOIN FETCH u.assignedStop
            WHERE u.id = :id
            """)
    Optional<User> findByIdWithRouteAndStop(@Param("id") Long id);
}
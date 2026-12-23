package com.campusbus.common;

import com.campusbus.common.enums.UserRole;

public record AuthenticatedUser(
    Long userId,
    String loginId,
    UserRole role
) {}
/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import ru.beeline.cxbackend.exception.ForbiddenException;

public final class CxAdministratorAccess {

    public static final String FORBIDDEN_MESSAGE =
            "Операция требует роль Администратор СХ (CX_ADMINISTRATOR). Обратитесь к администратору для получения роли";

    private static final String ROLE_CX_ADMINISTRATOR = "CX_ADMINISTRATOR";
    private static final String ROLE_ADMINISTRATOR = "ADMINISTRATOR";

    private CxAdministratorAccess() {
    }

    public static void require(String userId, String userRoles, String userPermission, String userProductIds) {
        if (isBlank(userId) || userRoles == null || userPermission == null || userProductIds == null
                || !hasCxOrGlobalAdministrator(userRoles)) {
            throw new ForbiddenException(FORBIDDEN_MESSAGE);
        }
    }

    static boolean hasCxOrGlobalAdministrator(String userRoles) {
        if (userRoles == null) {
            return false;
        }
        for (String part : userRoles.split(",")) {
            String role = stripRoleToken(part);
            if (ROLE_CX_ADMINISTRATOR.equalsIgnoreCase(role) || ROLE_ADMINISTRATOR.equalsIgnoreCase(role)) {
                return true;
            }
        }
        return false;
    }

    private static String stripRoleToken(String raw) {
        String role = raw == null ? "" : raw.trim();
        if (role.startsWith("[")) {
            role = role.substring(1).trim();
        }
        if (role.endsWith("]")) {
            role = role.substring(0, role.length() - 1).trim();
        }
        if (role.startsWith("\"") && role.endsWith("\"") && role.length() >= 2) {
            role = role.substring(1, role.length() - 1).trim();
        }
        return role;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

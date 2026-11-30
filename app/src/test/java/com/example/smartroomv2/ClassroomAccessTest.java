package com.example.smartroomv2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class ClassroomAccessTest {
    @Test
    public void managementRequiresAnApprovedProfessorOrStaffRole() {
        assertFalse(AccountPanel.canManage(Collections.emptyMap()));
        assertFalse(AccountPanel.canManage(claims("student", true)));
        assertFalse(AccountPanel.canManage(claims("staff", false)));
        assertFalse(AccountPanel.canManage(claims("professor", "true")));
        assertTrue(AccountPanel.canManage(claims("staff", true)));
        assertTrue(AccountPanel.canManage(claims("professor", true)));
    }

    private static Map<String, Object> claims(String role, Object approved) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", role);
        claims.put("approved", approved);
        return claims;
    }
}

package com.suprith.chatconnect.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suprith.chatconnect.dto.admin.AdminActivityDto;
import com.suprith.chatconnect.dto.admin.AdminGroupRowDto;
import com.suprith.chatconnect.dto.admin.AdminReportRowDto;
import com.suprith.chatconnect.dto.admin.AdminStatsDto;
import com.suprith.chatconnect.dto.admin.AdminUserRowDto;
import com.suprith.chatconnect.dto.request.AdminUserActionRequest;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.AdminService;

import lombok.RequiredArgsConstructor;

/**
 * JSON API backing the admin dashboard (/admin/dashboard). Path-level access is
 * restricted to ROLE_ADMIN in SecurityConfig, so every endpoint here already
 * requires an authenticated admin.
 */
@RestController
@RequiredArgsConstructor
public class AdminRestController {

    private final AdminService adminService;
    private final UserRepository userRepository;

    @GetMapping("/admin/api/stats")
    public AdminStatsDto stats() {

        return adminService.getStats();

    }

    @GetMapping("/admin/api/users")
    public List<AdminUserRowDto> users(@RequestParam(value = "search", required = false) String search) {

        return adminService.listUsers(search);

    }

    @PostMapping("/admin/api/users/{id}/action")
    public ResponseEntity<?> actOnUser(
            @PathVariable Long id,
            @RequestBody AdminUserActionRequest request,
            Authentication authentication) {

        try {

            User acting = currentAdmin(authentication);

            adminService.performUserAction(acting.getId(), id, request.getAction());

            return ResponseEntity.ok(Map.of("success", true));

        } catch (RuntimeException ex) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", ex.getMessage()));

        }

    }

    @DeleteMapping("/admin/api/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, Authentication authentication) {

        try {

            User acting = currentAdmin(authentication);

            adminService.deleteUser(acting.getId(), id);

            return ResponseEntity.ok(Map.of("success", true));

        } catch (RuntimeException ex) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", ex.getMessage()));

        }

    }

    @GetMapping("/admin/api/groups")
    public List<AdminGroupRowDto> groups() {

        return adminService.listGroups();

    }

    @DeleteMapping("/admin/api/groups/{id}")
    public ResponseEntity<?> deleteGroup(@PathVariable Long id) {

        try {

            adminService.deleteGroup(id);

            return ResponseEntity.ok(Map.of("success", true));

        } catch (RuntimeException ex) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", ex.getMessage()));

        }

    }

    @GetMapping("/admin/api/reports")
    public List<AdminReportRowDto> reports() {

        return adminService.listReports();

    }

    @DeleteMapping("/admin/api/reports/{id}")
    public ResponseEntity<?> dismissReport(@PathVariable Long id) {

        adminService.dismissReport(id);

        return ResponseEntity.ok(Map.of("success", true));

    }

    @GetMapping("/admin/api/activity")
    public List<AdminActivityDto> activity(@RequestParam(value = "limit", defaultValue = "12") int limit) {

        return adminService.recentActivity(limit);

    }

    private User currentAdmin(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName()).orElseThrow();

    }

}

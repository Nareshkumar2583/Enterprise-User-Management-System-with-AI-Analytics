package com.example.enterprise_ai_backend.Controller;

import com.example.enterprise_ai_backend.Service.AdminAnalyticsService;
import com.example.enterprise_ai_backend.Service.UserService;
import com.example.enterprise_ai_backend.dto.BulkUserActionRequest;
import com.example.enterprise_ai_backend.dto.CreateUserRequest;
import com.example.enterprise_ai_backend.dto.PagedUserResponse;
import com.example.enterprise_ai_backend.dto.UserResponse;
import com.example.enterprise_ai_backend.health.MlServiceHealthIndicator;
import com.example.enterprise_ai_backend.model.SupportTicket;
import com.example.enterprise_ai_backend.repository.LoginActivityRepository;
import com.example.enterprise_ai_backend.repository.SupportTicketRepository;
import jakarta.validation.Valid;
import org.springframework.boot.actuate.health.Health;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserService userService;
    private final LoginActivityRepository activityRepo;
    private final SupportTicketRepository ticketRepo;
    private final AdminAnalyticsService analyticsService;
    private final MlServiceHealthIndicator mlHealthIndicator;

    public AdminController(UserService userService,
                           LoginActivityRepository activityRepo,
                           SupportTicketRepository ticketRepo,
                           AdminAnalyticsService analyticsService,
                           MlServiceHealthIndicator mlHealthIndicator) {
        this.userService = userService;
        this.activityRepo = activityRepo;
        this.ticketRepo = ticketRepo;
        this.analyticsService = analyticsService;
        this.mlHealthIndicator = mlHealthIndicator;
    }

    // ✅ GET ALL USERS
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    // ✅ GET PAGINATED & FILTERED USERS
    @GetMapping("/users/paged")
    public ResponseEntity<PagedUserResponse> getUsersPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "ALL") String role,
            @RequestParam(defaultValue = "ALL") String riskLevel,
            @RequestParam(defaultValue = "ALL") String segment,
            @RequestParam(defaultValue = "ALL") String status) {
        return ResponseEntity.ok(
                userService.getUsersPaged(page, size, search, role, riskLevel, segment, status)
        );
    }

    // ➕ CREATE USER
    @PostMapping("/users")
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUserByAdmin(request, actor));
    }

    // ⚡ BULK USER ACTIONS
    @PostMapping("/users/bulk")
    public ResponseEntity<Map<String, Object>> bulkAction(
            @Valid @RequestBody BulkUserActionRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        return ResponseEntity.ok(
                userService.performBulkAction(request.getUserIds(), request.getAction(), actor)
        );
    }

    // ✅ GET SINGLE USER
    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    // ✅ DELETE USER
    @DeleteMapping("/users/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable String id, Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        userService.deleteUser(id, actor);
        return ResponseEntity.ok("User deleted");
    }

    // ✅ PROMOTE USER → ADMIN
    @PutMapping("/users/{id}/promote")
    public ResponseEntity<String> promoteUser(@PathVariable String id, Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        userService.promoteToAdmin(id, actor);
        return ResponseEntity.ok("User promoted to ADMIN");
    }

    // ✅ DEMOTE ADMIN → USER
    @PutMapping("/users/{id}/demote")
    public ResponseEntity<String> demoteUser(@PathVariable String id, Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        userService.demoteToUser(id, actor);
        return ResponseEntity.ok("User demoted to USER");
    }

    // ✅ LOGIN ACTIVITY (for chart)
    @GetMapping("/activity")
    public List<Map<String, Object>> getLoginActivity() {
        return activityRepo.findAll()
                .stream()
                .map(a -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("date", a.getDate().toString());
                    map.put("logins", a.getCount());
                    return map;
                })
                .toList();
    }

    @GetMapping("/analytics")
    public Map<String, Object> getAnalytics() {
        return analyticsService.buildAnalytics();
    }

    // 🩺 LIVE SYSTEM HEALTH (Actuator + ML Service)
    @GetMapping("/system-health")
    public Map<String, Object> getSystemHealth() {
        Health mlHealth = mlHealthIndicator.health();
        Map<String, Object> status = new HashMap<>();
        status.put("backend", "UP");
        status.put("database", "UP");
        status.put("mlService", mlHealth.getStatus().getCode());
        status.put("mlDetails", mlHealth.getDetails());
        status.put("totalUsers", analyticsService.totalUsers());
        return status;
    }

    // ✅ GET ALL SUPPORT TICKETS
    @GetMapping("/tickets")
    public List<SupportTicket> getAllTickets() {
        return ticketRepo.findAllByOrderByCreatedAtDesc();
    }

    // 🚫 BLOCK USER
    @PutMapping("/users/{id}/block")
    public ResponseEntity<String> blockUser(@PathVariable String id, Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        userService.blockUser(id, true, actor);
        return ResponseEntity.ok("User account suspended.");
    }

    // ✅ UNBLOCK USER
    @PutMapping("/users/{id}/unblock")
    public ResponseEntity<String> unblockUser(@PathVariable String id, Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin";
        userService.blockUser(id, false, actor);
        return ResponseEntity.ok("User account restored.");
    }
}

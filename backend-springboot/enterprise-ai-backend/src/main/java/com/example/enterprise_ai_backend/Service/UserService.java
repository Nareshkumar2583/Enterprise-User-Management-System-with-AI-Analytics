package com.example.enterprise_ai_backend.Service;

import com.example.enterprise_ai_backend.dto.CreateUserRequest;
import com.example.enterprise_ai_backend.dto.MLResponse;
import com.example.enterprise_ai_backend.dto.PagedUserResponse;
import com.example.enterprise_ai_backend.dto.UserResponse;
import com.example.enterprise_ai_backend.event.UserManagementEvent;
import com.example.enterprise_ai_backend.model.User;
import com.example.enterprise_ai_backend.repository.Userrepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final Userrepository repo;
    private final PasswordEncoder passwordEncoder;
    private final RestClient restClient;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(Userrepository repo,
                       PasswordEncoder passwordEncoder,
                       ApplicationEventPublisher eventPublisher,
                       @Value("${app.ml.base-url:http://localhost:8000}") String mlBaseUrl) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
        this.restClient = RestClient.builder().baseUrl(mlBaseUrl).build();
    }

    // 🔐 REGISTER USER
    public User register(User user) {
        if (repo.findByEmail(user.getEmail()).isPresent()) {
            throw new IllegalArgumentException("Email is already registered: " + user.getEmail());
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        if (user.getRole() == null || user.getRole().isBlank()) {
            user.setRole("USER");
        }
        return repo.save(user);
    }

    // ➕ CREATE USER FROM ADMIN DASHBOARD
    public UserResponse createUserByAdmin(CreateUserRequest request, String actorEmail) {
        if (repo.findByEmail(request.getEmail()).isPresent()) {
            throw new IllegalArgumentException("A user with email " + request.getEmail() + " already exists");
        }
        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole() != null ? request.getRole().toUpperCase() : "USER");
        user.setDepartment(request.getDepartment() != null && !request.getDepartment().isBlank()
                ? request.getDepartment().trim() : "General");
        User saved = repo.save(user);

        eventPublisher.publishEvent(new UserManagementEvent(
                actorEmail,
                saved.getId(),
                "USER_CREATED",
                "Created user " + saved.getEmail() + " with role " + saved.getRole()
        ));

        return toUserResponse(saved, defaultMlFallback());
    }

    // 🔑 LOGIN USER
    public User login(String email, String password) {
        User user = repo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.isBlocked()) {
            throw new RuntimeException("Account is suspended. Please contact IT.");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("Invalid password");
        }
        return user;
    }

    // 👥 GET ALL USERS (FASTAPI BATCH)
    public List<UserResponse> getAllUsers() {
        List<User> users = repo.findAll();
        if (users.isEmpty()) {
            return List.of();
        }

        List<Map<String, String>> requestUsers = users.stream().map(u -> {
            Map<String, String> map = new HashMap<>();
            map.put("id", u.getId());
            map.put("email", u.getEmail());
            map.put("role", u.getRole());
            return map;
        }).toList();

        Map<String, Object> payload = new HashMap<>();
        payload.put("users", requestUsers);

        try {
            MLResponse[] mlResponses = restClient.post()
                    .uri("/analyze_users_batch")
                    .body(payload)
                    .retrieve()
                    .body(MLResponse[].class);

            if (mlResponses == null) {
                throw new RuntimeException("Empty ML response");
            }

            Map<String, MLResponse> mlMap = Arrays.stream(mlResponses)
                    .collect(Collectors.toMap(MLResponse::getUserId, r -> r, (a, b) -> a));

            return users.stream()
                    .map(u -> toUserResponse(u, mlMap.getOrDefault(u.getId(), defaultMlFallback())))
                    .toList();
        } catch (Exception e) {
            return users.stream()
                    .map(u -> toUserResponse(u, defaultMlFallback()))
                    .toList();
        }
    }

    // 📄 PAGINATED & FILTERED USERS FOR DASHBOARD
    public PagedUserResponse getUsersPaged(
            int page,
            int size,
            String search,
            String role,
            String riskLevel,
            String segment,
            String status) {

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String q = search == null ? "" : search.trim().toLowerCase();

        List<UserResponse> filtered = getAllUsers().stream()
                .filter(u -> q.isEmpty()
                        || (u.getEmail() != null && u.getEmail().toLowerCase().contains(q))
                        || (u.getName() != null && u.getName().toLowerCase().contains(q))
                        || (u.getDepartment() != null && u.getDepartment().toLowerCase().contains(q)))
                .filter(u -> role == null || "ALL".equalsIgnoreCase(role)
                        || role.equalsIgnoreCase(u.getRole()))
                .filter(u -> riskLevel == null || "ALL".equalsIgnoreCase(riskLevel)
                        || riskLevel.equalsIgnoreCase(u.getRiskLevel()))
                .filter(u -> segment == null || "ALL".equalsIgnoreCase(segment)
                        || segment.equalsIgnoreCase(u.getSegment()))
                .filter(u -> {
                    if (status == null || "ALL".equalsIgnoreCase(status)) return true;
                    if ("BLOCKED".equalsIgnoreCase(status)) return u.isBlocked();
                    if ("ACTIVE".equalsIgnoreCase(status)) return !u.isBlocked();
                    return true;
                })
                .toList();

        long totalElements = filtered.size();
        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        return new PagedUserResponse(
                filtered.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                totalElements,
                Math.max(totalPages, 1)
        );
    }

    // 👤 GET SINGLE USER BY ID (FASTAPI CALL)
    public UserResponse getUserById(String id) {
        User u = repo.findById(id).orElseThrow(() -> new RuntimeException("User not found"));

        Map<String, String> payload = new HashMap<>();
        payload.put("id", u.getId());
        payload.put("email", u.getEmail());
        payload.put("role", u.getRole());

        try {
            MLResponse ml = restClient.post()
                    .uri("/analyze_user")
                    .body(payload)
                    .retrieve()
                    .body(MLResponse.class);
            if (ml == null) {
                throw new RuntimeException("Null ML response");
            }
            return toUserResponse(u, ml);
        } catch (Exception e) {
            return toUserResponse(u, defaultMlFallback());
        }
    }

    // ❌ DELETE USER
    public void deleteUser(String id) {
        deleteUser(id, "system");
    }

    public void deleteUser(String id, String actorEmail) {
        repo.deleteById(id);
        eventPublisher.publishEvent(new UserManagementEvent(
                actorEmail, id, "USER_DELETED", "Deleted user " + id));
    }

    // ✏️ UPDATE PROFILE
    public User updateProfile(String id, User updatedUser) {
        User user = repo.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        if (updatedUser.getName() != null) user.setName(updatedUser.getName());
        if (updatedUser.getEmail() != null) user.setEmail(updatedUser.getEmail());
        if (updatedUser.getDepartment() != null) user.setDepartment(updatedUser.getDepartment());
        if (updatedUser.getPhone() != null) user.setPhone(updatedUser.getPhone());
        if (updatedUser.getBio() != null) user.setBio(updatedUser.getBio());
        if (updatedUser.getProfilePictureUrl() != null) user.setProfilePictureUrl(updatedUser.getProfilePictureUrl());
        if (updatedUser.getSkills() != null) user.setSkills(updatedUser.getSkills());
        return repo.save(user);
    }

    // 🔼 PROMOTE
    public void promoteToAdmin(String id) {
        promoteToAdmin(id, "system");
    }

    public void promoteToAdmin(String id, String actorEmail) {
        User user = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setRole("ADMIN");
        repo.save(user);
        eventPublisher.publishEvent(new UserManagementEvent(
                actorEmail, id, "USER_PROMOTED", "Promoted " + user.getEmail() + " to ADMIN"));
    }

    // 🔽 DEMOTE
    public void demoteToUser(String id) {
        demoteToUser(id, "system");
    }

    public void demoteToUser(String id, String actorEmail) {
        User user = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setRole("USER");
        repo.save(user);
        eventPublisher.publishEvent(new UserManagementEvent(
                actorEmail, id, "USER_DEMOTED", "Demoted " + user.getEmail() + " to USER"));
    }

    // ⏱️ STAMP LAST ACTIVE (called on every login)
    public void stampLastActive(String id) {
        repo.findById(id).ifPresent(user -> {
            user.setLastActiveDate(java.time.Instant.now().toString());
            repo.save(user);
        });
    }

    // 🚫 SUSPEND & RESTORE
    public void blockUser(String id, boolean blockStatus) {
        blockUser(id, blockStatus, "system");
    }

    public void blockUser(String id, boolean blockStatus, String actorEmail) {
        User user = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setBlocked(blockStatus);
        repo.save(user);
        eventPublisher.publishEvent(new UserManagementEvent(
                actorEmail,
                id,
                blockStatus ? "USER_BLOCKED" : "USER_UNBLOCKED",
                (blockStatus ? "Suspended " : "Restored ") + user.getEmail()
        ));
    }

    // ⚡ BULK USER MANAGEMENT
    public Map<String, Object> performBulkAction(List<String> userIds, String action, String actorEmail) {
        int processed = 0;
        String normalizedAction = action.toUpperCase();

        for (String id : userIds) {
            switch (normalizedAction) {
                case "PROMOTE" -> { promoteToAdmin(id, actorEmail); processed++; }
                case "DEMOTE" -> { demoteToUser(id, actorEmail); processed++; }
                case "BLOCK" -> { blockUser(id, true, actorEmail); processed++; }
                case "UNBLOCK" -> { blockUser(id, false, actorEmail); processed++; }
                case "DELETE" -> { deleteUser(id, actorEmail); processed++; }
                default -> throw new IllegalArgumentException("Unsupported bulk action: " + action);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("action", normalizedAction);
        result.put("updatedCount", processed);
        return result;
    }

    private UserResponse toUserResponse(User u, MLResponse ml) {
        UserResponse response = new UserResponse(
                u.getId(),
                u.getName() != null ? u.getName() : "",
                u.getEmail() != null ? u.getEmail() : "",
                u.getRole() != null ? u.getRole() : "USER",
                u.getDepartment(),
                u.getPhone(),
                u.getBio(),
                u.getProfilePictureUrl(),
                u.getSkills(),
                ml.getRiskScore(),
                ml.getRiskLevel() != null ? ml.getRiskLevel() : "LOW",
                ml.getChurnProbability(),
                ml.getSegment() != null ? ml.getSegment() : "Unknown",
                ml.isSuspicious(),
                ml.getRiskReason() != null ? ml.getRiskReason() : "No risks detected",
                ml.getEngagementScore(),
                ml.getBurnoutRisk() != null ? ml.getBurnoutRisk() : "LOW",
                ml.getRoleRecommendation() != null ? ml.getRoleRecommendation() : "ROLE_OK"
        );
        response.setBlocked(u.isBlocked());
        return response;
    }

    private MLResponse defaultMlFallback() {
        MLResponse ml = new MLResponse();
        ml.setRiskScore(0);
        ml.setRiskLevel("LOW");
        ml.setChurnProbability(0);
        ml.setSegment("Unknown");
        ml.setSuspicious(false);
        ml.setRiskReason("AI Service Offline");
        ml.setEngagementScore(0);
        ml.setBurnoutRisk("LOW");
        ml.setRoleRecommendation("ROLE_OK");
        return ml;
    }
}

package com.example.enterprise_ai_backend;

import com.example.enterprise_ai_backend.Service.UserService;
import com.example.enterprise_ai_backend.dto.CreateUserRequest;
import com.example.enterprise_ai_backend.dto.PagedUserResponse;
import com.example.enterprise_ai_backend.dto.UserResponse;
import com.example.enterprise_ai_backend.event.UserManagementEvent;
import com.example.enterprise_ai_backend.model.User;
import com.example.enterprise_ai_backend.repository.Userrepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private Userrepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(userRepository, passwordEncoder, eventPublisher, "http://localhost:19999");
    }

    @Test
    void createUserByAdmin_hashesPasswordAndPublishesEvent() {
        CreateUserRequest req = new CreateUserRequest();
        req.setName("Jane Doe");
        req.setEmail("jane@enterprise.com");
        req.setPassword("Secret@123");
        req.setRole("USER");
        req.setDepartment("Engineering");

        when(userRepository.findByEmail("jane@enterprise.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("u-101");
            return u;
        });

        UserResponse created = userService.createUserByAdmin(req, "admin@enterprise.com");

        assertEquals("u-101", created.getId());
        assertEquals("jane@enterprise.com", created.getEmail());
        assertEquals("USER", created.getRole());

        ArgumentCaptor<UserManagementEvent> eventCaptor = ArgumentCaptor.forClass(UserManagementEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals("USER_CREATED", eventCaptor.getValue().getAction());
        assertEquals("admin@enterprise.com", eventCaptor.getValue().getActorEmail());
    }

    @Test
    void createUserByAdmin_rejectsDuplicateEmail() {
        CreateUserRequest req = new CreateUserRequest();
        req.setName("Dup");
        req.setEmail("dup@enterprise.com");
        req.setPassword("Secret@123");

        when(userRepository.findByEmail("dup@enterprise.com")).thenReturn(Optional.of(new User()));

        assertThrows(IllegalArgumentException.class, () -> userService.createUserByAdmin(req, "admin@enterprise.com"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void getUsersPaged_filtersByRoleAndStatus() {
        User u1 = new User();
        u1.setId("1");
        u1.setName("Alice");
        u1.setEmail("alice@enterprise.com");
        u1.setRole("ADMIN");
        u1.setBlocked(false);

        User u2 = new User();
        u2.setId("2");
        u2.setName("Bob");
        u2.setEmail("bob@enterprise.com");
        u2.setRole("USER");
        u2.setBlocked(true);

        when(userRepository.findAll()).thenReturn(List.of(u1, u2));

        PagedUserResponse admins = userService.getUsersPaged(0, 10, "", "ADMIN", "ALL", "ALL", "ALL");
        assertEquals(1, admins.getTotalElements());
        assertEquals("alice@enterprise.com", admins.getContent().get(0).getEmail());

        PagedUserResponse blocked = userService.getUsersPaged(0, 10, "", "ALL", "ALL", "ALL", "BLOCKED");
        assertEquals(1, blocked.getTotalElements());
        assertEquals("bob@enterprise.com", blocked.getContent().get(0).getEmail());
    }

    @Test
    void performBulkAction_blocksMultipleUsers() {
        User u1 = new User();
        u1.setId("1");
        u1.setEmail("u1@enterprise.com");

        when(userRepository.findById("1")).thenReturn(Optional.of(u1));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> result = userService.performBulkAction(List.of("1"), "BLOCK", "admin@enterprise.com");

        assertEquals("BLOCK", result.get("action"));
        assertEquals(1, result.get("updatedCount"));
        assertTrue(u1.isBlocked());
        verify(eventPublisher).publishEvent(any(UserManagementEvent.class));
    }
}

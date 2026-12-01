package com.example.backend.service;

import com.example.backend.dto.auth.AuthResponse;
import com.example.backend.dto.auth.LoginRequest;
import com.example.backend.dto.auth.SignUpRequest;
import com.example.backend.entity.Document;
import com.example.backend.entity.User;
import com.example.backend.repo.DocRepo;
import com.example.backend.repo.DocumentMemberRepo;
import com.example.backend.repo.UserRepo;
import com.example.backend.util.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService Test")
class AuthServiceTest {

    @Mock
    private UserRepo userRepo;
    @Mock
    private DocRepo docRepo;
    @Mock
    private DocumentMemberRepo documentMemberRepo;
    @Mock
    private RedisDocService redisDocService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtUtil jwtUtil;
    @InjectMocks
    private AuthService authService;

    //SIGNUP TESTS
    @Test
    @DisplayName("Should register user successfully")
    void signupSuccess() {
        // Arrange
        SignUpRequest request = new SignUpRequest();
        request.setUsername("testing");
        request.setEmail("testing@gmail.com");
        request.setPassword("xyz@123");

        when(userRepo.existsByUsername("testing")).thenReturn(false);
        when(userRepo.existsByEmail("testing@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("xyz@123")).thenReturn("encodedPassword");

        // Act
        String result = authService.signup(request);
        // Assert
        assertEquals("User registered successfully", result);
        verify(passwordEncoder).encode("xyz@123");
        verify(userRepo).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when username already exists")
    void signupUsernameExists() {
        // Arrange
        SignUpRequest request = new SignUpRequest();
        request.setUsername("testing");
        request.setEmail("testing@gmail.com");
        request.setPassword("xyz@123");

        when(userRepo.existsByUsername("testing")).thenReturn(true);

        // Act + Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.signup(request)
        );
        assertEquals("Username already exists", exception.getMessage());
        verify(userRepo, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when email already exists")
    void signupEmailExists() {

        // Arrange
        SignUpRequest request = new SignUpRequest();
        request.setUsername("testing");
        request.setEmail("testing@gmail.com");
        request.setPassword("xyz@123");

        when(userRepo.existsByUsername("testing")).thenReturn(false);
        when(userRepo.existsByEmail("testing@gmail.com")).thenReturn(true);

        // Act + Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.signup(request)
        );
        assertEquals("Email already exists", exception.getMessage());
        verify(userRepo, never()).save(any(User.class));
    }

    //LOGIN TESTS
    @Test
    @DisplayName("Should login user successfully")
    void loginSuccess() {

        // Arrange
        LoginRequest request = new LoginRequest();
        request.setUsernameOrEmail("testing");
        request.setPassword("xyz@123");

        User user = new User(
                "testing",
                "testing@gmail.com",
                "encodedPassword"
        );

        user.setId(1L);

        when(userRepo.findByUsernameOrEmail("testing", "testing")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("xyz@123", "encodedPassword")).thenReturn(true);
        when(jwtUtil.generateToken("testing")).thenReturn("fake-jwt-token");

        // Act
        AuthResponse response = authService.login(request);

        // Assert
        assertNotNull(response);
        assertEquals("fake-jwt-token", response.getToken());
        assertEquals(1L, response.getUserId());
        assertEquals("testing", response.getUsername());
        assertEquals("testing@gmail.com", response.getEmail());
        verify(jwtUtil).generateToken("testing");
    }

    @Test
    @DisplayName("Should throw exception when user is not found")
    void loginUserNotFound() {
        // Arrange
        LoginRequest request = new LoginRequest();
        request.setUsernameOrEmail("unknown");
        request.setPassword("xyz@123");

        when(userRepo.findByUsernameOrEmail("unknown", "unknown")).thenReturn(Optional.empty());

        // Act + Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.login(request)
        );

        assertEquals("User not found", exception.getMessage());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtUtil, never()).generateToken(anyString());
    }
    @Test
    @DisplayName("Should throw exception when password is incorrect")
    void loginWrongPassword() {

        // Arrange
        LoginRequest request = new LoginRequest();
        request.setUsernameOrEmail("testing");
        request.setPassword("wrongpassword");

        User user = new User(
                "testing",
                "testing@gmail.com",
                "encodedPassword"
        );

        when(userRepo.findByUsernameOrEmail("testing", "testing")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpassword", "encodedPassword")).thenReturn(false);

        // Act + Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.login(request)
        );
        assertEquals("Wrong password", exception.getMessage());
        verify(jwtUtil, never()).generateToken(anyString());
    }


    //DELETE ACCOUNT TESTS

    @Test
    @DisplayName("Should delete user account successfully")
    void deleteAccountSuccess() {

        // Arrange
        User user = new User(
                "testing",
                "testing@gmail.com",
                "encodedPassword"
        );

        Document doc1 = new Document("Doc1", "Content1", user);
        doc1.setId(101L);

        Document doc2 = new Document("Doc2", "Content2", user);
        doc2.setId(102L);

        List<Document> documents = List.of(doc1, doc2);

        when(userRepo.findByUsernameOrEmail("testing", "testing")).thenReturn(Optional.of(user));
        when(docRepo.findByOwner(user)).thenReturn(documents);

        // Act
        String result = authService.deleteAccount("testing");
        // Assert
        assertEquals("User deleted successfully", result);

        verify(redisDocService).deleteDocumentFromCache(101L);
        verify(redisDocService).deleteDocumentFromCache(102L);
        verify(docRepo).deleteAll(documents);
        verify(documentMemberRepo).deleteByUser(user);
        verify(userRepo).delete(user);
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent user")
    void deleteAccountUserNotFound() {

        // Arrange
        when(userRepo.findByUsernameOrEmail("unknown", "unknown")).thenReturn(Optional.empty());

        // Act + Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.deleteAccount("unknown")
        );

        assertEquals("User not found", exception.getMessage());

        verifyNoInteractions(docRepo);
        verifyNoInteractions(redisDocService);
        verifyNoInteractions(documentMemberRepo);

        verify(userRepo, never()).delete(any(User.class));
    }
}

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
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuthService {
    private final UserRepo userRepo;
    private final DocRepo docRepo;
    private final DocumentMemberRepo documentMemberRepo;
    private final RedisDocService redisDocService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;


    public AuthService(
            UserRepo userRepo,
            DocRepo docRepo,
            DocumentMemberRepo documentMemberRepo,
            RedisDocService redisDocService,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil) {
        this.userRepo = userRepo;
        this.docRepo = docRepo;
        this.documentMemberRepo = documentMemberRepo;
        this.redisDocService = redisDocService;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public String signup(@Valid SignUpRequest request) {
        if(userRepo.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username already exists");
        }
        if(userRepo.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }
        User u = new User(request.getUsername(), request.getEmail(), passwordEncoder.encode(request.getPassword()));
        userRepo.save(u);
        return "User registered successfully";

    }

    public AuthResponse login(@Valid LoginRequest request) {
        User u = userRepo.findByUsernameOrEmail(request.getUsernameOrEmail(), request.getUsernameOrEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if(!passwordEncoder.matches(request.getPassword(), u.getPassword())) {
            throw new RuntimeException("Wrong password");
        }
        String token = jwtUtil.generateToken(u.getUsername());
        return new AuthResponse(token, u.getId(), u.getUsername(), u.getEmail());
    }

    @Transactional
    public String deleteAccount(String usernameOrEmail) {
        User u = userRepo.findByUsernameOrEmail(usernameOrEmail, usernameOrEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<Document> ownedDocuments = docRepo.findByOwner(u);
        for (Document document : ownedDocuments) {
            redisDocService.deleteDocumentFromCache(document.getId());
        }
        docRepo.deleteAll(ownedDocuments);
        documentMemberRepo.deleteByUser(u);
        userRepo.delete(u);
        return "User deleted successfully";
    }
}

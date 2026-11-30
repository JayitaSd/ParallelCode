package com.example.backend.repo;

import com.example.backend.entity.DocumentMember;
import com.example.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentMemberRepo extends JpaRepository<DocumentMember, Long> {
    void deleteByUser(User user);
}

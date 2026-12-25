package com.tomato.delivery.repository;

import java.util.Optional;

import com.tomato.delivery.models.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
}

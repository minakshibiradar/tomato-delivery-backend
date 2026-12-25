package com.tomato.delivery.controller;

import com.tomato.delivery.enums.Role;
import com.tomato.delivery.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.tomato.delivery.models.User;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    record RegisterRequest(@NotBlank @Email String email,
                           @NotBlank @Size(min = 8, max = 72) String password,
                           @NotNull Role role) {}

    record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;

    public AuthController(UserRepository users, PasswordEncoder passwords, JwtEncoder jwt) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest r) {
        if (r.role() == Role.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot register as admin");
        if (users.findByEmail(r.email()).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        User u = users.save(new User(r.email(), passwords.encode(r.password()), r.role()));
        return Map.of("id", u.getId(), "role", u.getRole());
    }

    @PostMapping("/login")
    public Map<String, String> login(@Valid @RequestBody LoginRequest r) {
        User u = users.findByEmail(r.email())
                .filter(x -> passwords.matches(r.password(), x.getPassword()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Wrong email or password"));
        var claims = JwtClaimsSet.builder()
                .subject(u.getId().toString())
                .claim("role", u.getRole().name())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(86400))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return Map.of("token",
                jwt.encode(JwtEncoderParameters.from(header, claims)).getTokenValue());
    }
}

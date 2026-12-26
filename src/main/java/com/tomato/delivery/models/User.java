package com.tomato.delivery.models;


import jakarta.persistence.*;
import com.tomato.delivery.enums.Role;


@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    private Integer capacity;
    private Double lat;   // used for restaurants
    private Double lng;

    protected User() {}

    public User(String email, String password, Role role) {
        this.email = email;
        this.password = password;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getPassword() { return password; }
    public Role getRole() { return role; }

    public int getCapacity() { return capacity == null ? 2 : capacity; }
    public Double getLat() { return lat; }
    public Double getLng() { return lng; }

}

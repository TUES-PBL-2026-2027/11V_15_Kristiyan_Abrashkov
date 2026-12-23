package com.restaurant.reservation.security;

import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

public class CustomUserDetails implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final String ROLE_PREFIX = "ROLE_";

    private final Long id;
    private final String email;
    private final String passwordHash;
    private final UserRole role;

    public CustomUserDetails(Long id, String email, String passwordHash, UserRole role) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.role = Objects.requireNonNull(role, "role must not be null");
    }

    public CustomUserDetails(User user) {
        this(
                Objects.requireNonNull(user, "user must not be null").getId(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getRole()
        );
    }

    public Long getUserId() {
        return id;
    }

    public UserRole getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(ROLE_PREFIX + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }
}

package com.paycore.merchant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A business that accepts payments through PayCore. The fee and rate limit are not mapped yet, so new
 * merchants get the database defaults.
 */
@Entity
@Table(name = "merchants")
public class Merchant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;
    private String email;
    private String webhookSecret;
    private Instant createdAt;

    /** Required by JPA. */
    protected Merchant() {
    }

    public Merchant(String name, String email, String webhookSecret, Instant createdAt) {
        this.name = name;
        this.email = email;
        this.webhookSecret = webhookSecret;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

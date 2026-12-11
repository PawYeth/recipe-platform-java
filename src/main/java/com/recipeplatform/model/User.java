package com.recipeplatform.model;

/** A registered person. Maps to one row of the "users" table. */
public class User {
    private int id;
    private String name;
    private String email;
    private String passwordHash;
    private String role;      // "USER" or "ADMIN"
    private String createdAt;

    /** Creates an empty {@link User} instance. */
    public User() {
    }

    /**
     * Creates a fully populated {@link User} instance.
     *
     * @param id           user id
     * @param name         display name
     * @param email        unique email address
     * @param passwordHash salted PBKDF2 password hash
     * @param role         account role ({@code USER} or {@code ADMIN})
     * @param createdAt    creation timestamp
     */
    public User(int id, String name, String email, String passwordHash, String role, String createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.createdAt = createdAt;
    }

    /** Returns the user id. */
    public int getId() { return id; }
    /** Sets the user id. */
    public void setId(int id) { this.id = id; }

    /** Returns the display name. */
    public String getName() { return name; }
    /** Sets the display name. */
    public void setName(String name) { this.name = name; }

    /** Returns the email address. */
    public String getEmail() { return email; }
    /** Sets the email address. */
    public void setEmail(String email) { this.email = email; }

    /** Returns the stored salted password hash. */
    public String getPasswordHash() { return passwordHash; }
    /** Sets the stored salted password hash. */
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    /** Returns the user role ({@code USER} or {@code ADMIN}). */
    public String getRole() { return role; }
    /** Sets the user role ({@code USER} or {@code ADMIN}). */
    public void setRole(String role) { this.role = role; }

    /** Returns the account creation timestamp. */
    public String getCreatedAt() { return createdAt; }
    /** Sets the account creation timestamp. */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** True when this person has administrator rights. */
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}

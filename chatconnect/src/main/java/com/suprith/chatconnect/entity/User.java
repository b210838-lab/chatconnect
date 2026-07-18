package com.suprith.chatconnect.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;

    private String lastName;

    @Column(unique = true)
    private String email;

    @Column(unique = true, length = 20)
    private String phone; // optional; only ever shown to the account owner, never other users

    private String password;

    @Column(length = 2048)
    private String profileImage;

    @Column(length = 500)
    private String about;

    @Builder.Default
    private boolean online = false;

    @Builder.Default
    private boolean enabled = true;

    private LocalDateTime lastSeen;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="role_id")
    private Role role;

    @PrePersist
    public void prePersist(){

        createdAt = LocalDateTime.now();

        updatedAt = LocalDateTime.now();

        lastSeen = LocalDateTime.now();

        if(profileImage==null){

            profileImage="https://i.pravatar.cc/300?img=10";

        }

        if(about==null){

            about="Hey! I am using ChatConnect.";

        }

    }

    @PreUpdate
    public void preUpdate(){

        updatedAt=LocalDateTime.now();

    }

}
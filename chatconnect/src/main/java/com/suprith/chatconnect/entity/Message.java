package com.suprith.chatconnect.entity;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 3000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="sender_id")
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="receiver_id")
    private User receiver;

    private LocalDateTime sentAt;

    private boolean seen;

    @Column(length = 2048)
    private String fileUrl;

    private String fileName;

    private String fileType;

    @Column(length = 3000)
    private String replyToContent;

    private String replyToSender;

    @Builder.Default
    private boolean deleted = false;

    @Builder.Default
    private boolean edited = false;

    private LocalDateTime editedAt;

    @Builder.Default
    private boolean pinned = false;

    private LocalDateTime pinnedAt;

    @Builder.Default
    private boolean forwarded = false;

    /** Snapchat-style view-once photo. Once the receiver opens it, it can't be viewed again. */
    @Builder.Default
    private boolean snap = false;

    @Builder.Default
    private boolean snapOpened = false;

    /** Id of the original message this one was forwarded from, if any. */
    private Long forwardedFromId;

    /**
     * userId -> emoji. One reaction per user per message.
     */
    @ElementCollection
    @CollectionTable(name = "message_reactions", joinColumns = @JoinColumn(name = "message_id"))
    @MapKeyColumn(name = "user_id")
    @Column(name = "emoji")
    @Builder.Default
    private Map<Long, String> reactions = new HashMap<>();

    /**
     * ids of users who starred this message (per-user, not global).
     */
    @ElementCollection
    @CollectionTable(name = "message_stars", joinColumns = @JoinColumn(name = "message_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Long> starredBy = new HashSet<>();

    /**
     * ids of users who deleted this message "for me" only. Message still exists
     * for the other participant.
     */
    @ElementCollection
    @CollectionTable(name = "message_deleted_for", joinColumns = @JoinColumn(name = "message_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Long> deletedFor = new HashSet<>();

    @PrePersist
    public void prePersist(){

        sentAt=LocalDateTime.now();

        seen=false;

    }

}
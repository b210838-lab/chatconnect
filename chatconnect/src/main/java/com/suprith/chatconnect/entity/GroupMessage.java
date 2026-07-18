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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A message inside a {@link ChatGroup}. Mirrors the feature set of {@link Message}
 * (reply, edit, delete, reactions, pin) but is kept in its own table so the existing
 * 1-to-1 Message/MessageRepository/MessageService code path is never modified.
 */
@Entity
@Table(name = "group_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private ChatGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(length = 3000)
    private String content;

    private LocalDateTime sentAt;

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

    /** userId -> emoji, one reaction per member per message. */
    @ElementCollection
    @CollectionTable(name = "group_message_reactions", joinColumns = @JoinColumn(name = "group_message_id"))
    @MapKeyColumn(name = "user_id")
    @Column(name = "emoji")
    @Builder.Default
    private Map<Long, String> reactions = new HashMap<>();

    /** ids of members who have read this message (drives the "seen by N" read receipt). */
    @ElementCollection
    @CollectionTable(name = "group_message_seen_by", joinColumns = @JoinColumn(name = "group_message_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Long> seenBy = new HashSet<>();

    /** ids of members who deleted this message "for me" only. */
    @ElementCollection
    @CollectionTable(name = "group_message_deleted_for", joinColumns = @JoinColumn(name = "group_message_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Long> deletedFor = new HashSet<>();

    @PrePersist
    public void prePersist() {

        sentAt = LocalDateTime.now();

    }

}

package com.ielts.backend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_deck_progress")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDeckProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deck_id", nullable = false)
    private FlashcardDeck deck;

    @NotNull
    @Column(name = "learned_cards", nullable = false)
    @Builder.Default
    private Integer learnedCards = 0;

    @NotNull
    @Column(name = "mastered_cards", nullable = false)
    @Builder.Default
    private Integer masteredCards = 0;

    @NotNull
    @Column(name = "total_cards_snapshot", nullable = false)
    @Builder.Default
    private Integer totalCardsSnapshot = 0;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "last_studied_at")
    private LocalDateTime lastStudiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}


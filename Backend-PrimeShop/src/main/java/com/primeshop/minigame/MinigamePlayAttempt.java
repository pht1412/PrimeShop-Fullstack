package com.primeshop.minigame;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(
    name = "minigame_play_attempts",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_minigame_attempt_user_game_number",
        columnNames = {"user_id", "game_id", "attempt_number"}
    )
)
public class MinigamePlayAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "game_id", nullable = false, length = 100)
    private String gameId;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected MinigamePlayAttempt() {
    }

    public MinigamePlayAttempt(Long userId, String gameId, Integer attemptNumber) {
        this.userId = userId;
        this.gameId = gameId;
        this.attemptNumber = attemptNumber;
    }
}

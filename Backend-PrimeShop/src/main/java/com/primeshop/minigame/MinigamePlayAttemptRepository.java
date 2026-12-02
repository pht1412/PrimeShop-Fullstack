package com.primeshop.minigame;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MinigamePlayAttemptRepository extends JpaRepository<MinigamePlayAttempt, Long> {
    long countByUserIdAndGameId(Long userId, String gameId);
}

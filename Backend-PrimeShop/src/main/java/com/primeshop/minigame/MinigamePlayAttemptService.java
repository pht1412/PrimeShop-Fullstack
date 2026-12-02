package com.primeshop.minigame;

import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MinigamePlayAttemptService {
    public static final int MAX_ATTEMPTS_PER_GAME = 2;

    private final MinigamePlayAttemptRepository attemptRepository;
    private final UserRepo userRepository;

    public MinigamePlayAttemptService(
            MinigamePlayAttemptRepository attemptRepository,
            UserRepo userRepository) {
        this.attemptRepository = attemptRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PlayLimit getPlayLimit(String username, String gameId) {
        User user = getUser(username);
        return getPlayLimit(user, gameId);
    }

    @Transactional
    public PlayLimit consumeAttempt(String username, String gameId) {
        User user = userRepository.findByUsernameForUpdate(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Không tìm thấy người dùng."));
        PlayLimit currentLimit = getPlayLimit(user, gameId);
        if (currentLimit.remaining() == 0) {
            return new PlayLimit(user.getId(), currentLimit.used(), 0, false);
        }

        attemptRepository.save(new MinigamePlayAttempt(
            user.getId(),
            gameId,
            currentLimit.used() + 1
        ));
        return new PlayLimit(user.getId(), currentLimit.used() + 1, currentLimit.remaining() - 1, true);
    }

    private PlayLimit getPlayLimit(User user, String gameId) {
        int used = (int) attemptRepository.countByUserIdAndGameId(user.getId(), gameId);
        return new PlayLimit(
            user.getId(),
            used,
            Math.max(0, MAX_ATTEMPTS_PER_GAME - used),
            used < MAX_ATTEMPTS_PER_GAME
        );
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Không tìm thấy người dùng."));
    }

    public record PlayLimit(Long userId, int used, int remaining, boolean allowed) {
    }
}

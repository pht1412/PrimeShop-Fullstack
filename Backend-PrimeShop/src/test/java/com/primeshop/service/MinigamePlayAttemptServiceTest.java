package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.minigame.MinigamePlayAttempt;
import com.primeshop.minigame.MinigamePlayAttemptRepository;
import com.primeshop.minigame.MinigamePlayAttemptService;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MinigamePlayAttemptServiceTest {
    @Mock
    private MinigamePlayAttemptRepository attemptRepository;

    @Mock
    private UserRepo userRepository;

    private MinigamePlayAttemptService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new MinigamePlayAttemptService(attemptRepository, userRepository);
        user = new User();
        user.setId(42L);
        user.setUsername("player");
        when(userRepository.findByUsernameForUpdate("player")).thenReturn(Optional.of(user));
    }

    @Test
    void consumesBothAttemptsThenRejectsFurtherPlays() {
        when(attemptRepository.countByUserIdAndGameId(42L, "quiz"))
            .thenReturn(0L, 1L, 2L);

        MinigamePlayAttemptService.PlayLimit first = service.consumeAttempt("player", "quiz");
        MinigamePlayAttemptService.PlayLimit second = service.consumeAttempt("player", "quiz");
        MinigamePlayAttemptService.PlayLimit exhausted = service.consumeAttempt("player", "quiz");

        assertEquals(1, first.remaining());
        org.junit.jupiter.api.Assertions.assertTrue(first.allowed());
        assertEquals(0, second.remaining());
        org.junit.jupiter.api.Assertions.assertTrue(second.allowed());
        assertEquals(2, exhausted.used());
        assertEquals(0, exhausted.remaining());
        org.junit.jupiter.api.Assertions.assertFalse(exhausted.allowed());
        verify(attemptRepository, org.mockito.Mockito.times(2)).save(any(MinigamePlayAttempt.class));
    }

    @Test
    void tracksAttemptsSeparatelyForEachGame() {
        when(attemptRepository.countByUserIdAndGameId(42L, "lucky_wheel")).thenReturn(0L);

        MinigamePlayAttemptService.PlayLimit limit = service.consumeAttempt("player", "lucky_wheel");

        assertEquals(1, limit.used());
        assertEquals(1, limit.remaining());
        verify(attemptRepository, never()).countByUserIdAndGameId(42L, "quiz");
    }
}

package finance.service;

import finance.model.User;
import finance.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    @TempDir
    Path tempDir;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(new StorageService(tempDir.toString()));
    }

    @Test
    void registerAndLogin() {
        authService.register("alice", "pass123");
        User user = authService.login("alice", "pass123");
        assertEquals("alice", user.getLogin());
    }

    @Test
    void duplicateLoginRejected() {
        authService.register("alice", "pass123");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> authService.register("alice", "other_pass"));
        assertTrue(e.getMessage().contains("уже существует"));
    }

    @Test
    void shortPasswordRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.register("bob", "123"));
    }

    @Test
    void invalidLoginCharactersRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.register("плохой логин!", "pass123"));
        assertThrows(IllegalArgumentException.class,
                () -> authService.register("  ", "pass123"));
    }

    @Test
    void wrongPasswordRejected() {
        authService.register("alice", "pass123");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> authService.login("alice", "wrong"));
        assertTrue(e.getMessage().contains("Неверный логин или пароль"));
    }

    @Test
    void unknownUserRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.login("ghost", "pass123"));
    }

    @Test
    void usersSurviveRestart() {
        authService.register("alice", "pass123");
        // новый экземпляр сервиса поверх той же папки — имитация перезапуска
        AuthService reloaded = new AuthService(new StorageService(tempDir.toString()));
        assertDoesNotThrow(() -> reloaded.login("alice", "pass123"));
    }
}

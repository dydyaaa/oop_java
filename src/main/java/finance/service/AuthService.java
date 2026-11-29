package finance.service;

import finance.model.User;
import finance.storage.StorageService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

public class AuthService {

    private final Map<String, User> users;
    private final StorageService storage;

    public AuthService(StorageService storage) {
        this.storage = storage;
        this.users = storage.loadUsers();
    }

    public boolean userExists(String login) {
        return users.containsKey(login);
    }

    public void register(String login, String password) {
        validateLogin(login);
        if (password == null || password.length() < 4) {
            throw new IllegalArgumentException("Пароль должен содержать минимум 4 символа.");
        }
        if (users.containsKey(login)) {
            throw new IllegalArgumentException("Пользователь с логином '" + login + "' уже существует.");
        }
        users.put(login, new User(login, hash(password)));
        storage.saveUsers(users);
    }

    public User login(String login, String password) {
        User user = users.get(login);
        if (user == null || !user.getPasswordHash().equals(hash(password))) {
            throw new IllegalArgumentException("Неверный логин или пароль.");
        }
        return user;
    }

    private void validateLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Логин не может быть пустым.");
        }
        if (!login.matches("[A-Za-z0-9_.\\-]+")) {
            throw new IllegalArgumentException(
                    "Логин может содержать только латинские буквы, цифры, '_', '-', '.'.");
        }
    }

    private String hash(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(("finance-app-salt:" + password)
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }
}

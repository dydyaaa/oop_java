package finance.storage;

import finance.model.User;
import finance.model.Wallet;

import java.util.Map;

public interface Storage {

    Map<String, User> loadUsers();

    void saveUsers(Map<String, User> users);

    Wallet loadWallet(String login);

    void saveWallet(String login, Wallet wallet);
}

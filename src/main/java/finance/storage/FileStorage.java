package finance.storage;

import finance.model.User;
import finance.model.Wallet;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.HashMap;
import java.util.Map;

public class FileStorage implements Storage {

    private final File dataDir;
    private final File usersFile;

    public FileStorage(String dataDirPath) {
        this.dataDir = new File(dataDirPath);
        this.usersFile = new File(dataDir, "users.dat");
        if (!dataDir.exists() && !dataDir.mkdirs()) {
            System.out.println("Не удалось создать каталог данных: " + dataDirPath);
        }
    }

    @Override
    public Map<String, User> loadUsers() {
        if (!usersFile.exists()) {
            return new HashMap<>();
        }
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(usersFile))) {
            Object obj = in.readObject();
            Map<String, User> result = new HashMap<>();
            if (obj instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (entry.getKey() instanceof String key
                            && entry.getValue() instanceof User user) {
                        result.put(key, user);
                    }
                }
            }
            return result;
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Не удалось прочитать реестр пользователей: " + e.getMessage());
            return new HashMap<>();
        }
    }

    @Override
    public void saveUsers(Map<String, User> users) {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(usersFile))) {
            out.writeObject(users);
        } catch (IOException e) {
            System.out.println("Не удалось сохранить реестр пользователей: " + e.getMessage());
        }
    }

    @Override
    public Wallet loadWallet(String login) {
        File file = walletFile(login);
        if (!file.exists()) {
            return new Wallet();
        }
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
            return (Wallet) in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Не удалось загрузить кошелёк: " + e.getMessage()
                    + ". Создан новый пустой кошелёк.");
            return new Wallet();
        }
    }

    @Override
    public void saveWallet(String login, Wallet wallet) {
        try (ObjectOutputStream out =
                     new ObjectOutputStream(new FileOutputStream(walletFile(login)))) {
            out.writeObject(wallet);
        } catch (IOException e) {
            System.out.println("Не удалось сохранить кошелёк: " + e.getMessage());
        }
    }

    private File walletFile(String login) {
        return new File(dataDir, "wallet_" + login + ".dat");
    }
}

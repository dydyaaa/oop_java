package finance.storage;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void walletRoundtripPreservesTransactionsAndBudgets() {
        FileStorage storage = new FileStorage(tempDir.toString());

        Wallet wallet = new Wallet();
        wallet.addTransaction(new Transaction(TransactionType.INCOME, "зарплата", 100_000, ""));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "еда", 8_000, "продукты"));
        wallet.setBudget("еда", 20_000);
        storage.saveWallet("alice", wallet);

        Wallet loaded = new FileStorage(tempDir.toString()).loadWallet("alice");

        assertEquals(2, loaded.getTransactions().size());
        assertEquals(92_000, loaded.balance(), 0.001);
        assertEquals(8_000, loaded.totalByCategory(TransactionType.EXPENSE, "еда"), 0.001);
        assertTrue(loaded.hasBudget("еда"));
        assertEquals(20_000, loaded.getBudget("еда"), 0.001);
    }

    @Test
    void missingWalletLoadsAsEmpty() {
        FileStorage storage = new FileStorage(tempDir.toString());
        Wallet wallet = storage.loadWallet("ghost");

        assertTrue(wallet.getTransactions().isEmpty());
        assertEquals(0, wallet.balance(), 0.001);
    }

    @Test
    void differentUsersHaveSeparateWallets() {
        FileStorage storage = new FileStorage(tempDir.toString());

        Wallet aliceWallet = new Wallet();
        aliceWallet.addTransaction(new Transaction(TransactionType.INCOME, "зарплата", 1000, ""));
        storage.saveWallet("alice", aliceWallet);

        Wallet bobWallet = new Wallet();
        bobWallet.addTransaction(new Transaction(TransactionType.INCOME, "подарок", 500, ""));
        storage.saveWallet("bob", bobWallet);

        assertEquals(1000, storage.loadWallet("alice").balance(), 0.001);
        assertEquals(500, storage.loadWallet("bob").balance(), 0.001);
    }
}

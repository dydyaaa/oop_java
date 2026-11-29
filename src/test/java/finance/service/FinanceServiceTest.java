package finance.service;

import finance.model.TransactionType;
import finance.model.Wallet;
import finance.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinanceServiceTest {

    @TempDir
    Path tempDir;

    private FinanceService financeService;
    private AuthService authService;
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        StorageService storage = new StorageService(tempDir.toString());
        authService = new AuthService(storage);
        financeService = new FinanceService(storage, authService);
        wallet = new Wallet();
    }

    @Test
    void expenseBeyondBudgetTriggersAlert() {
        wallet.setBudget("еда", 10_000);
        List<String> alerts = financeService.addExpense(wallet, "еда", 12_000, "");

        assertTrue(alerts.stream().anyMatch(a -> a.contains("превышен бюджет")
                && a.contains("еда")));
    }

    @Test
    void expenseAtEightyPercentTriggersWarning() {
        financeService.addIncome(wallet, "зарплата", 100_000, "");
        wallet.setBudget("еда", 10_000);
        List<String> alerts = financeService.addExpense(wallet, "еда", 8_500, "");

        assertTrue(alerts.stream().anyMatch(a -> a.contains("85%")));
        assertTrue(alerts.stream().noneMatch(a -> a.contains("превышен бюджет")));
    }

    @Test
    void expenseWithoutBudgetGivesNoBudgetAlert() {
        financeService.addIncome(wallet, "зарплата", 100_000, "");
        List<String> alerts = financeService.addExpense(wallet, "еда", 5_000, "");
        assertTrue(alerts.isEmpty());
    }

    @Test
    void expensesAboveIncomeTriggerAlert() {
        financeService.addIncome(wallet, "зарплата", 5_000, "");
        List<String> alerts = financeService.addExpense(wallet, "еда", 7_000, "");

        assertTrue(alerts.stream().anyMatch(a -> a.contains("расходы превысили доходы")));
    }

    @Test
    void invalidAmountsAndCategoriesRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> financeService.addExpense(wallet, "еда", -100, ""));
        assertThrows(IllegalArgumentException.class,
                () -> financeService.addIncome(wallet, "зарплата", 0, ""));
        assertThrows(IllegalArgumentException.class,
                () -> financeService.addExpense(wallet, "  ", 100, ""));
    }

    @Test
    void transferRecordsExpenseForSenderAndIncomeForRecipient() {
        authService.register("bob", "pass123");
        financeService.addIncome(wallet, "зарплата", 10_000, "");

        List<String> alerts = financeService.transfer(wallet, "alice", "bob", 3_000, "долг");

        // у отправителя — расход
        assertEquals(3_000, wallet.totalByCategory(TransactionType.EXPENSE,
                FinanceService.TRANSFER_CATEGORY), 0.001);
        assertEquals(7_000, wallet.balance(), 0.001);
        assertTrue(alerts.isEmpty());

        // у получателя — доход, виден после загрузки его кошелька
        Wallet recipientWallet = new StorageService(tempDir.toString()).loadWallet("bob");
        assertEquals(3_000, recipientWallet.totalByCategory(TransactionType.INCOME,
                FinanceService.TRANSFER_CATEGORY), 0.001);
        assertEquals("alice", recipientWallet.getTransactions().getFirst().getCounterparty());
    }

    @Test
    void transferToUnknownUserRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer(wallet, "alice", "ghost", 100, ""));
    }

    @Test
    void transferToSelfRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer(wallet, "alice", "alice", 100, ""));
    }

    @Test
    void transferBeyondTransferBudgetTriggersAlert() {
        authService.register("bob", "pass123");
        financeService.addIncome(wallet, "зарплата", 100_000, "");
        wallet.setBudget(FinanceService.TRANSFER_CATEGORY, 1_000);

        List<String> alerts = financeService.transfer(wallet, "alice", "bob", 2_000, "");

        assertTrue(alerts.stream().anyMatch(a -> a.contains("превышен бюджет")));
    }
}

package finance.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletTest {

    private Wallet wallet;

    @BeforeEach
    void setUp() {
        wallet = new Wallet();
        wallet.addTransaction(new Transaction(TransactionType.INCOME, "зарплата", 100_000, ""));
        wallet.addTransaction(new Transaction(TransactionType.INCOME, "подработка", 15_000, ""));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "еда", 8_000, ""));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "Еда", 2_000, ""));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "транспорт", 2_500, ""));
    }

    @Test
    void totalIncomeAndExpense() {
        assertEquals(115_000, wallet.total(TransactionType.INCOME), 0.001);
        assertEquals(12_500, wallet.total(TransactionType.EXPENSE), 0.001);
    }

    @Test
    void balanceIsIncomeMinusExpense() {
        assertEquals(102_500, wallet.balance(), 0.001);
    }

    @Test
    void totalByCategoryIsCaseInsensitive() {
        assertEquals(10_000, wallet.totalByCategory(TransactionType.EXPENSE, "ЕДА"), 0.001);
        assertEquals(10_000, wallet.totalByCategory(TransactionType.EXPENSE, " еда "), 0.001);
    }

    @Test
    void totalByCategoriesReportsUnknownOnes() {
        List<String> notFound = new ArrayList<>();
        double sum = wallet.totalByCategories(TransactionType.EXPENSE,
                List.of("еда", "транспорт", "неизвестная"), notFound);

        assertEquals(12_500, sum, 0.001);
        assertEquals(List.of("неизвестная"), notFound);
    }

    @Test
    void budgetSetGetRemove() {
        wallet.setBudget("Еда", 20_000);
        assertTrue(wallet.hasBudget("еда"));
        assertEquals(20_000, wallet.getBudget("еда"), 0.001);

        wallet.removeBudget("еда");
        assertFalse(wallet.hasBudget("еда"));
    }

    @Test
    void renameCategoryMovesTransactionsAndBudget() {
        wallet.setBudget("еда", 20_000);
        int updated = wallet.renameCategory("еда", "питание");

        assertEquals(2, updated);
        assertEquals(0, wallet.totalByCategory(TransactionType.EXPENSE, "еда"), 0.001);
        assertEquals(10_000, wallet.totalByCategory(TransactionType.EXPENSE, "питание"), 0.001);
        assertTrue(wallet.hasBudget("питание"));
        assertFalse(wallet.hasBudget("еда"));
    }

    @Test
    void renameIntoExistingCategoryMergesAndKeepsHigherBudget() {
        wallet.setBudget("еда", 20_000);
        wallet.setBudget("транспорт", 30_000);
        wallet.renameCategory("еда", "транспорт");

        assertEquals(12_500, wallet.totalByCategory(TransactionType.EXPENSE, "транспорт"), 0.001);
        assertEquals(30_000, wallet.getBudget("транспорт"), 0.001);
    }

    @Test
    void deleteCategoryRemovesTransactionsAndBudget() {
        wallet.setBudget("еда", 20_000);
        int removed = wallet.deleteCategory("Еда");

        assertEquals(2, removed);
        assertFalse(wallet.hasAnyTransactions("еда"));
        assertFalse(wallet.hasBudget("еда"));
        assertEquals(3, wallet.getTransactions().size());
    }

    @Test
    void categoriesOfListsUniqueNormalizedNames() {
        assertEquals(List.of("зарплата", "подработка"),
                wallet.categoriesOf(TransactionType.INCOME));
        assertEquals(List.of("еда", "транспорт"),
                wallet.categoriesOf(TransactionType.EXPENSE));
    }
}

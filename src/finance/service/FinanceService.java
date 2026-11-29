package finance.service;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import finance.storage.StorageService;

import java.util.ArrayList;
import java.util.List;

public class FinanceService {

    public static final String TRANSFER_CATEGORY = "переводы";

    private final StorageService storage;
    private final AuthService authService;

    public FinanceService(StorageService storage, AuthService authService) {
        this.storage = storage;
        this.authService = authService;
    }

    public List<String> addIncome(Wallet wallet, String category, double amount, String note) {
        validateAmount(amount);
        validateCategory(category);
        wallet.addTransaction(new Transaction(TransactionType.INCOME,
                Wallet.normalizeCategory(category), amount, note));
        return checkNegativeBalance(wallet);
    }

    public List<String> addExpense(Wallet wallet, String category, double amount, String note) {
        validateAmount(amount);
        validateCategory(category);
        String key = Wallet.normalizeCategory(category);
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, key, amount, note));

        List<String> alerts = new ArrayList<>();
        if (wallet.hasBudget(key)) {
            double limit = wallet.getBudget(key);
            double spent = wallet.totalByCategory(TransactionType.EXPENSE, key);
            if (spent > limit) {
                alerts.add(String.format(
                        "ВНИМАНИЕ: превышен бюджет по категории '%s'! Потрачено %.2f из %.2f (перерасход %.2f).",
                        key, spent, limit, spent - limit));
            } else if (spent >= limit * 0.8) {
                alerts.add(String.format(
                        "Предупреждение: по категории '%s' израсходовано %.0f%% бюджета (%.2f из %.2f).",
                        key, spent / limit * 100, spent, limit));
            }
        }
        alerts.addAll(checkNegativeBalance(wallet));
        return alerts;
    }

    public List<String> transfer(Wallet senderWallet, String senderLogin,
                                 String recipientLogin, double amount, String note) {
        validateAmount(amount);
        if (recipientLogin.equalsIgnoreCase(senderLogin)) {
            throw new IllegalArgumentException("Нельзя перевести деньги самому себе.");
        }
        if (!authService.userExists(recipientLogin)) {
            throw new IllegalArgumentException(
                    "Пользователь с логином '" + recipientLogin + "' не найден.");
        }

        senderWallet.addTransaction(new Transaction(TransactionType.EXPENSE,
                TRANSFER_CATEGORY, amount, note, recipientLogin));

        Wallet recipientWallet = storage.loadWallet(recipientLogin);
        recipientWallet.addTransaction(new Transaction(TransactionType.INCOME,
                TRANSFER_CATEGORY, amount, note, senderLogin));
        storage.saveWallet(recipientLogin, recipientWallet);

        List<String> alerts = new ArrayList<>();
        if (senderWallet.hasBudget(TRANSFER_CATEGORY)) {
            double limit = senderWallet.getBudget(TRANSFER_CATEGORY);
            double spent = senderWallet.totalByCategory(TransactionType.EXPENSE, TRANSFER_CATEGORY);
            if (spent > limit) {
                alerts.add(String.format(
                        "ВНИМАНИЕ: превышен бюджет по категории '%s'! Потрачено %.2f из %.2f.",
                        TRANSFER_CATEGORY, spent, limit));
            }
        }
        alerts.addAll(checkNegativeBalance(senderWallet));
        return alerts;
    }

    private List<String> checkNegativeBalance(Wallet wallet) {
        List<String> alerts = new ArrayList<>();
        double income = wallet.total(TransactionType.INCOME);
        double expense = wallet.total(TransactionType.EXPENSE);
        if (expense > income) {
            alerts.add(String.format(
                    "ВНИМАНИЕ: расходы превысили доходы! Расходы: %.2f, доходы: %.2f, баланс: %.2f.",
                    expense, income, income - expense));
        }
        return alerts;
    }

    public void validateAmount(double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительным числом.");
        }
    }

    public void validateCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Категория не может быть пустой.");
        }
    }
}

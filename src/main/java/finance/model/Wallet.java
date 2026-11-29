package finance.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Wallet implements Serializable {

    private final List<Transaction> transactions = new ArrayList<>();
    private final Map<String, Double> budgets = new LinkedHashMap<>();

    public static String normalizeCategory(String category) {
        return category == null ? "" : category.trim().toLowerCase();
    }

    public void addTransaction(Transaction transaction) {
        transactions.add(transaction);
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    public void setBudget(String category, double limit) {
        budgets.put(normalizeCategory(category), limit);
    }

    public boolean hasBudget(String category) {
        return budgets.containsKey(normalizeCategory(category));
    }

    public Double getBudget(String category) {
        return budgets.get(normalizeCategory(category));
    }

    public Map<String, Double> getBudgets() {
        return Collections.unmodifiableMap(budgets);
    }

    public void removeBudget(String category) {
        budgets.remove(normalizeCategory(category));
    }

    public boolean hasAnyTransactions(String category) {
        String key = normalizeCategory(category);
        for (Transaction t : transactions) {
            if (normalizeCategory(t.getCategory()).equals(key)) {
                return true;
            }
        }
        return false;
    }

    public int renameCategory(String from, String to) {
        String oldKey = normalizeCategory(from);
        String newKey = normalizeCategory(to);
        int updated = 0;
        for (Transaction t : transactions) {
            if (normalizeCategory(t.getCategory()).equals(oldKey)) {
                t.setCategory(newKey);
                updated++;
            }
        }
        Double budget = budgets.remove(oldKey);
        if (budget != null) {
            budgets.merge(newKey, budget, Math::max);
        }
        return updated;
    }

    public int deleteCategory(String category) {
        String key = normalizeCategory(category);
        int before = transactions.size();
        transactions.removeIf(t -> normalizeCategory(t.getCategory()).equals(key));
        budgets.remove(key);
        return before - transactions.size();
    }

    public double total(TransactionType type) {
        double sum = 0;
        for (Transaction t : transactions) {
            if (t.getType() == type) {
                sum += t.getAmount();
            }
        }
        return sum;
    }

    public double totalByCategory(TransactionType type, String category) {
        String key = normalizeCategory(category);
        double sum = 0;
        for (Transaction t : transactions) {
            if (t.getType() == type && normalizeCategory(t.getCategory()).equals(key)) {
                sum += t.getAmount();
            }
        }
        return sum;
    }

    public double totalByCategories(TransactionType type, Collection<String> categories,
                                    List<String> notFound) {
        double sum = 0;
        for (String category : categories) {
            double part = totalByCategory(type, category);
            if (part == 0 && !hasTransactionsIn(type, category)) {
                notFound.add(category.trim());
            }
            sum += part;
        }
        return sum;
    }

    public boolean hasTransactionsIn(TransactionType type, String category) {
        String key = normalizeCategory(category);
        for (Transaction t : transactions) {
            if (t.getType() == type && normalizeCategory(t.getCategory()).equals(key)) {
                return true;
            }
        }
        return false;
    }

    public List<String> categoriesOf(TransactionType type) {
        List<String> result = new ArrayList<>();
        for (Transaction t : transactions) {
            if (t.getType() == type) {
                String key = normalizeCategory(t.getCategory());
                if (!result.contains(key)) {
                    result.add(key);
                }
            }
        }
        return result;
    }

    public double balance() {
        return total(TransactionType.INCOME) - total(TransactionType.EXPENSE);
    }
}

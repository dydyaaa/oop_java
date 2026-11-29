package finance.app;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.User;
import finance.model.Wallet;
import finance.service.AuthService;
import finance.service.CsvService;
import finance.service.FinanceService;
import finance.storage.StorageService;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class FinanceApp {

    private final Scanner scanner = new Scanner(System.in);
    private final AuthService authService;
    private final FinanceService financeService;
    private final CsvService csvService;
    private final StorageService storage;

    private User currentUser;
    private Wallet currentWallet;

    public FinanceApp(AuthService authService, FinanceService financeService,
                      CsvService csvService, StorageService storage) {
        this.authService = authService;
        this.financeService = financeService;
        this.csvService = csvService;
        this.storage = storage;
    }

    public void run() {
        System.out.println("=== Менеджер личных финансов ===");
        System.out.println("Введите 'help' для списка команд.");
        boolean running = true;
        while (running) {
            System.out.print(currentUser == null
                    ? "\n(не авторизован) > "
                    : "\n(" + currentUser.getLogin() + ") > ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            try {
                running = dispatch(line);
            } catch (IllegalArgumentException e) {
                System.out.println("Ошибка: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("Непредвиденная ошибка: " + e.getMessage());
            }
        }
        logoutAndSave();
        System.out.println("Данные сохранены. До свидания!");
    }

    private boolean dispatch(String line) {
        String[] parts = line.split("\\s+");
        String command = parts[0].toLowerCase();

        if (currentUser == null) {
            return switch (command) {
                case "register" -> { register(parts); yield true; }
                case "login" -> { login(parts); yield true; }
                case "help" -> { printHelpGuest(); yield true; }
                case "exit", "quit" -> false;
                default -> {
                    System.out.println("Неизвестная команда. Сначала войдите ('login') "
                            + "или зарегистрируйтесь ('register'). 'help' — справка.");
                    yield true;
                }
            };
        }

        return switch (command) {
            case "income" -> { addOperation(TransactionType.INCOME, parts, line); yield true; }
            case "expense" -> { addOperation(TransactionType.EXPENSE, parts, line); yield true; }
            case "budget" -> { handleBudget(parts); yield true; }
            case "category" -> { handleCategory(parts); yield true; }
            case "categories" -> { printCategories(); yield true; }
            case "transfer" -> { transfer(parts, line); yield true; }
            case "stats" -> { printStats(parts); yield true; }
            case "history" -> { printHistory(parts); yield true; }
            case "export" -> { handleExport(parts); yield true; }
            case "import" -> { importCsv(parts); yield true; }
            case "balance" -> { System.out.printf("Баланс: %.2f%n", currentWallet.balance()); yield true; }
            case "logout" -> { logoutAndSave(); yield true; }
            case "help" -> { printHelpUser(); yield true; }
            case "exit", "quit" -> false;
            default -> {
                System.out.println("Неизвестная команда '" + command + "'. 'help' — справка.");
                yield true;
            }
        };
    }

    private void register(String[] parts) {
        requireArgs(parts, 3, "register <логин> <пароль>");
        authService.register(parts[1], parts[2]);
        System.out.println("Пользователь '" + parts[1] + "' зарегистрирован. "
                + "Войдите командой: login " + parts[1] + " <пароль>");
    }

    private void login(String[] parts) {
        requireArgs(parts, 3, "login <логин> <пароль>");
        User user = authService.login(parts[1], parts[2]);
        currentUser = user;
        currentWallet = storage.loadWallet(user.getLogin());
        System.out.println("Добро пожаловать, " + user.getLogin() + "! "
                + "Данные кошелька загружены.");
    }

    private void logoutAndSave() {
        if (currentUser != null && currentWallet != null) {
            storage.saveWallet(currentUser.getLogin(), currentWallet);
            System.out.println("Кошелёк пользователя '" + currentUser.getLogin() + "' сохранён.");
        }
        currentUser = null;
        currentWallet = null;
    }

    private void addOperation(TransactionType type, String[] parts, String rawLine) {
        requireArgs(parts, 3, (type == TransactionType.INCOME ? "income" : "expense")
                + " <сумма> <категория> [заметка]");
        double amount = parseAmount(parts[1]);
        String category = parts[2];
        String note = extractNote(rawLine);

        List<String> alerts = type == TransactionType.INCOME
                ? financeService.addIncome(currentWallet, category, amount, note)
                : financeService.addExpense(currentWallet, category, amount, note);

        System.out.printf("%s добавлен: %.2f (%s)%n",
                type == TransactionType.INCOME ? "Доход" : "Расход", amount,
                Wallet.normalizeCategory(category));
        alerts.forEach(System.out::println);
    }

    private void handleBudget(String[] parts) {
        if (parts.length >= 2 && parts[1].equalsIgnoreCase("remove")) {
            requireArgs(parts, 3, "budget remove <категория>");
            String category = Wallet.normalizeCategory(parts[2]);
            if (!currentWallet.hasBudget(category)) {
                throw new IllegalArgumentException(
                        "По категории '" + category + "' бюджет не установлен.");
            }
            currentWallet.removeBudget(category);
            System.out.println("Бюджет по категории '" + category + "' удалён.");
            return;
        }
        setBudget(parts);
    }

    private void setBudget(String[] parts) {
        requireArgs(parts, 3, "budget <категория> <лимит>");
        double limit = parseAmount(parts[2]);
        financeService.validateAmount(limit);
        String category = Wallet.normalizeCategory(parts[1]);
        currentWallet.setBudget(category, limit);
        System.out.printf("Бюджет по категории '%s' установлен: %.2f%n", category, limit);

        double spent = currentWallet.totalByCategory(TransactionType.EXPENSE, category);
        if (spent > limit) {
            System.out.printf("ВНИМАНИЕ: по категории '%s' уже потрачено %.2f — "
                    + "бюджет превышен на %.2f.%n", category, spent, spent - limit);
        }
    }

    private void handleCategory(String[] parts) {
        requireArgs(parts, 2, "category <rename|delete> ...");
        switch (parts[1].toLowerCase()) {
            case "rename" -> renameCategory(parts);
            case "delete" -> deleteCategory(parts);
            default -> throw new IllegalArgumentException(
                    "Неизвестная подкоманда '" + parts[1] + "'. Использование: category rename|delete");
        }
    }

    private void renameCategory(String[] parts) {
        requireArgs(parts, 4, "category rename <старое_имя> <новое_имя>");
        String from = Wallet.normalizeCategory(parts[2]);
        String to = Wallet.normalizeCategory(parts[3]);
        financeService.validateCategory(to);

        if (from.equals(to)) {
            throw new IllegalArgumentException("Новое имя совпадает со старым.");
        }
        boolean exists = currentWallet.hasAnyTransactions(from) || currentWallet.hasBudget(from);
        if (!exists) {
            throw new IllegalArgumentException("Категория '" + from + "' не найдена.");
        }
        if (currentWallet.hasAnyTransactions(to)) {
            System.out.println("Внимание: категория '" + to + "' уже существует — операции будут объединены.");
        }
        int updated = currentWallet.renameCategory(from, to);
        System.out.printf("Категория '%s' переименована в '%s' (обновлено операций: %d, бюджет перенесён).%n",
                from, to, updated);
    }

    private void deleteCategory(String[] parts) {
        requireArgs(parts, 3, "category delete <категория> [--force]");
        String category = Wallet.normalizeCategory(parts[2]);
        boolean hasBudget = currentWallet.hasBudget(category);
        boolean hasTransactions = currentWallet.hasAnyTransactions(category);

        if (!hasBudget && !hasTransactions) {
            throw new IllegalArgumentException("Категория '" + category + "' не найдена.");
        }
        boolean force = parts.length > 3 && parts[3].equalsIgnoreCase("--force");
        if (hasTransactions && !force) {
            int count = (int) currentWallet.getTransactions().stream()
                    .filter(t -> Wallet.normalizeCategory(t.getCategory()).equals(category))
                    .count();
            throw new IllegalArgumentException(String.format(
                    "В категории '%s' есть операции (%d шт.). "
                            + "Чтобы удалить их вместе с категорией: category delete %s --force",
                    category, count, category));
        }
        int removed = currentWallet.deleteCategory(category);
        System.out.printf("Категория '%s' удалена (удалено операций: %d%s).%n",
                category, removed, hasBudget ? ", бюджет снят" : "");
    }

    private void printCategories() {
        StringBuilder sb = new StringBuilder("=== Категории ===\n");
        List<String> all = new ArrayList<>(currentWallet.categoriesOf(TransactionType.INCOME));
        for (String c : currentWallet.categoriesOf(TransactionType.EXPENSE)) {
            if (!all.contains(c)) {
                all.add(c);
            }
        }
        for (String c : currentWallet.getBudgets().keySet()) {
            if (!all.contains(c)) {
                all.add(c);
            }
        }
        if (all.isEmpty()) {
            System.out.println("Категорий пока нет. Они создаются при добавлении операций.");
            return;
        }
        for (String category : all) {
            double inc = currentWallet.totalByCategory(TransactionType.INCOME, category);
            double exp = currentWallet.totalByCategory(TransactionType.EXPENSE, category);
            sb.append(String.format("  %-20s доходы %10.2f  расходы %10.2f", category, inc, exp));
            if (currentWallet.hasBudget(category)) {
                double limit = currentWallet.getBudget(category);
                sb.append(String.format("  бюджет %10.2f  остаток %10.2f%s",
                        limit, limit - exp, limit - exp < 0 ? " [ПРЕВЫШЕН!]" : ""));
            }
            sb.append('\n');
        }
        System.out.print(sb);
    }

    private void transfer(String[] parts, String rawLine) {
        requireArgs(parts, 3, "transfer <логин_получателя> <сумма> [заметка]");
        double amount = parseAmount(parts[2]);
        String note = extractNote(rawLine);
        List<String> alerts = financeService.transfer(currentWallet,
                currentUser.getLogin(), parts[1], amount, note);
        System.out.printf("Перевод %.2f пользователю '%s' выполнен.%n", amount, parts[1]);
        alerts.forEach(System.out::println);
    }

    private void printStats(String[] parts) {
        if (parts.length > 1) {
            printStatsForCategories(parts[1]);
            return;
        }
        System.out.print(buildFullReport());
    }

    private void printStatsForCategories(String categoriesArg) {
        List<String> categories = new ArrayList<>();
        for (String c : categoriesArg.split(",")) {
            if (!c.isBlank()) {
                categories.add(c.trim());
            }
        }
        if (categories.isEmpty()) {
            throw new IllegalArgumentException("Укажите категории через запятую: stats еда,транспорт");
        }

        List<String> notFoundIncome = new ArrayList<>();
        List<String> notFoundExpense = new ArrayList<>();
        double income = currentWallet.totalByCategories(TransactionType.INCOME, categories, notFoundIncome);
        double expense = currentWallet.totalByCategories(TransactionType.EXPENSE, categories, notFoundExpense);

        StringBuilder sb = new StringBuilder();
        sb.append("=== Статистика по категориям: ").append(String.join(", ", categories))
          .append(" ===\n");
        for (String category : categories) {
            double inc = currentWallet.totalByCategory(TransactionType.INCOME, category);
            double exp = currentWallet.totalByCategory(TransactionType.EXPENSE, category);
            String key = Wallet.normalizeCategory(category);
            sb.append(String.format("  %s: доходы %.2f, расходы %.2f", key, inc, exp));
            if (currentWallet.hasBudget(key)) {
                double limit = currentWallet.getBudget(key);
                sb.append(String.format(", бюджет %.2f, остаток %.2f", limit, limit - exp));
            }
            sb.append('\n');
        }
        sb.append(String.format("ИТОГО: доходы %.2f, расходы %.2f%n", income, expense));

        List<String> notFound = new ArrayList<>(notFoundIncome);
        notFound.retainAll(notFoundExpense);
        if (!notFound.isEmpty()) {
            sb.append("Категории не найдены (нет операций): ")
              .append(String.join(", ", notFound)).append('\n');
        }
        System.out.print(sb);
    }

    private String buildFullReport() {
        StringBuilder sb = new StringBuilder();
        double income = currentWallet.total(TransactionType.INCOME);
        double expense = currentWallet.total(TransactionType.EXPENSE);

        sb.append("========== Финансовая сводка (").append(currentUser.getLogin())
          .append(") ==========\n");
        sb.append(String.format("Общие доходы:  %.2f%n", income));
        sb.append(String.format("Общие расходы: %.2f%n", expense));
        sb.append(String.format("Баланс:        %.2f%n", currentWallet.balance()));

        sb.append("\n--- Доходы по категориям ---\n");
        appendCategoryLines(sb, TransactionType.INCOME);

        sb.append("\n--- Расходы по категориям ---\n");
        appendCategoryLines(sb, TransactionType.EXPENSE);

        sb.append("\n--- Бюджеты ---\n");
        Map<String, Double> budgets = currentWallet.getBudgets();
        if (budgets.isEmpty()) {
            sb.append("  Бюджеты не установлены.\n");
        } else {
            for (Map.Entry<String, Double> entry : budgets.entrySet()) {
                String category = entry.getKey();
                double limit = entry.getValue();
                double spent = currentWallet.totalByCategory(TransactionType.EXPENSE, category);
                double remaining = limit - spent;
                sb.append(String.format("  %s: потрачено %.2f из %.2f, остаток %.2f%s%n",
                        category, spent, limit, remaining,
                        remaining < 0 ? "  [ПРЕВЫШЕН!]" : ""));
            }
        }

        if (expense > income) {
            sb.append("\nВНИМАНИЕ: расходы превышают доходы!\n");
        }
        return sb.toString();
    }

    private void appendCategoryLines(StringBuilder sb, TransactionType type) {
        List<String> categories = currentWallet.categoriesOf(type);
        if (categories.isEmpty()) {
            sb.append("  Нет операций.\n");
            return;
        }
        for (String category : categories) {
            sb.append(String.format("  %s: %.2f%n", category,
                    currentWallet.totalByCategory(type, category)));
        }
    }

    private void printHistory(String[] parts) {
        List<Transaction> transactions = currentWallet.getTransactions();
        if (transactions.isEmpty()) {
            System.out.println("Операций пока нет.");
            return;
        }
        int limit = transactions.size();
        if (parts.length > 1) {
            try {
                limit = Math.min(limit, Integer.parseInt(parts[1]));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Количество должно быть целым числом: history [N]");
            }
        }
        System.out.println("=== Последние " + limit + " операций ===");
        List<Transaction> tail = transactions.subList(transactions.size() - limit, transactions.size());
        for (Transaction t : tail) {
            System.out.println("  " + t);
        }
    }

    private void handleExport(String[] parts) {
        if (parts.length >= 2 && parts[1].equalsIgnoreCase("csv")) {
            requireArgs(parts, 3, "export csv <файл>");
            exportCsv(parts[2]);
            return;
        }
        exportToFile(parts);
    }

    private void exportCsv(String fileName) {
        if (!fileName.endsWith(".csv")) {
            fileName += ".csv";
        }
        try {
            int count = csvService.exportToCsv(currentWallet,
                    java.nio.file.Path.of(fileName));
            System.out.printf("Экспортировано операций: %d → %s%n", count, fileName);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось записать файл: " + e.getMessage());
        }
    }

    private void importCsv(String[] parts) {
        requireArgs(parts, 3, "import csv <файл>");
        if (!parts[1].equalsIgnoreCase("csv")) {
            throw new IllegalArgumentException(
                    "Поддерживается только CSV: import csv <файл>");
        }
        try {
            CsvService.ImportResult result = csvService.importFromCsv(currentWallet,
                    java.nio.file.Path.of(parts[2]));
            System.out.printf("Импортировано операций: %d.%n", result.imported());
            for (String error : result.errors()) {
                System.out.println("  Пропущена " + error);
            }
            if (result.imported() > 0) {
                System.out.printf("Баланс после импорта: %.2f%n", currentWallet.balance());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать файл: " + e.getMessage());
        }
    }

    private void exportToFile(String[] parts) {
        requireArgs(parts, 2, "export <имя_файла>");
        String fileName = parts[1];
        if (!fileName.endsWith(".txt")) {
            fileName += ".txt";
        }
        try (PrintWriter writer = new PrintWriter(fileName, StandardCharsets.UTF_8)) {
            writer.print(buildFullReport());
            writer.println("\n--- История операций ---");
            for (Transaction t : currentWallet.getTransactions()) {
                writer.println(t);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось записать файл: " + e.getMessage());
        }
        System.out.println("Отчёт сохранён в файл: " + fileName);
    }

    private void requireArgs(String[] parts, int count, String usage) {
        if (parts.length < count) {
            throw new IllegalArgumentException("Неверный формат. Использование: " + usage);
        }
    }

    private double parseAmount(String raw) {
        try {
            return Double.parseDouble(raw.replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + raw + "' — не число. Введите сумму цифрами, например 1500 или 99.50");
        }
    }

    private String extractNote(String rawLine) {
        String[] tokens = rawLine.split("\\s+", 4);
        return tokens.length > 3 ? tokens[3] : "";
    }

    private void printHelpGuest() {
        System.out.println("""
                Команды:
                  register <логин> <пароль>  — регистрация
                  login <логин> <пароль>     — вход
                  exit                       — выход из приложения""");
    }

    private void printHelpUser() {
        System.out.println("""
                Команды:
                  income <сумма> <категория> [заметка]   — добавить доход
                  expense <сумма> <категория> [заметка]  — добавить расход
                  budget <категория> <лимит>             — установить бюджет на категорию расходов
                  budget remove <категория>              — удалить бюджет
                  categories                             — список категорий с суммами и бюджетами
                  category rename <старое> <новое>       — переименовать категорию
                  category delete <категория> [--force]  — удалить категорию (с операциями — только с --force)
                  transfer <логин> <сумма> [заметка]     — перевод другому пользователю
                  stats                                  — полная сводка (доходы, расходы, бюджеты)
                  stats <кат1,кат2,...>                  — статистика по выбранным категориям
                  history [N]                            — последние N операций
                  balance                                — текущий баланс
                  export <имя_файла>                     — сохранить отчёт в txt-файл
                  export csv <файл>                      — выгрузить операции в CSV
                  import csv <файл>                      — загрузить операции из CSV
                  logout                                 — выйти из аккаунта (данные сохранятся)
                  exit                                   — выход из приложения (данные сохранятся)""");
    }
}

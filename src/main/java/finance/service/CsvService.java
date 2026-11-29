package finance.service;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class CsvService {

    public static final String HEADER = "type;category;amount;dateTime;counterparty;note";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public record ImportResult(int imported, List<String> errors) {
    }
    public int exportToCsv(Wallet wallet, Path file) throws IOException {
        List<Transaction> transactions = wallet.getTransactions();
        try (PrintWriter writer = new PrintWriter(
                Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
            writer.println(HEADER);
            for (Transaction t : transactions) {
                writer.println(String.join(";",
                        t.getType().name(),
                        escape(t.getCategory()),
                        String.format(java.util.Locale.ROOT, "%.2f", t.getAmount()),
                        t.getDateTime().format(DATE_FORMAT),
                        escape(t.getCounterparty() == null ? "" : t.getCounterparty()),
                        escape(t.getNote())));
            }
        }
        return transactions.size();
    }

    public ImportResult importFromCsv(Wallet wallet, Path file) throws IOException {
        if (!Files.exists(file)) {
            throw new IllegalArgumentException("Файл не найден: " + file);
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<String> errors = new ArrayList<>();
        int imported = 0;

        int start = 0;
        if (!lines.isEmpty() && lines.getFirst().trim().equalsIgnoreCase(HEADER)) {
            start = 1; // пропускаем заголовок
        }

        for (int i = start; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            try {
                wallet.addTransaction(parseLine(line));
                imported++;
            } catch (IllegalArgumentException e) {
                errors.add("строка " + (i + 1) + ": " + e.getMessage());
            }
        }
        return new ImportResult(imported, errors);
    }

    private Transaction parseLine(String line) {
        List<String> fields = splitCsv(line);
        if (fields.size() < 3) {
            throw new IllegalArgumentException("ожидается минимум 3 поля (type;category;amount)");
        }

        TransactionType type;
        try {
            type = TransactionType.valueOf(fields.getFirst().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "неизвестный тип '" + fields.getFirst() + "' (ожидается INCOME или EXPENSE)");
        }

        String category = fields.get(1).trim();
        if (category.isEmpty()) {
            throw new IllegalArgumentException("пустая категория");
        }

        double amount;
        try {
            amount = Double.parseDouble(fields.get(2).trim().replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("сумма '" + fields.get(2) + "' — не число");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("сумма должна быть положительной");
        }

        LocalDateTime dateTime = LocalDateTime.now();
        if (fields.size() > 3 && !fields.get(3).isBlank()) {
            try {
                dateTime = LocalDateTime.parse(fields.get(3).trim(), DATE_FORMAT);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException(
                        "дата '" + fields.get(3) + "' не в формате yyyy-MM-dd HH:mm:ss");
            }
        }

        String counterparty = fields.size() > 4 && !fields.get(4).isBlank()
                ? fields.get(4).trim() : null;
        String note = fields.size() > 5 ? fields.get(5) : "";

        return new Transaction(type, Wallet.normalizeCategory(category), amount,
                note, counterparty, dateTime);
    }

    private String escape(String value) {
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /** Разбор CSV-строки с учётом кавычек. */
    private List<String> splitCsv(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ';') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }
}

package finance.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Transaction implements Serializable {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final TransactionType type;
    private final String category;
    private final double amount;
    private final String note;
    private final LocalDateTime dateTime;
    private final String counterparty;

    public Transaction(TransactionType type, String category, double amount, String note) {
        this(type, category, amount, note, null);
    }

    public Transaction(TransactionType type, String category, double amount,
                       String note, String counterparty) {
        this.type = type;
        this.category = category;
        this.amount = amount;
        this.note = note == null ? "" : note;
        this.counterparty = counterparty;
        this.dateTime = LocalDateTime.now();
    }

    public TransactionType getType() {
        return type;
    }

    public String getCategory() {
        return category;
    }

    public double getAmount() {
        return amount;
    }

    public String getNote() {
        return note;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public String getCounterparty() {
        return counterparty;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(dateTime.format(FORMATTER))
          .append(" | ").append(type == TransactionType.INCOME ? "ДОХОД " : "РАСХОД")
          .append(" | ").append(category)
          .append(" | ").append(String.format("%.2f", amount));
        if (counterparty != null) {
            sb.append(" | ").append(type == TransactionType.INCOME ? "от " : "-> ")
              .append(counterparty);
        }
        if (!note.isBlank()) {
            sb.append(" | ").append(note);
        }
        return sb.toString();
    }
}

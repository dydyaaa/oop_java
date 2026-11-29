package finance.service;

import finance.model.Transaction;
import finance.model.TransactionType;
import finance.model.Wallet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvServiceTest {

    @TempDir
    Path tempDir;

    private final CsvService csvService = new CsvService();
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        wallet = new Wallet();
    }

    @Test
    void exportImportRoundtripPreservesData() throws IOException {
        wallet.addTransaction(new Transaction(TransactionType.INCOME, "зарплата",
                50_000, "аванс; премия"));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "еда",
                3_000, "продукты \"фермерские\""));
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, "переводы",
                2_000, "долг", "bob"));

        Path file = tempDir.resolve("dump.csv");
        int exported = csvService.exportToCsv(wallet, file);
        assertEquals(3, exported);

        Wallet restored = new Wallet();
        CsvService.ImportResult result = csvService.importFromCsv(restored, file);

        assertEquals(3, result.imported());
        assertTrue(result.errors().isEmpty());
        assertEquals(wallet.total(TransactionType.INCOME),
                restored.total(TransactionType.INCOME), 0.001);
        assertEquals(wallet.total(TransactionType.EXPENSE),
                restored.total(TransactionType.EXPENSE), 0.001);

        // поля со спецсимволами пережили круговой путь
        Transaction first = restored.getTransactions().get(0);
        assertEquals("аванс; премия", first.getNote());
        Transaction last = restored.getTransactions().get(2);
        assertEquals("bob", last.getCounterparty());
        assertEquals("продукты \"фермерские\"",
                restored.getTransactions().get(1).getNote());
    }

    @Test
    void importWorksWithoutHeaderAndDate() throws IOException {
        Path file = tempDir.resolve("noheader.csv");
        Files.writeString(file, "INCOME;подарок;1500\nEXPENSE;кафе;700\n");

        CsvService.ImportResult result = csvService.importFromCsv(wallet, file);

        assertEquals(2, result.imported());
        assertEquals(800, wallet.balance(), 0.001);
    }

    @Test
    void brokenLinesAreSkippedWithLineNumbers() throws IOException {
        Path file = tempDir.resolve("bad.csv");
        Files.writeString(file, String.join("\n",
                CsvService.HEADER,
                "INCOME;зарплата;1000;;;",
                "BROKEN;x;100;;;",
                "EXPENSE;;50;;;",
                "EXPENSE;еда;-5;;;",
                "EXPENSE;еда;abc;;;",
                "INCOME;подарок;500;2024-01-15 10:30:00;;день рождения"));

        CsvService.ImportResult result = csvService.importFromCsv(wallet, file);

        assertEquals(2, result.imported());
        assertEquals(4, result.errors().size());
        assertTrue(result.errors().getFirst().contains("строка 3"));
        assertEquals(1_500, wallet.total(TransactionType.INCOME), 0.001);

        // дата из файла сохранена
        assertEquals(2024, wallet.getTransactions().get(1).getDateTime().getYear());
    }

    @Test
    void importOfMissingFileFails() {
        assertThrows(IllegalArgumentException.class,
                () -> csvService.importFromCsv(wallet, tempDir.resolve("ghost.csv")));
    }

    @Test
    void exportWritesHeaderAndUtf8() throws IOException {
        wallet.addTransaction(new Transaction(TransactionType.INCOME, "зарплата", 1000, ""));
        Path file = tempDir.resolve("out.csv");
        csvService.exportToCsv(wallet, file);

        List<String> lines = Files.readAllLines(file);
        assertEquals(CsvService.HEADER, lines.get(0));
        assertTrue(lines.get(1).contains("зарплата"));
    }
}

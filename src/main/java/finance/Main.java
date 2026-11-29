package finance;

import finance.app.FinanceApp;
import finance.service.AuthService;
import finance.service.CsvService;
import finance.service.FinanceService;
import finance.storage.FileStorage;
import finance.storage.Storage;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class Main {

    public static void main(String[] args) {
        System.setOut(new PrintStream(
                new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(
                new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));

        Storage storage = new FileStorage("data");
        AuthService authService = new AuthService(storage);
        FinanceService financeService = new FinanceService(storage, authService);
        CsvService csvService = new CsvService();
        new FinanceApp(authService, financeService, csvService, storage).run();
    }
}

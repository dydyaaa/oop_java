package finance;

import finance.service.CsvService;
import finance.app.FinanceApp;
import finance.service.AuthService;
import finance.service.FinanceService;
import finance.storage.StorageService;

public class Main {

    public static void main(String[] args) {
        StorageService storage = new StorageService("data");
        AuthService authService = new AuthService(storage);
        FinanceService financeService = new FinanceService(storage, authService);
        CsvService csvService = new CsvService();
        new FinanceApp(authService, financeService, csvService, storage).run();
    }
}

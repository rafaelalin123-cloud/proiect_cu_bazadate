package com.nutriai;

import com.nutriai.client.OpenFoodFactsClient;
import com.nutriai.db.Database;
import com.nutriai.db.ProductRepository;
import com.nutriai.db.UserRepository;
import com.nutriai.exception.StorageException;
import com.nutriai.service.AuthService;
import com.nutriai.service.NutritionService;
import com.nutriai.web.WebServer;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;

/** Punctul de intrare: deschide baza de date, porneste serverul web local si deschide pagina in browser. */
public class Main {

    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        // Baza de date SQLite: implicit ./data/nutriai.db (se poate schimba cu variabila NUTRIAI_DB).
        String dbPath = System.getenv("NUTRIAI_DB");
        if (dbPath == null || dbPath.isBlank()) {
            dbPath = "data/nutriai.db";
        }
        Database db;
        try {
            db = new Database(Path.of(dbPath));
        } catch (StorageException e) {
            System.out.println("[!] " + e.getMessage()
                    + (e.getCause() == null ? "" : " (" + e.getCause().getMessage() + ")"));
            System.out.println("    Aplicatia nu poate porni fara baza de date.");
            return;
        }

        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        NutritionService service = new NutritionService(new OpenFoodFactsClient(http));
        AuthService auth = new AuthService(new UserRepository(db));
        ProductRepository products = new ProductRepository(db);

        WebServer web = new WebServer(service, auth, products);
        try {
            URI uri = web.start();
            System.out.println("=== Asistent Nutritie (beta - Open Food Facts + SQLite) ===");
            System.out.println("Baza de date: " + db.getFile());
            System.out.println("Aplicatia ruleaza la: " + uri);
            System.out.println("Pentru a opri aplicatia, apasa butonul rosu Stop din IntelliJ.");
            openBrowser(uri);
        } catch (IOException e) {
            System.out.println("[!] Nu am putut porni serverul: " + e.getMessage());
        }
    }

    private static void openBrowser(URI uri) {
        try {
            if (!GraphicsEnvironment.isHeadless()
                    && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
                return;
            }
        } catch (IOException | RuntimeException ignored) {
            // cadem pe mesajul de mai jos
        }
        System.out.println("Deschide manual adresa de mai sus in browser.");
    }
}

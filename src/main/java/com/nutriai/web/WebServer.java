package com.nutriai.web;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.nutriai.db.ProductRepository;
import com.nutriai.db.ProductRepository.StoredProduct;
import com.nutriai.exception.ApiException;
import com.nutriai.exception.StorageException;
import com.nutriai.model.Account;
import com.nutriai.model.Product;
import com.nutriai.service.AuthService;
import com.nutriai.service.NutritionService;
import com.nutriai.web.SessionManager.Session;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Server web local (JDK built-in). Serveste pagina din resources/web/index.html si un API JSON.
 * Asculta doar pe localhost. Endpoint-urile protejate cer un cont autentificat (cookie de sesiune).
 */
public class WebServer {

    private static final int FIRST_PORT = 8080;
    private static final int LAST_PORT = 8090;
    private static final int MAX_BODY_BYTES = 1_000_000;
    private static final Gson GSON = new Gson();

    private final NutritionService service;
    private final AuthService auth;
    private final ProductRepository repo;
    private final SessionManager sessions = new SessionManager();

    private HttpServer server;
    private byte[] indexHtml;

    public WebServer(NutritionService service, AuthService auth, ProductRepository repo) {
        this.service = service;
        this.auth = auth;
        this.repo = repo;
    }

    @FunctionalInterface
    private interface Handler {
        JsonObject handle(HttpExchange ex, JsonObject request, Session session) throws ApiException, StorageException;
    }

    /** Porneste serverul pe primul port liber din 8080-8090 si intoarce adresa paginii. */
    public URI start() throws IOException {
        try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
            if (in == null) {
                throw new IOException("Fisierul resources/web/index.html lipseste din proiect.");
            }
            indexHtml = in.readAllBytes();
        }

        IOException last = null;
        int port = -1;
        for (int p = FIRST_PORT; p <= LAST_PORT; p++) {
            try {
                server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), p), 0);
                port = p;
                break;
            } catch (IOException e) {
                last = e;
            }
        }
        if (server == null) {
            throw new IOException("Nu am gasit un port liber intre " + FIRST_PORT + " si " + LAST_PORT + ".", last);
        }

        server.createContext("/", this::handleIndex);
        route("/api/me", "GET", false, this::me);
        route("/api/register", "POST", false, this::register);
        route("/api/login", "POST", false, this::login);
        route("/api/logout", "POST", false, this::logout);
        route("/api/search", "POST", true, this::search);
        route("/api/history", "GET", true, this::history);
        route("/api/history/add", "POST", true, this::historyAdd);
        route("/api/history/clear", "POST", true, this::historyClear);
        route("/api/favorites", "GET", true, this::favorites);
        route("/api/favorites/add", "POST", true, this::favoriteAdd);
        route("/api/favorites/remove", "POST", true, this::favoriteRemove);

        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        return URI.create("http://localhost:" + port + "/");
    }

    private void route(String path, String method, boolean authRequired, Handler handler) {
        server.createContext(path, ex -> api(ex, path, method, authRequired, handler));
    }

    // ---------- Pagina ----------

    private void handleIndex(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            if (!path.equals("/") && !path.equals("/index.html")) {
                byte[] nf = "Not found".getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(404, nf.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(nf);
                }
                return;
            }
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.sendResponseHeaders(200, indexHtml.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(indexHtml);
            }
        } finally {
            ex.close();
        }
    }

    // ---------- Infrastructura API ----------

    private void api(HttpExchange ex, String path, String method, boolean authRequired, Handler handler)
            throws IOException {
        try {
            if (!ex.getRequestURI().getPath().equals(path)) {
                send(ex, 404, error("Adresă inexistentă."));
                return;
            }
            if (!method.equals(ex.getRequestMethod())) {
                send(ex, 405, error("Metodă nepermisă."));
                return;
            }
            Session session = sessions.get(sessionToken(ex));
            if (authRequired && session == null) {
                send(ex, 401, error("Trebuie să te autentifici."));
                return;
            }
            JsonObject request = new JsonObject();
            if ("POST".equals(method)) {
                try {
                    String body = new String(ex.getRequestBody().readNBytes(MAX_BODY_BYTES), StandardCharsets.UTF_8);
                    request = JsonParser.parseString(body).getAsJsonObject();
                } catch (RuntimeException e) {
                    send(ex, 400, error("Cerere invalidă."));
                    return;
                }
            }
            send(ex, 200, handler.handle(ex, request, session));
        } catch (ApiException e) {
            send(ex, 200, error(e.getMessage()));
        } catch (StorageException e) {
            send(ex, 500, error("Eroare la baza de date: " + e.getMessage()));
        } catch (RuntimeException e) {
            send(ex, 500, error("Eroare internă: " + e.getMessage()));
        } finally {
            ex.close();
        }
    }

    private static String sessionToken(HttpExchange ex) {
        return SessionManager.tokenFromCookieHeader(ex.getRequestHeaders().getFirst("Cookie"));
    }

    // ---------- Conturi ----------

    private JsonObject me(HttpExchange ex, JsonObject req, Session s) {
        JsonObject o = ok();
        o.addProperty("loggedIn", s != null);
        if (s != null) {
            o.addProperty("username", s.username());
        }
        return o;
    }

    private JsonObject register(HttpExchange ex, JsonObject req, Session s) throws ApiException, StorageException {
        Account account = auth.register(str(req, "username"), rawStr(req, "password"));
        return startSession(ex, account);
    }

    private JsonObject login(HttpExchange ex, JsonObject req, Session s) throws ApiException, StorageException {
        Account account = auth.login(str(req, "username"), rawStr(req, "password"));
        return startSession(ex, account);
    }

    private JsonObject logout(HttpExchange ex, JsonObject req, Session s) {
        sessions.remove(sessionToken(ex));
        ex.getResponseHeaders().add("Set-Cookie", SessionManager.expiredCookie());
        return ok();
    }

    private JsonObject startSession(HttpExchange ex, Account account) {
        String token = sessions.create(account.id(), account.username());
        ex.getResponseHeaders().add("Set-Cookie", SessionManager.cookieFor(token));
        JsonObject o = ok();
        o.addProperty("loggedIn", true);
        o.addProperty("username", account.username());
        return o;
    }

    // ---------- Cautare ----------

    private JsonObject search(HttpExchange ex, JsonObject req, Session s) throws ApiException {
        String query = str(req, "query");
        if (query.isBlank()) {
            throw new ApiException("Introdu numele unui produs.");
        }
        List<Product> found = service.searchProducts(query);
        JsonArray array = new JsonArray();
        for (Product p : found) {
            array.add(productJson(p));
        }
        JsonObject o = ok();
        o.add("products", array);
        return o;
    }

    // ---------- Istoric si favorite ----------

    private JsonObject history(HttpExchange ex, JsonObject req, Session s) throws StorageException {
        return itemsJson(repo.history(s.userId()));
    }

    private JsonObject historyAdd(HttpExchange ex, JsonObject req, Session s) throws ApiException, StorageException {
        repo.addHistory(s.userId(), parseProduct(req));
        return ok();
    }

    private JsonObject historyClear(HttpExchange ex, JsonObject req, Session s) throws StorageException {
        repo.clearHistory(s.userId());
        return ok();
    }

    private JsonObject favorites(HttpExchange ex, JsonObject req, Session s) throws StorageException {
        return itemsJson(repo.favorites(s.userId()));
    }

    private JsonObject favoriteAdd(HttpExchange ex, JsonObject req, Session s) throws ApiException, StorageException {
        repo.addFavorite(s.userId(), parseProduct(req));
        return ok();
    }

    private JsonObject favoriteRemove(HttpExchange ex, JsonObject req, Session s)
            throws ApiException, StorageException {
        String name = str(req, "name");
        if (name.isBlank()) {
            throw new ApiException("Produs invalid.");
        }
        repo.removeFavorite(s.userId(), name, str(req, "brand"));
        return ok();
    }

    // ---------- Utilitare ----------

    private JsonObject itemsJson(List<StoredProduct> stored) {
        JsonArray items = new JsonArray();
        for (StoredProduct sp : stored) {
            JsonObject item = new JsonObject();
            item.addProperty("id", sp.id());
            item.addProperty("savedAt", sp.savedAt());
            item.add("product", productJson(sp.product()));
            items.add(item);
        }
        JsonObject o = ok();
        o.add("items", items);
        return o;
    }

    /** Produsul ca JSON, plus indicatorii "semafor". */
    private JsonObject productJson(Product p) {
        JsonObject o = GSON.toJsonTree(p).getAsJsonObject();
        o.add("indicators", GSON.toJsonTree(service.assess(p)));
        return o;
    }

    /** Citeste si valideaza produsul trimis de pagina. */
    private static Product parseProduct(JsonObject req) throws ApiException {
        JsonElement el = req.get("product");
        if (el == null || !el.isJsonObject()) {
            throw new ApiException("Produs lipsă sau invalid.");
        }
        try {
            Product p = GSON.fromJson(el, Product.class);
            if (p == null || p.name() == null || p.name().isBlank()) {
                throw new ApiException("Produs invalid.");
            }
            return new Product(nz(p.name()), nz(p.brand()), nz(p.quantity()), nz(p.servingSize()),
                    nz(p.nutriScore()), p.novaGroup(), nz(p.ingredients()), p.energyKcal(), p.proteins(),
                    p.fat(), p.saturatedFat(), p.carbs(), p.sugars(), p.fiber(), p.salt());
        } catch (JsonParseException e) {
            throw new ApiException("Produs invalid.");
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String str(JsonObject o, String key) {
        return rawStr(o, key).trim();
    }

    private static String rawStr(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) {
            return "";
        }
        return e.getAsString();
    }

    private static JsonObject ok() {
        JsonObject o = new JsonObject();
        o.addProperty("ok", true);
        return o;
    }

    private static JsonObject error(String message) {
        JsonObject o = new JsonObject();
        o.addProperty("ok", false);
        o.addProperty("error", message);
        return o;
    }

    private void send(HttpExchange ex, int status, JsonObject body) throws IOException {
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}

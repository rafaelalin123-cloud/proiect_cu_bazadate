package com.nutriai.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.nutriai.exception.ApiException;
import com.nutriai.model.Product;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Client pentru API-ul gratuit Open Food Facts (nu necesita cheie pentru citire). */
public class OpenFoodFactsClient {

    private static final String SEARCH_URL = "https://world.openfoodfacts.org/cgi/search.pl";
    private static final String FIELDS =
            "product_name,brands,quantity,serving_size,nutriscore_grade,nova_group,ingredients_text,nutriments";
    private static final String USER_AGENT = "NutriAI-Console/1.0 (proiect educational Java)";

    private final HttpClient http;

    public OpenFoodFactsClient(HttpClient http) {
        this.http = http;
    }

    /** Cauta produse dupa nume. Intoarce o lista (posibil goala). */
    public List<Product> search(String query, int limit) throws ApiException {
        String url = SEARCH_URL
                + "?search_terms=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&search_simple=1&action=process&json=1"
                + "&page_size=" + Math.max(limit * 2, 10)
                + "&fields=" + FIELDS;

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = sendWithRetry(request);

        if (response.statusCode() != 200) {
            throw new ApiException("Open Food Facts este momentan suprasolicitat sau indisponibil (cod HTTP "
                    + response.statusCode() + "). Incearca din nou peste cateva minute.");
        }

        List<Product> all = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            JsonArray products = root.has("products") && root.get("products").isJsonArray()
                    ? root.getAsJsonArray("products") : new JsonArray();
            for (JsonElement el : products) {
                if (!el.isJsonObject()) continue;
                Product p = parseProduct(el.getAsJsonObject());
                if (p != null) all.add(p);
            }
        } catch (JsonParseException | IllegalStateException e) {
            throw new ApiException("Raspuns neasteptat de la Open Food Facts (serviciul poate fi suprasolicitat).", e);
        }

        // Preferam produsele care au date nutritionale.
        List<Product> withData = all.stream().filter(Product::hasNutritionData).toList();
        List<Product> chosen = withData.isEmpty() ? all : withData;
        return chosen.size() > limit ? new ArrayList<>(chosen.subList(0, limit)) : chosen;
    }

    /** Reincearca de cateva ori cand serverul raspunde cu erori temporare (429, 502, 503, 504). */
    private HttpResponse<String> sendWithRetry(HttpRequest request) throws ApiException {
        final int maxAttempts = 4;
        for (int attempt = 1; ; attempt++) {
            try {
                HttpResponse<String> r = http.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int code = r.statusCode();
                boolean temporary = code == 429 || code == 502 || code == 503 || code == 504;
                if (temporary && attempt < maxAttempts) {
                    System.out.println("Open Food Facts este ocupat (cod " + code + "), reincerc ("
                            + attempt + "/" + (maxAttempts - 1) + ")...");
                    Thread.sleep(2000L * attempt);
                    continue;
                }
                return r;
            } catch (IOException e) {
                throw new ApiException("Nu m-am putut conecta la Open Food Facts. Verifica conexiunea la internet.", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiException("Cererea a fost intrerupta.", e);
            }
        }
    }

    private Product parseProduct(JsonObject o) {
        String name = str(o, "product_name");
        if (name.isBlank()) {
            return null;
        }
        JsonObject n = o.has("nutriments") && o.get("nutriments").isJsonObject()
                ? o.getAsJsonObject("nutriments") : new JsonObject();

        String grade = str(o, "nutriscore_grade");
        String nutriScore = grade.length() == 1 ? grade.toUpperCase() : "";

        Double nova = num(o, "nova_group");

        return new Product(
                name,
                str(o, "brands"),
                str(o, "quantity"),
                str(o, "serving_size"),
                nutriScore,
                nova == null ? null : nova.intValue(),
                str(o, "ingredients_text"),
                num(n, "energy-kcal_100g"),
                num(n, "proteins_100g"),
                num(n, "fat_100g"),
                num(n, "saturated-fat_100g"),
                num(n, "carbohydrates_100g"),
                num(n, "sugars_100g"),
                num(n, "fiber_100g"),
                num(n, "salt_100g"));
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) {
            return "";
        }
        return e.getAsString().trim();
    }

    private static Double num(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) {
            return null;
        }
        try {
            return e.getAsDouble();
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}

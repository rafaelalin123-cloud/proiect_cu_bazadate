package com.nutriai.service;

import com.nutriai.client.OpenFoodFactsClient;
import com.nutriai.exception.ApiException;
import com.nutriai.model.NutrientIndicator;
import com.nutriai.model.NutrientIndicator.Level;
import com.nutriai.model.Product;

import java.util.ArrayList;
import java.util.List;

/**
 * Logica aplicatiei: cauta produse in Open Food Facts si calculeaza indicatori de tip "semafor".
 * Pragurile (la 100 g, alimente solide) sunt cele folosite de ghidul britanic FSA pentru etichetarea "semafor".
 */
public class NutritionService {

    private static final int MAX_RESULTS = 5;

    private final OpenFoodFactsClient openFoodFacts;

    public NutritionService(OpenFoodFactsClient openFoodFacts) {
        this.openFoodFacts = openFoodFacts;
    }

    public List<Product> searchProducts(String query) throws ApiException {
        return openFoodFacts.search(query, MAX_RESULTS);
    }

    /** Evalueaza grasimile, grasimile saturate, zaharurile si sarea unui produs. */
    public List<NutrientIndicator> assess(Product p) {
        List<NutrientIndicator> list = new ArrayList<>();
        list.add(indicator("Grăsimi", p.fat(), 3.0, 17.5));
        list.add(indicator("Grăsimi saturate", p.saturatedFat(), 1.5, 5.0));
        list.add(indicator("Zaharuri", p.sugars(), 5.0, 22.5));
        list.add(indicator("Sare", p.salt(), 0.3, 1.5));
        return list;
    }

    private static NutrientIndicator indicator(String name, Double value, double lowMax, double highMin) {
        if (value == null) {
            return new NutrientIndicator(name, Level.UNKNOWN);
        }
        if (value <= lowMax) {
            return new NutrientIndicator(name, Level.LOW);
        }
        if (value > highMin) {
            return new NutrientIndicator(name, Level.HIGH);
        }
        return new NutrientIndicator(name, Level.MEDIUM);
    }
}

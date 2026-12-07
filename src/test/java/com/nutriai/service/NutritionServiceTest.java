package com.nutriai.service;

import com.nutriai.model.NutrientIndicator;
import com.nutriai.model.NutrientIndicator.Level;
import com.nutriai.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NutritionServiceTest {

    private NutritionService service;

    @BeforeEach
    void setUp() {
        // assess() nu foloseste clientul, deci nu avem nevoie de retea
        service = new NutritionService(null);
    }

    private static Product product(Double fat, Double saturatedFat, Double sugars, Double salt) {
        return new Product("Test", "Marca", "100 g", "30 g", "b", 3, "ingrediente",
                null, null, fat, saturatedFat, null, sugars, null, salt);
    }

    private static Level levelOf(List<NutrientIndicator> list, String nutrient) {
        return list.stream()
                .filter(i -> i.nutrient().equals(nutrient))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Lipseste indicatorul " + nutrient))
                .level();
    }

    @Test
    void assessReturnsFourIndicatorsInFixedOrder() {
        List<NutrientIndicator> result = service.assess(product(1.0, 1.0, 1.0, 0.1));

        assertEquals(4, result.size());
        assertEquals("Grăsimi", result.get(0).nutrient());
        assertEquals("Grăsimi saturate", result.get(1).nutrient());
        assertEquals("Zaharuri", result.get(2).nutrient());
        assertEquals("Sare", result.get(3).nutrient());
    }

    @Test
    void assessReturnsUnknownForEveryNutrientWhenDataIsMissing() {
        List<NutrientIndicator> result = service.assess(product(null, null, null, null));

        for (NutrientIndicator indicator : result) {
            assertEquals(Level.UNKNOWN, indicator.level(), indicator.nutrient());
        }
    }

    // Grasimi: LOW <= 3.0, HIGH > 17.5
    @ParameterizedTest
    @CsvSource({
            "0.0,  LOW",
            "3.0,  LOW",
            "3.1,  MEDIUM",
            "17.5, MEDIUM",
            "17.6, HIGH",
            "50.0, HIGH"
    })
    void fatThresholds(double value, Level expected) {
        assertEquals(expected, levelOf(service.assess(product(value, null, null, null)), "Grăsimi"));
    }

    // Grasimi saturate: LOW <= 1.5, HIGH > 5.0
    @ParameterizedTest
    @CsvSource({
            "0.0, LOW",
            "1.5, LOW",
            "1.6, MEDIUM",
            "5.0, MEDIUM",
            "5.1, HIGH",
            "20.0, HIGH"
    })
    void saturatedFatThresholds(double value, Level expected) {
        assertEquals(expected, levelOf(service.assess(product(null, value, null, null)), "Grăsimi saturate"));
    }

    // Zaharuri: LOW <= 5.0, HIGH > 22.5
    @ParameterizedTest
    @CsvSource({
            "0.0,  LOW",
            "5.0,  LOW",
            "5.1,  MEDIUM",
            "22.5, MEDIUM",
            "22.6, HIGH",
            "80.0, HIGH"
    })
    void sugarThresholds(double value, Level expected) {
        assertEquals(expected, levelOf(service.assess(product(null, null, value, null)), "Zaharuri"));
    }

    // Sare: LOW <= 0.3, HIGH > 1.5
    @ParameterizedTest
    @CsvSource({
            "0.0, LOW",
            "0.3, LOW",
            "0.4, MEDIUM",
            "1.5, MEDIUM",
            "1.6, HIGH",
            "10.0, HIGH"
    })
    void saltThresholds(double value, Level expected) {
        assertEquals(expected, levelOf(service.assess(product(null, null, null, value)), "Sare"));
    }

    @Test
    void nutrientsAreEvaluatedIndependently() {
        // grasimi mari, zaharuri mici, sare lipsa, grasimi saturate medii
        List<NutrientIndicator> result = service.assess(product(30.0, 3.0, 1.0, null));

        assertEquals(Level.HIGH, levelOf(result, "Grăsimi"));
        assertEquals(Level.MEDIUM, levelOf(result, "Grăsimi saturate"));
        assertEquals(Level.LOW, levelOf(result, "Zaharuri"));
        assertEquals(Level.UNKNOWN, levelOf(result, "Sare"));
    }
}
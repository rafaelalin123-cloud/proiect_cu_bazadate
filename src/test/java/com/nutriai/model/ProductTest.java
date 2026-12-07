package com.nutriai.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProductTest {

    /** Construieste un produs cu toate campurile null, in afara de cele date. */
    private static Product product(Double energyKcal, Double proteins, Double fat, Double carbs,
                                   Double saturatedFat, Double sugars, Double fiber, Double salt) {
        return new Product("Test", "Marca", "100 g", "30 g", "b", 3, "ingrediente",
                energyKcal, proteins, fat, saturatedFat, carbs, sugars, fiber, salt);
    }

    @Test
    void hasNutritionDataIsFalseWhenAllValuesAreNull() {
        assertFalse(product(null, null, null, null, null, null, null, null).hasNutritionData());
    }

    @Test
    void hasNutritionDataIsTrueWithOnlyEnergy() {
        assertTrue(product(250.0, null, null, null, null, null, null, null).hasNutritionData());
    }

    @Test
    void hasNutritionDataIsTrueWithOnlyProteins() {
        assertTrue(product(null, 8.0, null, null, null, null, null, null).hasNutritionData());
    }

    @Test
    void hasNutritionDataIsTrueWithOnlyFat() {
        assertTrue(product(null, null, 12.0, null, null, null, null, null).hasNutritionData());
    }

    @Test
    void hasNutritionDataIsTrueWithOnlyCarbs() {
        assertTrue(product(null, null, null, 40.0, null, null, null, null).hasNutritionData());
    }

    @Test
    void hasNutritionDataIgnoresSaturatedFatSugarsFiberAndSalt() {
        // aceste campuri nu intra in conditia din hasNutritionData
        assertFalse(product(null, null, null, null, 2.0, 5.0, 3.0, 0.8).hasNutritionData());
    }

    @Test
    void zeroValueCountsAsData() {
        // 0.0 nu este null, deci produsul are date nutritionale
        assertTrue(product(0.0, null, null, null, null, null, null, null).hasNutritionData());
    }

    @Test
    void recordExposesTheValuesItWasBuiltWith() {
        Product p = product(250.0, 8.0, 12.0, 40.0, 2.0, 5.0, 3.0, 0.8);
        assertEquals("Test", p.name());
        assertEquals("Marca", p.brand());
        assertEquals(3, p.novaGroup());
        assertEquals(250.0, p.energyKcal());
        assertEquals(0.8, p.salt());
    }
}
package com.nutriai.model;

/**
 * Un produs alimentar din Open Food Facts. Valorile nutritionale sunt la 100 g.
 * Campurile numerice sunt null cand datele lipsesc.
 */
public record Product(
        String name,
        String brand,
        String quantity,
        String servingSize,
        String nutriScore,
        Integer novaGroup,
        String ingredients,
        Double energyKcal,
        Double proteins,
        Double fat,
        Double saturatedFat,
        Double carbs,
        Double sugars,
        Double fiber,
        Double salt) {

    public boolean hasNutritionData() {
        return energyKcal != null || proteins != null || fat != null || carbs != null;
    }
}

package com.nutriai.model;

/** Indicator de tip "semafor" pentru un nutrient (scazut / mediu / ridicat). */
public record NutrientIndicator(String nutrient, Level level) {

    public enum Level { LOW, MEDIUM, HIGH, UNKNOWN }
}

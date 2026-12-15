package com.aiagentlab.benchmark.web.dto;

/** Un critère du duel. better : A, B ou EQUAL (pour la latence et les tokens, la plus petite valeur gagne). */
public record Criterion(String key, double valueA, double valueB, boolean lowerIsBetter, String better) {
}

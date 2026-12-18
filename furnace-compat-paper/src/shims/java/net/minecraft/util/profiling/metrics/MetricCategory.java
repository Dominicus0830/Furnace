package net.minecraft.util.profiling.metrics;

/** 프로파일러 차트 분류 shim. 상수(설명 인자 포함)와 순서는 명세가 정한다(바닐라와 같다). */
enum MetricCategory {

    private final String description;

    MetricCategory(String description) { this.description = description; }

    public String getDescription() { return description; }
}

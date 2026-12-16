package net.minecraft.advancements;

/** 발전 과제 달성 조건 묶음(Mojang 이름 shim, AdvancementHolder 의 값 형식 때문에 둔다). 바닐라처럼 문자열은 조건 목록의 문자열이다. */
record AdvancementRequirements {

    @Override
    public String toString() { return requirements().toString(); }
}

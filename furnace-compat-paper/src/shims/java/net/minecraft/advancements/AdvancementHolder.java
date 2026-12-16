package net.minecraft.advancements;

/**
 * 발전 과제 묶음(번호 + 내용, Mojang 이름 shim). 바닐라 레코드와 같다 — 같음·해시·문자열은 번호만 본다(바닐라와 같음), toBukkit 은 Paper 몸통을 복사한다.
 */
record AdvancementHolder {

    @Override
    public boolean equals(Object o) { return this == o || o instanceof AdvancementHolder h && id().equals(h.id()); }

    @Override
    public int hashCode() { return id().hashCode(); }

    @Override
    public String toString() { return id().toString(); }
}

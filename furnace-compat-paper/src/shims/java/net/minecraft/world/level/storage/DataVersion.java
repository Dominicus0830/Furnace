package net.minecraft.world.level.storage;

/** 데이터 판 번호와 계열(Mojang 이름 shim, N2b-6) — 1.21.6 부터 레코드다. 계열은 늘 "main". */
record DataVersion {

    public static final String MAIN_SERIES = "main";

    public boolean isSideSeries() { return !series.equals(MAIN_SERIES); }

    public boolean isCompatible(DataVersion other) { return series().equals(other.series()); }
}

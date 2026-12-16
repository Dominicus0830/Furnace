package net.minecraft.world.level.block.state.properties;

/** 블록 상태 속성 값(Mojang 이름 shim, N0). 상수 이름·순서·직렬화 이름은 바닐라 1.21.1 바이트코드의 정적 초기화와 같다. toString 은 바닐라처럼 덮어쓰지 않는다(상수 이름). */
enum Tilt {

    private final String name;

    Tilt(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }

    /** 바닐라 causesVibration: NONE·PARTIAL·FULL 은 진동을 낸다, UNSTABLE 만 안 낸다(바닐라 1.21.1 정적 초기화 인자). */
    public boolean causesVibration() { return this != UNSTABLE; }
}

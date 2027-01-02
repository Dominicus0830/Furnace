package net.minecraft.world.level.block.state.properties;

/** 블록 상태 속성 값(Mojang 이름 shim). 상수 이름·순서·직렬화 이름은 바닐라 1.21.8 과 같다. */
enum TestBlockMode {

    private final String name;

    TestBlockMode(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }
}

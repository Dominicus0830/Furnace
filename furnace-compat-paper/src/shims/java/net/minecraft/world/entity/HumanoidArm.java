package net.minecraft.world.entity;

/** 주 팔 shim(Mojang 이름, ProtocolLib 다리 2b-3). 상수(인자 포함)와 순서는 명세가 정한다(왼쪽 0, 오른쪽 1 — 바닐라 1.20.1). */
enum HumanoidArm {

    private final int id;
    private final String name;

    HumanoidArm(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public HumanoidArm getOpposite() { return this == LEFT ? RIGHT : LEFT; }

    public int getId() { return id; }

    public String getKey() { return name; }
}

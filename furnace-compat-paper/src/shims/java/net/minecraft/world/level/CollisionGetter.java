package net.minecraft.world.level;

/** 충돌을 읽는 곳(바닐라 {@code CollisionGetter}) — 손 코드(CollisionUtil)는 보더만 이름으로 부르고, 기본 메서드 몸통은 전체 껍데기가 Paper 에서 옮긴다. */
interface CollisionGetter {

    net.minecraft.world.level.border.WorldBorder getWorldBorder();
}

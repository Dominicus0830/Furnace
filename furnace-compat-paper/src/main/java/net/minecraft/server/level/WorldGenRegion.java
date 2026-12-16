package net.minecraft.server.level;

import org.domi.furnace.compat.nms.NmsShellRef;

/**
 * 생성 중 레벨(바닐라 WorldGenRegion)의 손 참조 틀. 실행 때는 전체 껍데기(Paper)가 이긴다 — 손 {@code ChunkGenerator} 가 바닐라 서명
 * ({@code buildSurface}·{@code applyCarvers}·{@code spawnOriginalMobs})에 이 형식을 쓰려고 둔다(명세 ref 틀은 WorldGenLevel 의 추상 메서드 때문에
 * 컴파일되지 않는다). Furnace 는 이 형식의 객체를 만들지 않는다 — 바뀐 생성기에는 null 로 건넨다(설계 문서 6장 가정).
 */
@NmsShellRef
public abstract class WorldGenRegion implements net.minecraft.world.level.WorldGenLevel {
}

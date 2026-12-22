package org.domi.furnace.api.internal;

/**
 * 이 표지를 단 플러그인의 명령은 같은 이름의 바닐라 명령보다 먼저다(Paper 의 Bukkit 플러그인 명령 — 바닐라는 {@code minecraft:이름} 으로 남는다).
 * 서버 자체 명령(tps·plugins 등)과 다른 플러그인이 먼저 가진 이름은 덮지 않는다.
 */
public interface OverridesVanillaCommands {
}

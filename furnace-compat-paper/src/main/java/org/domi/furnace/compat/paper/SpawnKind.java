package org.domi.furnace.compat.paper;

/** Bukkit 클래스로 소환할 때의 종류와 만든 직후 할 일(없으면 null) — {@code CraftWorld#spawn}·{@code createEntity} 가 같이 쓴다. */
public record SpawnKind(org.bukkit.entity.EntityType type, java.util.function.Consumer<org.bukkit.entity.Entity> prepare) {}

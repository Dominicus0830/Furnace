// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** GLOW_ITEM_FRAME 의 감싸개(Paper CraftGlowItemFrame 이름·상위). */
public class CraftGlowItemFrame extends org.bukkit.craftbukkit.entity.CraftItemFrame implements org.bukkit.entity.GlowItemFrame {

    public CraftGlowItemFrame(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftGlowItemFrame(server, entity)}. */
    public CraftGlowItemFrame(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.GlowItemFrame entity) { super(server, entity); }
}

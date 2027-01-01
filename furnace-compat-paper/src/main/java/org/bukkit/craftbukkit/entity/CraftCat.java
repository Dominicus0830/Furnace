package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftCat extends org.bukkit.craftbukkit.entity.CraftTameableAnimal implements org.bukkit.entity.Cat {

    private static final Class<MobState> M = MobState.class;

    public CraftCat(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCat(server, entity)}. */
    public CraftCat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Cat entity) { super(server, entity); }

    @Override
    public Type getCatType() {
        return org.bukkit.Registry.CAT_VARIANT.getOrThrow(CraftVillager.key(EntityStates.read(furnaceHandle(), M, MobState::catVariant, "minecraft:tabby", "Cat#getCatType")));
    }

    @Override
    public void setCatType(Type type) {
        Preconditions.checkArgument(type != null, "Cannot have null Type");
        String key = type.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setCatVariant(key), "Cat#setCatType");
    }

    @Override
    public org.bukkit.DyeColor getCollarColor() {
        return org.bukkit.DyeColor.getByWoolData((byte) (int) EntityStates.read(furnaceHandle(), M, MobState::collarColor, 14, "Cat#getCollarColor"));
    }

    @Override
    public void setCollarColor(org.bukkit.DyeColor color) {
        int id = color.getWoolData();
        EntityStates.write(furnaceHandle(), M, s -> s.setCollarColor(id), "Cat#setCollarColor");
    }

    @Override
    public void setLyingDown(boolean lyingDown) { EntityStates.write(furnaceHandle(), M, s -> s.setCatLying(lyingDown), "Cat#setLyingDown"); }

    @Override
    public boolean isLyingDown() { return EntityStates.read(furnaceHandle(), M, MobState::catLying, false, "Cat#isLyingDown"); }

    @Override
    public void setHeadUp(boolean headUp) { EntityStates.write(furnaceHandle(), M, s -> s.setCatHeadUp(headUp), "Cat#setHeadUp"); }

    @Override
    public boolean isHeadUp() { return EntityStates.read(furnaceHandle(), M, MobState::catHeadUp, false, "Cat#isHeadUp"); }

    /** Paper CraftType: 고양이 무늬 종류 하나. 키마다 한 객체({@link org.domi.furnace.compat.paper.KeyedValueRegistry}). 이름은 minecraft 값이면 대문자 경로, 아니면 키 전체. */
    public static class CraftType implements Type, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.animal.CatVariant> {

        private static int count;
        private final org.bukkit.NamespacedKey key;
        private final net.minecraft.world.entity.animal.CatVariant catType;
        private final String name;
        private final int ordinal;

        /** Paper 와 같은 생성자. handle 이 null 이면 getHandle 이 같은 키의 NMS 값을 서버 레지스트리에서 찾는다. ordinal 은 만든 차례. */
        public CraftType(org.bukkit.NamespacedKey key, net.minecraft.world.entity.animal.CatVariant handle) {
            this.key = key;
            this.catType = handle;
            this.name = org.bukkit.NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey().toUpperCase(java.util.Locale.ROOT) : key.toString();
            this.ordinal = count++;
        }

        /** 같은 키의 NMS 값(Paper 는 만들 때 받은 값 — Furnace 는 서버 레지스트리에서 키로 찾는다). */
        @Override
        public net.minecraft.world.entity.animal.CatVariant getHandle() {
            if (catType != null) return catType;
            return (net.minecraft.world.entity.animal.CatVariant) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this, net.minecraft.core.registries.Registries.CAT_VARIANT, "CraftCat.CraftType#getHandle");
        }

        @Override
        public org.bukkit.NamespacedKey getKey() { return key; }

        @Override
        public int compareTo(Type other) { return ordinal - other.ordinal(); }

        @Override
        public String name() { return name; }

        @Override
        public int ordinal() { return ordinal; }

        @Override
        public String toString() { return name; }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CraftType t && key.equals(t.key);
        }

        @Override
        public int hashCode() { return key.hashCode(); }
    }
}

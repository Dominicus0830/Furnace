package org.bukkit.entity;

/** Paper 1.21.1 Villager — 직업·종류·단계·경험치. 거래·평판 멤버는 아직 없다(따로 채운다). */
public interface Villager extends AbstractVillager {

    Profession getProfession();

    void setProfession(Profession profession);

    Type getVillagerType();

    void setVillagerType(Type type);

    int getVillagerLevel();

    void setVillagerLevel(int level);

    int getVillagerExperience();

    void setVillagerExperience(int experience);

    /** Increases the level of this villager, unlocking the trades of each new level. */
    boolean increaseLevel(int amount);

    /** Unlocks the given number of trades of the villager's current level. */
    boolean addTrades(int amount);

    /** Gets the amount of times the villager has restocked today. */
    public int getRestocksToday();

    public void setRestocksToday(int restocksToday);

    /** Attempts to make this villager sleep at the given location (a bed). */
    public boolean sleep(@org.jetbrains.annotations.NotNull org.bukkit.Location location);

    /** Causes this villager to wake up if they are not already awake. */
    public void wakeup();

    /** Shakes the head of the villager. */
    public void shakeHead();

    /** Transforms this villager to a zombie villager. */
    public ZombieVillager zombify();

    /** Gets the reputation of the given player on this villager. */
    public com.destroystokyo.paper.entity.villager.Reputation getReputation(@org.jetbrains.annotations.NotNull java.util.UUID uniqueId);

    /** Gets all the reputations from players on this villager. */
    public java.util.Map<java.util.UUID, com.destroystokyo.paper.entity.villager.Reputation> getReputations();

    /** Sets the reputation of the given player on this villager. */
    public void setReputation(@org.jetbrains.annotations.NotNull java.util.UUID uniqueId, @org.jetbrains.annotations.NotNull com.destroystokyo.paper.entity.villager.Reputation reputation);

    /** Sets the reputations of the given players on this villager. */
    public void setReputations(@org.jetbrains.annotations.NotNull java.util.Map<java.util.UUID, com.destroystokyo.paper.entity.villager.Reputation> reputations);

    /** Clears all the reputations from players on this villager. */
    public void clearReputations();

    /** Paper Villager.Type: 레지스트리 값(키마다 한 객체). 상수는 VILLAGER_TYPE 에서 찾는다. */
    interface Type extends org.bukkit.util.OldEnum<Type>, org.bukkit.Keyed {

        Type DESERT = getType("desert");
        Type JUNGLE = getType("jungle");
        Type PLAINS = getType("plains");
        Type SAVANNA = getType("savanna");
        Type SNOW = getType("snow");
        Type SWAMP = getType("swamp");
        Type TAIGA = getType("taiga");

        private static Type getType(String key) {
            return org.bukkit.Registry.VILLAGER_TYPE.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }

        /** 옛 열거형 이름으로 찾기(Paper — 소문자 키로 읽는다). */
        @Deprecated(since = "1.21")
        static Type valueOf(String name) {
            Type v = org.bukkit.Registry.VILLAGER_TYPE.get(org.bukkit.NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT)));
            com.google.common.base.Preconditions.checkArgument(v != null, "No villager type found with the name %s", name);
            return v;
        }

        /** 모든 값(레지스트리 순서). */
        @Deprecated(since = "1.21")
        static Type[] values() {
            java.util.List<Type> all = new java.util.ArrayList<>();
            for (Type v : org.bukkit.Registry.VILLAGER_TYPE) all.add(v);
            return all.toArray(new Type[0]);
        }
    }

    /** Paper Villager.Profession: 레지스트리 값(키마다 한 객체). 상수는 VILLAGER_PROFESSION 에서 찾는다. */
    interface Profession extends org.bukkit.util.OldEnum<Profession>, org.bukkit.Keyed, net.kyori.adventure.translation.Translatable {

        Profession NONE = getProfession("none");
        Profession ARMORER = getProfession("armorer");
        Profession BUTCHER = getProfession("butcher");
        Profession CARTOGRAPHER = getProfession("cartographer");
        Profession CLERIC = getProfession("cleric");
        Profession FARMER = getProfession("farmer");
        Profession FISHERMAN = getProfession("fisherman");
        Profession FLETCHER = getProfession("fletcher");
        Profession LEATHERWORKER = getProfession("leatherworker");
        Profession LIBRARIAN = getProfession("librarian");
        Profession MASON = getProfession("mason");
        Profession NITWIT = getProfession("nitwit");
        Profession SHEPHERD = getProfession("shepherd");
        Profession TOOLSMITH = getProfession("toolsmith");
        Profession WEAPONSMITH = getProfession("weaponsmith");

        private static Profession getProfession(String key) {
            return org.bukkit.Registry.VILLAGER_PROFESSION.getOrThrow(org.bukkit.NamespacedKey.minecraft(key));
        }

        @Override
        default String translationKey() { return "entity.minecraft.villager." + getKey().getKey(); }

        /** 옛 열거형 이름으로 찾기(Paper — 소문자 키로 읽는다). */
        @Deprecated(since = "1.21")
        static Profession valueOf(String name) {
            Profession v = org.bukkit.Registry.VILLAGER_PROFESSION.get(org.bukkit.NamespacedKey.fromString(name.toLowerCase(java.util.Locale.ROOT)));
            com.google.common.base.Preconditions.checkArgument(v != null, "No villager profession found with the name %s", name);
            return v;
        }

        /** 모든 값(레지스트리 순서). */
        @Deprecated(since = "1.21")
        static Profession[] values() {
            java.util.List<Profession> all = new java.util.ArrayList<>();
            for (Profession v : org.bukkit.Registry.VILLAGER_PROFESSION) all.add(v);
            return all.toArray(new Profession[0]);
        }
    }
}

package net.minecraft.world.level;

/** 바닐라 게임 모드(Mojang 이름, T-203 — 레벨 설정이 들고 다닌다). */
enum GameType {
    public static final GameType DEFAULT_MODE = SURVIVAL;

    private final int id;
    private final String name;
    /** 바닐라: translatable("selectWorld.gameMode." + name) / translatable("gameMode." + name). */
    private final net.minecraft.network.chat.Component shortName;
    private final net.minecraft.network.chat.Component longName;

    GameType(int id, String name) {
        this.id = id;
        this.name = name;
        this.shortName = net.minecraft.network.chat.Component.translatable("selectWorld.gameMode." + name);
        this.longName = net.minecraft.network.chat.Component.translatable("gameMode." + name);
    }

    public net.minecraft.network.chat.Component getLongDisplayName() { return longName; }

    public net.minecraft.network.chat.Component getShortDisplayName() { return shortName; }

    public int getId() { return id; }

    public String getName() { return name; }

    /** 바닐라 StringRepresentable: 이름 그대로. */
    public String getSerializedName() { return name; }

    public boolean isCreative() { return this == CREATIVE; }

    public boolean isSurvival() { return this == SURVIVAL || this == ADVENTURE; }

    public static GameType byId(int id) {
        for (GameType t : values()) if (t.id == id) return t;
        return DEFAULT_MODE;
    }

    public static GameType byName(String name) {
        for (GameType t : values()) if (t.name.equals(name)) return t;
        return DEFAULT_MODE;
    }
}

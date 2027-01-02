package net.minecraft.sounds;

/** 소리 분류(Mojang 이름 shim). 바닐라 1.21.1 의 선언 순서와 이름 그대로다. */
public enum SoundSource {
    MASTER("master"), MUSIC("music"), RECORDS("record"), WEATHER("weather"), BLOCKS("block"), HOSTILE("hostile"), NEUTRAL("neutral"),
    PLAYERS("player"), AMBIENT("ambient"), VOICE("voice"), UI("ui");

    private final String name;

    SoundSource(String name) { this.name = name; }

    public String getName() { return name; }
}

package net.minecraft.world;

import java.util.UUID;
import net.minecraft.network.chat.Component;

/**
 * 보스바 값 객체(Mojang 이름 shim). 바닐라·Paper 와 같은 필드를 그대로 들고, 읽기·쓰기 몸통은 Paper 몸통을 기계로 복사한다(adventure 막대가 있으면 그쪽이 기준).
 * 이 객체 자체가 상태다(서버 /bossbar 보스바를 비추는 것은 하위 클래스 {@code NmsCustomBossEvent}).
 * 생성기가 붙이는 {@code BossEvent(ShimCtor)} 는 {@code CustomBossEvent} ref 틀이 컴파일되게 할 뿐이다({@link org.domi.furnace.compat.nms.NmsFrameCtorOnly}).
 */
@org.domi.furnace.compat.nms.NmsFrameCtorOnly
class BossEvent {

    /** final 이 아니다 — 생성기가 붙이는 빈 틀 생성자가 이 칸을 채우지 않는다(실행 때는 늘 바닐라 생성자가 채운다). */
    private UUID id;
    public Component name;
    protected float progress;
    public BossBarColor color;
    public BossBarOverlay overlay;
    protected boolean darkenScreen;
    protected boolean playBossMusic;
    protected boolean createWorldFog;
    public net.kyori.adventure.bossbar.BossBar adventure;

    public BossEvent(UUID id, Component name, BossBarColor color, BossBarOverlay overlay) {
        this.id = id;
        this.name = name;
        this.color = color;
        this.overlay = overlay;
        this.progress = 1.0F;
    }

    // Paper: adventure 막대가 있으면 그쪽이 기준이다. 읽기만 손 — CraftBossBar 가 얇은 껍데기로도 컴파일되게.

    public Component getName() { return adventure != null ? io.papermc.paper.adventure.PaperAdventure.asVanilla(adventure.name()) : name; }

    public float getProgress() { return adventure != null ? adventure.progress() : progress; }

    public BossBarColor getColor() { return adventure != null ? BossBarColor.valueOf(adventure.color().name()) : color; }

    public BossBarOverlay getOverlay() { return adventure != null ? BossBarOverlay.valueOf(adventure.overlay().name()) : overlay; }

    public boolean shouldDarkenScreen() { return adventure != null ? adventure.hasFlag(net.kyori.adventure.bossbar.BossBar.Flag.DARKEN_SCREEN) : darkenScreen; }

    public boolean shouldPlayBossMusic() { return adventure != null ? adventure.hasFlag(net.kyori.adventure.bossbar.BossBar.Flag.PLAY_BOSS_MUSIC) : playBossMusic; }

    public boolean shouldCreateWorldFog() { return adventure != null ? adventure.hasFlag(net.kyori.adventure.bossbar.BossBar.Flag.CREATE_WORLD_FOG) : createWorldFog; }

    /** 바닐라 BossBarColor(막대 색) — 이름 값과 글자 꾸밈 색을 들고, 상수 순서는 바닐라 그대로. */
    public enum BossBarColor {
        PINK("pink", net.minecraft.ChatFormatting.RED),
        BLUE("blue", net.minecraft.ChatFormatting.BLUE),
        RED("red", net.minecraft.ChatFormatting.DARK_RED),
        GREEN("green", net.minecraft.ChatFormatting.GREEN),
        YELLOW("yellow", net.minecraft.ChatFormatting.YELLOW),
        PURPLE("purple", net.minecraft.ChatFormatting.DARK_BLUE),
        WHITE("white", net.minecraft.ChatFormatting.WHITE);

        private final String name;
        private final net.minecraft.ChatFormatting formatting;

        BossBarColor(String name, net.minecraft.ChatFormatting formatting) { this.name = name; this.formatting = formatting; }
    }

    /** 바닐라 BossBarOverlay(막대 눈금). */
    public enum BossBarOverlay {
        PROGRESS("progress"),
        NOTCHED_6("notched_6"),
        NOTCHED_10("notched_10"),
        NOTCHED_12("notched_12"),
        NOTCHED_20("notched_20");

        private final String name;

        BossBarOverlay(String name) { this.name = name; }
    }
}

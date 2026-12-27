package io.papermc.paper.advancement;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatItems;

/**
 * Paper PaperAdvancementDisplay: 발전 과제 표시 정보(Paper API). 서버 표시 정보로 바로 만들거나, Paper 처럼 바닐라 {@code DisplayInfo} 를 쥐고
 * 처음 읽을 때 옮겨 담는다(2026-12-20) — 바닐라 {@code DisplayInfo} 생성자는 제목·설명을 넣기 전에 이 생성자를 부르므로 생성자에서 읽으면 빈 값이다.
 */
public final class PaperAdvancementDisplay implements AdvancementDisplay {

    private final net.minecraft.advancements.DisplayInfo info;
    private final java.util.function.Supplier<net.minecraft.advancements.DisplayInfo> nms;
    private volatile Advancements.Display display;

    /** 서버 과제의 표시 정보. {@code nms} 는 같은 과제의 바닐라 표시 정보를 {@link #handle()} 이 불릴 때 찾는다. */
    public PaperAdvancementDisplay(Advancements.Display handle, java.util.function.Supplier<net.minecraft.advancements.DisplayInfo> nms) {
        this.info = null;
        this.nms = java.util.Objects.requireNonNull(nms, "nms");
        this.display = java.util.Objects.requireNonNull(handle, "handle");
    }

    /**
     * Paper 의 생성자 {@code PaperAdvancementDisplay(DisplayInfo)} — 바닐라 {@code DisplayInfo} 생성자가 맨 앞에서 부른다(껍데기 DisplayInfo 가 이 줄에 막혀 있었다).
     * 값은 처음 읽을 때 Furnace 표시 정보로 옮겨 담는다(글은 {@link net.minecraft.network.chat.Component#furnace}, 이름은 바닐라 decorateName).
     */
    public PaperAdvancementDisplay(net.minecraft.advancements.DisplayInfo info) {
        this.info = java.util.Objects.requireNonNull(info, "info");
        this.nms = null;
    }

    /** 표시 정보(서버 값 또는 바닐라 DisplayInfo 를 옮긴 값). */
    private Advancements.Display shown() {
        var d = display;
        if (d == null) display = d = convert(info);
        return d;
    }

    /** Paper {@code handle()}: 쥔 바닐라 표시 정보(서버 과제면 NMS 과제 목록에 있는 같은 과제의 것). */
    public net.minecraft.advancements.DisplayInfo handle() { return info != null ? info : nms.get(); }

    private static Advancements.Display convert(net.minecraft.advancements.DisplayInfo info) {
        return new Advancements.Display(
                net.minecraft.network.chat.Component.furnace(info.getTitle()),
                net.minecraft.network.chat.Component.furnace(info.getDescription()),
                info.getIcon().furnaceValue(),
                Advancements.Frame.valueOf(info.getFrame().name()),
                info.shouldShowToast(), info.shouldAnnounceChat(), info.isHidden(),
                info.getX(), info.getY(),
                info.getBackground() == null ? null : info.getBackground().toString(),
                decorateName(info));
    }

    /** Paper 레코드처럼 쥔 값으로 같음을 본다(바닐라 DisplayInfo 를 쥐었으면 그 객체, 아니면 표시 정보). */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PaperAdvancementDisplay p)) return false;
        return info != null || p.info != null ? info == p.info : display.equals(p.display);
    }

    @Override
    public int hashCode() { return info != null ? System.identityHashCode(info) : display.hashCode(); }

    @Override
    public String toString() { return "PaperAdvancementDisplay[handle=" + (info != null ? info : display) + "]"; }

    /** 바닐라 {@code Advancement.decorateName(DisplayInfo)}: "[제목]" 에 제목·설명 호버, 틀 색(도전 과제만 보라, 나머지 초록). */
    private static Text decorateName(net.minecraft.advancements.DisplayInfo info) {
        Text title = net.minecraft.network.chat.Component.furnace(info.getTitle());
        Text description = net.minecraft.network.chat.Component.furnace(info.getDescription());
        org.domi.furnace.api.text.TextColor color = info.getFrame() == net.minecraft.advancements.FrameType.CHALLENGE ? NamedTextColor.DARK_PURPLE : NamedTextColor.GREEN;
        Text hover = title.color(color).append("\n").append(description);
        return Text.translatable("chat.square_brackets", title.hoverText(hover)).color(color);
    }

    @Override
    public Frame frame() { return asPaperFrame(shown().frame()); }

    @Override
    public Component title() { return AdventureBridge.component(shown().title()); }

    @Override
    public Component description() { return AdventureBridge.component(shown().description()); }

    @Override
    public ItemStack icon() { return CompatItems.copyOf(shown().icon()); }

    @Override
    public boolean doesShowToast() { return shown().showToast(); }

    @Override
    public boolean doesAnnounceToChat() { return shown().announceChat(); }

    @Override
    public boolean isHidden() { return shown().hidden(); }

    @Override
    public NamespacedKey backgroundPath() {
        var b = shown().background();
        return b == null ? null : NamespacedKey.fromString(b);
    }

    @Override
    public Component displayName() { return AdventureBridge.component(shown().name()); }

    public static Frame asPaperFrame(net.minecraft.advancements.FrameType type) {
        return switch (type) {
            case TASK -> Frame.TASK;
            case CHALLENGE -> Frame.CHALLENGE;
            case GOAL -> Frame.GOAL;
        };
    }

    public static Frame asPaperFrame(Advancements.Frame frame) {
        return switch (frame) {
            case TASK -> Frame.TASK;
            case CHALLENGE -> Frame.CHALLENGE;
            case GOAL -> Frame.GOAL;
        };
    }
}

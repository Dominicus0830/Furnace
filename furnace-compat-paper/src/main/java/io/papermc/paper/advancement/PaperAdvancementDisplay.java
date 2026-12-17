package io.papermc.paper.advancement;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatItems;

/** Paper PaperAdvancementDisplay: 발전 과제 표시 정보(Paper API). */
public record PaperAdvancementDisplay(Advancements.Display handle) implements AdvancementDisplay {

    /**
     * Paper 의 생성자 {@code PaperAdvancementDisplay(DisplayInfo)} — 바닐라 {@code DisplayInfo} 생성자가 끝에서 부른다(껍데기 DisplayInfo 가 이 줄에 막혀 있었다).
     * 값은 Furnace 표시 정보로 옮겨 담는다(글은 {@link net.minecraft.network.chat.Component#furnace}, 이름은 바닐라 decorateName).
     */
    public PaperAdvancementDisplay(net.minecraft.advancements.DisplayInfo info) {
        this(new Advancements.Display(
                net.minecraft.network.chat.Component.furnace(info.getTitle()),
                net.minecraft.network.chat.Component.furnace(info.getDescription()),
                info.getIcon().furnaceValue(),
                Advancements.Frame.valueOf(info.getType().name()),
                info.shouldShowToast(), info.shouldAnnounceChat(), info.isHidden(),
                info.getX(), info.getY(),
                info.getBackground().map(Object::toString).orElse(null),
                decorateName(info)));
    }

    /** 바닐라 {@code Advancement.decorateName(DisplayInfo)}: "[제목]" 에 제목·설명 호버, 틀 색(도전 과제만 보라, 나머지 초록). */
    private static Text decorateName(net.minecraft.advancements.DisplayInfo info) {
        Text title = net.minecraft.network.chat.Component.furnace(info.getTitle());
        Text description = net.minecraft.network.chat.Component.furnace(info.getDescription());
        org.domi.furnace.api.text.TextColor color = info.getType() == net.minecraft.advancements.AdvancementType.CHALLENGE ? NamedTextColor.DARK_PURPLE : NamedTextColor.GREEN;
        Text hover = title.color(color).append("\n").append(description);
        return Text.translatable("chat.square_brackets", title.hoverText(hover)).color(color);
    }

    @Override
    public Frame frame() { return asPaperFrame(handle.frame()); }

    @Override
    public Component title() { return AdventureBridge.component(handle.title()); }

    @Override
    public Component description() { return AdventureBridge.component(handle.description()); }

    @Override
    public ItemStack icon() { return CompatItems.copyOf(handle.icon()); }

    @Override
    public boolean doesShowToast() { return handle.showToast(); }

    @Override
    public boolean doesAnnounceToChat() { return handle.announceChat(); }

    @Override
    public boolean isHidden() { return handle.hidden(); }

    @Override
    public NamespacedKey backgroundPath() {
        return handle.background() == null ? null : NamespacedKey.fromString(handle.background());
    }

    @Override
    public Component displayName() { return AdventureBridge.component(handle.name()); }

    public static Frame asPaperFrame(net.minecraft.advancements.AdvancementType type) {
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

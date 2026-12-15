package io.papermc.paper.advancement;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.CompatItems;

/** Paper PaperAdvancementDisplay: 발전 과제 표시 정보(Paper API). */
public record PaperAdvancementDisplay(Advancements.Display handle) implements AdvancementDisplay {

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

    public static Frame asPaperFrame(Advancements.Frame frame) {
        return switch (frame) {
            case TASK -> Frame.TASK;
            case CHALLENGE -> Frame.CHALLENGE;
            case GOAL -> Frame.GOAL;
        };
    }
}

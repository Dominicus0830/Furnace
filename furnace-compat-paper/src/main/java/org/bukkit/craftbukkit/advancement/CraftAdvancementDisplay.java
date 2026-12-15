package org.bukkit.craftbukkit.advancement;

import org.bukkit.advancement.AdvancementDisplay;
import org.bukkit.advancement.AdvancementDisplayType;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.compat.paper.CompatItems;

/** Paper CraftAdvancementDisplay(옛 Bukkit 표시 정보, 제거 예정): 제목·설명은 § 서식 문자열이다. */
@SuppressWarnings("removal")
public class CraftAdvancementDisplay implements AdvancementDisplay {

    private final Advancements.Display handle;

    public CraftAdvancementDisplay(Advancements.Display handle) {
        this.handle = handle;
    }

    public Advancements.Display getHandle() { return handle; }

    @Override
    public String getTitle() { return LegacyTextSerializer.section().serialize(handle.title()); }

    @Override
    public String getDescription() { return LegacyTextSerializer.section().serialize(handle.description()); }

    @Override
    public ItemStack getIcon() { return CompatItems.copyOf(handle.icon()); }

    @Override
    public boolean shouldShowToast() { return handle.showToast(); }

    @Override
    public boolean shouldAnnounceChat() { return handle.announceChat(); }

    @Override
    public boolean isHidden() { return handle.hidden(); }

    @Override
    public float getX() { return handle.x(); }

    @Override
    public float getY() { return handle.y(); }

    @Override
    public AdvancementDisplayType getType() { return AdvancementDisplayType.values()[handle.frame().ordinal()]; }
}

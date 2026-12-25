// 꾸러미를 손에 들고 쓰는 동안(바닐라 BundleItem.onUseTick·dropContent): 누르고 있으면 안의 아이템을 한 묶음씩 떨군다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.menu.BundleContents;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.world.Region;

@VanillaPort("net.minecraft.world.item.BundleItem")
public final class Bundles {
    private Bundles() { }

    /** TICKS_MAX_THROW_DURATION. */
    public static final int USE_TICKS = 200;

    /** onUseTick: 첫 틱에 하나, 10 틱 뒤부터 두 틱마다 하나. */
    static void useTick(Player p, Region region, int slot, ItemStack bundle, int remaining) {
        if (region == null || remaining != USE_TICKS && !(remaining < USE_TICKS - 10 && remaining % 2 == 0)) return;
        BundleContents contents = BundleContents.of(bundle);
        ItemStack one = contents == null ? null : contents.removeOne();
        if (one == null) return;
        var level = region.level();
        Shields.playSoundExceptSelf(p, level, "minecraft:item.bundle.remove_one", 0.8F, 0.8F + level.random().nextFloat() * 0.4F);
        p.inventory().set(slot, contents.applyTo(bundle));
        region.playerDrop(p, one, false, true);
        level.playSound(null, p.blockPosition(), "minecraft:item.bundle.drop_contents", "players", 0.8F, 0.8F + level.random().nextFloat() * 0.4F);
        p.awardStat("minecraft:used:" + ItemTools.itemName(bundle), 1);
    }
}

package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 아이템 스택의 정체(2026-12-22) — 전체 껍데기 쪽. {@link ItemStackIdentityShellTest} 가 전체 껍데기 로더에 올려 부른다. getBukkitStack 은 Paper
 * 몸통이라 반사로 부른다. 기대값은 바닐라 1.20.1 ItemStack 태그 규칙이다.
 */
public final class ShimItemStackIdentityProbe {
    private ShimItemStackIdentityProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Holder");
            server.awaitPlayersTicking();   // 플레이어가 region 에 붙어야 손 칸 쓰기가 그 자리에서 된다(부하에서 세 틱으로 모자랄 수 있다)
            ShimBlockEntityStateProbe.part(out, "live tag", () -> liveTag(out));
            ShimBlockEntityStateProbe.part(out, "copies", () -> copies(out));
            ShimBlockEntityStateProbe.part(out, "mirror", () -> mirror(out));
            CraftPlayer holder = (CraftPlayer) Compat.player(tp.player());
            var at = holder.getLocation();
            server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), () -> {
                ShimBlockEntityStateProbe.part(out, "held slot", () -> heldSlot(out, holder));
                return null;
            });
        } finally {
            server.close();
        }
        return out;
    }

    /** getOrCreateTag() 를 고치면 스택이 바뀌고, 스택을 바꾸면 태그에서 보인다. */
    static void liveTag(List<String> out) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        CompoundTag tag = sword.getOrCreateTag();
        check(out, "same tag object", true, tag == sword.getTag());
        tag.putInt("Damage", 5);
        check(out, "stack sees the tag write", 5, sword.getDamageValue());
        sword.setDamageValue(9);
        check(out, "tag sees the stack write", 9, tag.getInt("Damage"));
    }

    /** copy(true) 는 개수 0 인 스택의 종류와 태그를 살린다. */
    static void copies(List<String> out) throws Exception {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.setDamageValue(2);
        s.setCount(0);
        check(out, "copy() of an empty stack", true, s.copy() == ItemStack.EMPTY);
        ItemStack kept = s.copy(true);
        kept.setCount(1);
        check(out, "copy(true) keeps the item", Items.DIAMOND_SWORD, kept.getItem());
        check(out, "copy(true) keeps the tag", 2, kept.getDamageValue());
        kept.setDamageValue(3);
        s.setCount(1);
        check(out, "copies are separate", 2, s.getDamageValue());
    }

    /** getBukkitStack 은 스택마다 거울 하나이고 종류를 바꾸면 새로 만든다. */
    static void mirror(List<String> out) throws Exception {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        var bukkit = (org.bukkit.inventory.ItemStack) call(s, "getBukkitStack");
        check(out, "one mirror", true, bukkit == call(s, "getBukkitStack"));
        bukkit.setAmount(3);
        check(out, "mirror writes the stack", 3, s.getCount());
        s.setDamageValue(11);
        check(out, "stack shows in the mirror", 11, ((org.bukkit.inventory.meta.Damageable) bukkit.getItemMeta()).getDamage());
        s.setItem(Items.STONE);
        check(out, "a new kind makes a new mirror", false, bukkit == call(s, "getBukkitStack"));
        check(out, "new mirror kind", Material.STONE, ((org.bukkit.inventory.ItemStack) call(s, "getBukkitStack")).getType());
    }

    /** 접속한 플레이어의 손에 묶인 스택: 태그에 쓴 값이 실제 칸에 닿는다. */
    static void heldSlot(List<String> out, CraftPlayer p) throws Exception {
        p.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.DIAMOND_SWORD));
        ItemStack held = p.getHandle().getMainHandItem();
        check(out, "bukkit hand", Material.DIAMOND_SWORD, p.getInventory().getItemInMainHand().getType());
        check(out, "nms hand", Items.DIAMOND_SWORD, held.getItem());
        if (held.isEmpty()) return;
        held.getOrCreateTag().putInt("Damage", 21);
        var meta = (org.bukkit.inventory.meta.Damageable) p.getInventory().getItemInMainHand().getItemMeta();
        check(out, "slot follows the tag", 21, meta.getDamage());
        held.setTag(null);
        check(out, "slot follows setTag(null)", false, p.getInventory().getItemInMainHand().hasItemMeta());
    }
}

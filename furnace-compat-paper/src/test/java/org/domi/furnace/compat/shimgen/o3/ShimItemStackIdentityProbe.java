package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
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
 * 아이템 스택의 정체(2026-12-22) — 전체 껍데기 쪽. {@link ItemStackIdentityShellTest} 가 전체 껍데기 로더에 올려 부른다. 컴포넌트 지도의 쓰기
 * 메서드(set·remove·applyPatch)와 getBukkitStack·restorePatch 는 Paper 몸통이라 반사로 부른다. 기대값은 바닐라 1.21.1 Items·PatchedDataComponentMap 규칙이다.
 */
public final class ShimItemStackIdentityProbe {
    private ShimItemStackIdentityProbe() {}

    private static final DataComponentType<Integer> DAMAGE = DataComponents.DAMAGE;

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Holder");
            server.awaitPlayersTicking();   // 플레이어가 region 에 붙어야 손 칸 쓰기가 그 자리에서 된다(부하에서 세 틱으로 모자랄 수 있다)
            ShimBlockEntityStateProbe.part(out, "live map", () -> liveMap(out));
            ShimBlockEntityStateProbe.part(out, "whole patch", () -> wholePatch(out));
            ShimBlockEntityStateProbe.part(out, "detached map", () -> detachedMap(out));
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

    /** getComponents() 를 형변환해 쓰면 스택이 바뀌고, 스택을 바꾸면 지도에서 보인다. */
    static void liveMap(List<String> out) throws Exception {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        PatchedDataComponentMap map = (PatchedDataComponentMap) sword.getComponents();
        check(out, "same map object", true, map == sword.getComponents());
        check(out, "set returns the default", 0, call(map, "set", DAMAGE, 5));
        check(out, "stack sees the map write", 5, sword.get(DAMAGE));
        check(out, "patch size", 1, sword.getComponentsPatch().size());
        sword.set(DAMAGE, 9);
        check(out, "map sees the stack write", 9, map.get(DAMAGE));
        check(out, "set back to the default", 9, call(map, "set", DAMAGE, 0));
        check(out, "a default value leaves no patch entry", true, sword.getComponentsPatch().isEmpty());
        check(out, "remove returns the default", 0, call(map, "remove", DAMAGE));
        check(out, "removed on the stack", false, sword.has(DAMAGE));
        check(out, "removed key", false, map.keySet().contains(DAMAGE));
        Set<DataComponentType<?>> seen = new HashSet<>();
        map.iterator().forEachRemaining(c -> seen.add(c.type()));
        check(out, "iteration covers the keys", map.keySet(), seen);
        check(out, "size", seen.size(), map.size());
        sword.set(DAMAGE, 3);
        check(out, "map equals the map of an equal stack", map.copy(), map);
    }

    /** 패치 통째: restorePatch 는 바꿔 끼우고, applyComponents(지도)·applyComponentsAndValidate 는 얹는다. */
    static void wholePatch(List<String> out) throws Exception {
        ItemStack from = new ItemStack(Items.DIAMOND_SWORD);
        from.set(DAMAGE, 4);
        DataComponentPatch patch = from.getComponentsPatch();
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        s.remove(DataComponents.MAX_DAMAGE);
        call(s, "restorePatch", patch);
        check(out, "restorePatch replaces", patch, s.getComponentsPatch());
        call(s, "restorePatch", DataComponentPatch.EMPTY);
        check(out, "restorePatch(EMPTY) clears", true, s.getComponentsPatch().isEmpty());
        call(s, "applyComponentsAndValidate", patch);
        check(out, "applyComponentsAndValidate", 4, s.get(DAMAGE));
        ItemStack t = new ItemStack(Items.DIAMOND_SWORD);
        var m = ItemStack.class.getMethod("applyComponents", DataComponentMap.class);
        m.invoke(t, from.getComponents());
        check(out, "applyComponents(map)", true, ItemStack.isSameItemSameComponents(from, t));
    }

    /** 플러그인이 만든 지도는 자기 값을 들고, 사본끼리 섞이지 않는다. */
    static void detachedMap(List<String> out) throws Exception {
        DataComponentMap proto = Items.DIAMOND_SWORD.components();
        PatchedDataComponentMap a = new PatchedDataComponentMap(proto);
        call(a, "set", DAMAGE, 6);
        PatchedDataComponentMap b = a.copy();
        call(b, "set", DAMAGE, 7);
        check(out, "copy does not write back", 6, a.get(DAMAGE));
        call(a, "set", DAMAGE, 8);
        check(out, "original does not write into the copy", 7, b.get(DAMAGE));
        PatchedDataComponentMap c = (PatchedDataComponentMap) call(PatchedDataComponentMap.class, "fromPatch", proto, a.asPatch());
        check(out, "fromPatch", a, c);
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        PatchedDataComponentMap off = ((PatchedDataComponentMap) s.getComponents()).copy();
        call(off, "set", DAMAGE, 1);
        check(out, "a copied stack map is detached", 0, s.get(DAMAGE));
    }

    /** copy(true) 는 개수 0 인 스택의 종류와 컴포넌트를 살린다. */
    static void copies(List<String> out) throws Exception {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.set(DAMAGE, 2);
        s.setCount(0);
        check(out, "copy() of an empty stack", true, s.copy() == ItemStack.EMPTY);
        ItemStack kept = s.copy(true);
        kept.setCount(1);
        check(out, "copy(true) keeps the item", Items.DIAMOND_SWORD, kept.getItem());
        check(out, "copy(true) keeps the components", 2, kept.get(DAMAGE));
        kept.set(DAMAGE, 3);
        s.setCount(1);
        check(out, "copies are separate", 2, s.get(DAMAGE));
    }

    /** getBukkitStack 은 스택마다 거울 하나이고 종류를 바꾸면 새로 만든다. */
    static void mirror(List<String> out) throws Exception {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        var bukkit = (org.bukkit.inventory.ItemStack) call(s, "getBukkitStack");
        check(out, "one mirror", true, bukkit == call(s, "getBukkitStack"));
        bukkit.setAmount(3);
        check(out, "mirror writes the stack", 3, s.getCount());
        s.set(DAMAGE, 11);
        check(out, "stack shows in the mirror", 11, ((org.bukkit.inventory.meta.Damageable) bukkit.getItemMeta()).getDamage());
        s.setItem(Items.STONE);
        check(out, "a new kind makes a new mirror", false, bukkit == call(s, "getBukkitStack"));
        check(out, "new mirror kind", Material.STONE, ((org.bukkit.inventory.ItemStack) call(s, "getBukkitStack")).getType());
    }

    /** 접속한 플레이어의 손에 묶인 스택: 지도에 쓴 값이 실제 칸에 닿는다. */
    static void heldSlot(List<String> out, CraftPlayer p) throws Exception {
        p.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.DIAMOND_SWORD));
        ItemStack held = p.getHandle().getMainHandItem();
        check(out, "bukkit hand", Material.DIAMOND_SWORD, p.getInventory().getItemInMainHand().getType());
        check(out, "nms hand", Items.DIAMOND_SWORD, held.getItem());
        if (held.isEmpty()) return;
        call(held.getComponents(), "set", DAMAGE, 21);
        var meta = (org.bukkit.inventory.meta.Damageable) p.getInventory().getItemInMainHand().getItemMeta();
        check(out, "slot follows the map", 21, meta.getDamage());
        call(held, "restorePatch", DataComponentPatch.EMPTY);
        check(out, "slot follows restorePatch", false, p.getInventory().getItemInMainHand().hasItemMeta());
    }
}

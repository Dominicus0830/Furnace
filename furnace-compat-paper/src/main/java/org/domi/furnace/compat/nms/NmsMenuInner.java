package org.domi.furnace.compat.nms;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/** 서버가 연 창의 안쪽 메서드(베틀 무늬·부여 목록·칸 바뀜 알림): 값은 서버 창에서 읽고, 이름은 NMS 레지스트리의 Holder 로 바꾼다. */
public final class NmsMenuInner {
    private NmsMenuInner() {}

    private static Object inner(AbstractContainerMenu menu, String what, Object a, Object b) {
        return NmsPluginMenus.port().menuInner(menu.furnacePortPlayer(), menu.furnacePortContainerId(), what, a, b);
    }

    public static void updateListener(AbstractContainerMenu menu, Runnable listener) {
        inner(menu, "updateListener", Objects.requireNonNull(listener, "listener"), null);
    }

    /** 바닐라 목록처럼 못 고치는 목록. */
    public static List<Object> loomPatterns(AbstractContainerMenu menu) {
        return holders("minecraft:banner_pattern", (List<?>) inner(menu, "loomPatterns", null, null));
    }

    public static List<Object> loomPatternsFor(AbstractContainerMenu menu, ItemStack stack) {
        return holders("minecraft:banner_pattern", (List<?>) inner(menu, "loomPatternsFor", stack.furnaceValue(), null));
    }

    /** {@code holder}: NMS {@code Holder<BannerPattern>}. 서버 배너 값은 무늬를 이름으로만 들어 레지스트리에 없는 것은 거절한다. */
    public static void loomResult(AbstractContainerMenu menu, Object holder) {
        Optional<?> key = (Optional<?>) NmsMenuCalls.call(holder, "unwrapKey");
        if (key.isEmpty()) throw new UnsupportedNmsCall("LoomMenu#setupResultSlot", "a banner pattern that is not registered cannot be put on a server window");
        inner(menu, "loomResult", NmsMenuCalls.call(key.get(), "location").toString(), null);
    }

    public static List<Object> enchantments(AbstractContainerMenu menu, ItemStack stack, int slot, int cost) {
        List<?> found = (List<?>) inner(menu, "enchantments", stack.furnaceValue(), new int[] {slot, cost});
        List<Object> out = new ArrayList<>(found.size());
        try {
            var type = Class.forName("net.minecraft.world.item.enchantment.EnchantmentInstance", true, NmsMenuInner.class.getClassLoader());
            var holderType = Class.forName("net.minecraft.core.Holder", true, NmsMenuInner.class.getClassLoader());
            var make = type.getConstructor(holderType, int.class);
            for (Object entry : found) {
                Object[] pair = (Object[]) entry;
                out.add(make.newInstance(holder("minecraft:enchantment", (String) pair[0]), pair[1]));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private record Visible(List<String> ids, Object set) {}

    private static final Map<AbstractContainerMenu, Visible> RECIPES = new WeakHashMap<>();

    /**
     * 석재 절단기에서 고를 수 있는 레시피({@code SelectableRecipe.SingleInputSet}): 서버 창의 이름을 차례대로 레시피 관리자의 줄에 맞춘 것. 바닐라처럼 목록이 그대로인
     * 동안은 같은 객체다({@code /reload} 뒤에도 창은 옛 객체를 든다).
     */
    public static Object recipes(AbstractContainerMenu menu) {
        List<String> ids = new ArrayList<>();
        for (Object id : (List<?>) inner(menu, "recipeIds", null, null)) ids.add((String) id);
        synchronized (RECIPES) {
            Visible have = RECIPES.get(menu);
            if (have != null && have.ids().equals(ids)) return have.set();
            Object all = NmsMenuCalls.call(NmsMenuCalls.call(net.minecraft.server.MinecraftServer.getServer(), "getRecipeManager"), "stonecutterRecipes");
            Map<String, Object> byId = new HashMap<>();
            for (Object entry : (List<?>) NmsMenuCalls.call(all, "entries")) {
                Optional<?> holder = (Optional<?>) NmsMenuCalls.call(NmsMenuCalls.call(entry, "recipe"), "recipe");
                holder.ifPresent(h -> byId.put(((net.minecraft.resources.ResourceKey<?>) NmsMenuCalls.call(h, "id")).location().toString(), entry));
            }
            List<Object> entries = new ArrayList<>(ids.size());
            for (String id : ids) entries.add(Objects.requireNonNull(byId.get(id), () -> id + " is not a stonecutting recipe of this server"));
            Object set;
            try {
                set = all.getClass().getConstructor(List.class).newInstance(List.copyOf(entries));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            RECIPES.put(menu, new Visible(List.copyOf(ids), set));
            return set;
        }
    }

    /** 창의 상인의 거래 목록(상인의 목록과 같은 객체). */
    public static Object offers(AbstractContainerMenu menu) {
        var view = (org.bukkit.inventory.InventoryView) menu.furnaceServerBukkitView(org.bukkit.inventory.InventoryView.class);
        if (view.getTopInventory() instanceof org.bukkit.inventory.MerchantInventory top) {
            if (top.getMerchant() instanceof org.bukkit.craftbukkit.inventory.CraftMerchantCustom custom) return custom.furnaceOffers().view();
            if (top.getMerchant() instanceof org.bukkit.craftbukkit.entity.CraftAbstractVillager villager) {
                return NmsMenuCalls.call(villager.getHandle(), "getOffers");
            }
        }
        throw new UnsupportedNmsCall("MerchantMenu#getOffers", "the merchant of this window is not available");
    }

    /** {@code cost}: NMS {@code ItemCost}. 조건 판정은 그대로 그 객체가 한다(서버 값으로 바꾸면 조건 일부가 빠진다). */
    public static void payment(AbstractContainerMenu menu, int slot, Object cost) {
        Objects.requireNonNull(cost, "cost");
        if (slot != 0 && slot != 1) throw new UnsupportedNmsCall("MerchantMenu#moveFromInventoryToPaymentSlot", "only the payment slots 0 and 1: " + slot);
        java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> test = item ->
                (boolean) NmsMenuCalls.call(cost, "test", ItemStack.class, ItemStack.fromFurnace(item, item.amount()));
        inner(menu, "payment", test, slot);
    }

    private static List<Object> holders(String registry, List<?> names) {
        List<Object> out = new ArrayList<>(names.size());
        for (Object name : names) out.add(holder(registry, (String) name));
        return List.copyOf(out);
    }

    private static Object holder(String registry, String name) {
        // 마법 부여는 데이터 팩 레지스트리 표가 아니라 자기 손 레지스트리를 쓴다
        Object values = registry.equals("minecraft:enchantment") ? NmsEnchantments.registry()
                : NmsDataDrivenRegistries.registry(registry).orElseThrow(() -> new IllegalStateException("no registry " + registry));
        Optional<?> found = (Optional<?>) NmsMenuCalls.call(values, "get", net.minecraft.resources.ResourceLocation.class,
                net.minecraft.resources.ResourceLocation.parse(name));
        return found.orElseThrow(() -> new IllegalStateException(name + " is not in " + registry));
    }
}

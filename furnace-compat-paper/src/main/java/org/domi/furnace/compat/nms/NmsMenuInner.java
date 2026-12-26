package org.domi.furnace.compat.nms;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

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
            var valueType = Class.forName("net.minecraft.world.item.enchantment.Enchantment", true, NmsMenuInner.class.getClassLoader());
            var make = type.getConstructor(valueType, int.class);   // 1.20.1 EnchantmentInstance 는 값을 바로 든다
            for (Object entry : found) {
                Object[] pair = (Object[]) entry;
                out.add(make.newInstance(NmsEnchantments.find((String) pair[0]), pair[1]));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /**
     * 석재 절단기의 레시피 목록(Paper 는 창이 쓰는 목록 그대로를 준다): 읽을 때마다 서버 창의 이름을 묻고, 고치면 서버 창에 쓴다.
     * 같은 이름에는 처음 본 객체를 계속 쓴다({@code /reload} 뒤에도 Paper 창은 옛 객체를 든다).
     */
    public static List<Object> recipes(AbstractContainerMenu menu) {
        synchronized (RECIPES) {
            return RECIPES.computeIfAbsent(menu, RecipeList::new);
        }
    }

    private static final Map<AbstractContainerMenu, List<Object>> RECIPES = new WeakHashMap<>();

    private static final class RecipeList extends AbstractList<Object> {
        private final WeakReference<AbstractContainerMenu> menu;
        private final Map<String, Object> seen = new ConcurrentHashMap<>();

        RecipeList(AbstractContainerMenu menu) { this.menu = new WeakReference<>(menu); }

        private List<String> ids() {
            List<?> found = (List<?>) inner(Objects.requireNonNull(menu.get()), "recipeIds", null, null);
            List<String> out = new ArrayList<>(found.size());
            for (Object id : found) out.add((String) id);
            return out;
        }

        private Object holder(String id) {
            return seen.computeIfAbsent(id, k -> {
                Object manager = NmsMenuCalls.call(net.minecraft.server.MinecraftServer.getServer(), "getRecipeManager");
                Optional<?> found = (Optional<?>) NmsMenuCalls.call(manager, "byKey", net.minecraft.resources.ResourceLocation.class,
                        new net.minecraft.resources.ResourceLocation(k));
                return found.orElseThrow(() -> new IllegalStateException(k + " is not a recipe of this server"));
            });
        }

        private String idOf(Object holder) {
            String id = NmsMenuCalls.call(holder, "id").toString();
            seen.put(id, holder);
            return id;
        }

        private void write(List<String> ids) { inner(Objects.requireNonNull(menu.get()), "setRecipeIds", ids, null); }

        @Override public Object get(int index) { return holder(ids().get(index)); }

        @Override public int size() { return ids().size(); }

        @Override public Object set(int index, Object element) {
            List<String> ids = ids();
            Object old = holder(ids.get(index));
            ids.set(index, idOf(element));
            write(ids);
            return old;
        }

        @Override public void add(int index, Object element) {
            List<String> ids = ids();
            ids.add(index, idOf(element));
            write(ids);
        }

        @Override public Object remove(int index) {
            List<String> ids = ids();
            Object old = holder(ids.get(index));
            ids.remove(index);
            write(ids);
            return old;
        }
    }

    /** 창의 상인의 거래 목록(상인의 목록과 같은 객체). */
    public static Object offers(AbstractContainerMenu menu) {
        var view = (org.bukkit.inventory.InventoryView) menu.furnaceServerBukkitView(org.bukkit.inventory.InventoryView.class);
        if (view.getTopInventory() instanceof org.bukkit.inventory.MerchantInventory top) {
            if (top.getMerchant() instanceof org.bukkit.craftbukkit.inventory.CraftMerchantCustom custom) return custom.getMerchant().getOffers();
            if (top.getMerchant() instanceof org.bukkit.craftbukkit.entity.CraftAbstractVillager villager) {
                return NmsMenuCalls.call(villager.getHandle(), "getOffers");
            }
        }
        throw new UnsupportedNmsCall("MerchantMenu#getOffers", "the merchant of this window is not available");
    }

    /** {@code cost}: NMS {@code ItemCost}. 조건 판정은 그대로 그 객체가 한다(서버 값으로 바꾸면 조건 일부가 빠진다). */
    public static void payment(AbstractContainerMenu menu, int slot, ItemStack cost) {
        Objects.requireNonNull(cost, "cost");
        if (slot != 0 && slot != 1) throw new UnsupportedNmsCall("MerchantMenu#moveFromInventoryToPaymentSlot", "only the payment slots 0 and 1: " + slot);
        java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> test = item ->
                !cost.isEmpty() && ItemStack.isSameItemSameTags(cost, ItemStack.fromFurnace(item, item.amount()));
        inner(menu, "payment", test, slot);
    }

    private static List<Object> holders(String registry, List<?> names) {
        List<Object> out = new ArrayList<>(names.size());
        for (Object name : names) out.add(holder(registry, (String) name));
        return List.copyOf(out);
    }

    private static Object holder(String registry, String name) {
        var id = new net.minecraft.resources.ResourceLocation(name);
        Optional<?> found;
        if (registry.equals("minecraft:banner_pattern")) {   // 1.20.1 현수막 무늬는 게임에 박힌 레지스트리(BuiltInRegistries.BANNER_PATTERN)
            var key = net.minecraft.resources.ResourceKey.createRegistryKey(new net.minecraft.resources.ResourceLocation(registry));
            Object values = ((Optional<?>) net.minecraft.core.RegistryAccess.SERVER.registry((net.minecraft.resources.ResourceKey) key)).orElse(null);
            if (values == null) throw new IllegalStateException("no registry " + registry);
            found = (Optional<?>) NmsMenuCalls.call(values, "getHolder", net.minecraft.resources.ResourceKey.class,
                    net.minecraft.resources.ResourceKey.create((net.minecraft.resources.ResourceKey) key, id));
        } else {
            // 마법 부여는 데이터 팩 레지스트리 표가 아니라 자기 손 레지스트리를 쓴다
            Object values = registry.equals("minecraft:enchantment") ? NmsEnchantments.registry()
                    : NmsDataDrivenRegistries.registry(registry).orElseThrow(() -> new IllegalStateException("no registry " + registry));
            found = (Optional<?>) NmsMenuCalls.call(values, "furnaceHolder", net.minecraft.resources.ResourceLocation.class, id);
        }
        return found.orElseThrow(() -> new IllegalStateException(name + " is not in " + registry));
    }
}

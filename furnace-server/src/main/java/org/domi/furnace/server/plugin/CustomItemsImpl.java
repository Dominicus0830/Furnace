// 공개 API CustomItems: 종류 키 → 건 플러그인·종류·서버 스택. 동작은 ItemBehaviorsImpl 이 키로 찾아 부르고, 명령은 CustomItemLookup 으로 꺼낸다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.custom.CustomItemSpec;
import org.domi.furnace.api.item.custom.CustomItemType;
import org.domi.furnace.api.item.custom.CustomItems;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CustomItemLookup;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;

final class CustomItemsImpl implements CustomItems, CustomItemLookup.Handler {

    /** 등록 하나: stack 은 키를 단 서버 스택 하나, api 는 같은 것의 API 값, behavior 는 ItemBehaviorsImpl 이 그대로 쓰는 등록. */
    private record Reg(FurnacePlugin plugin, CustomItemType type, org.domi.furnace.api.item.ItemStack api, ItemStack stack, ItemBehaviorsImpl.Reg behavior) {}

    private final PluginHost host;
    private final Map<String, Reg> regs = new ConcurrentHashMap<>();
    private boolean installed;

    CustomItemsImpl(PluginHost host) { this.host = host; }

    /** "testitem" → 플러그인 이름공간, "test:testitem" → 그대로. */
    private static String key(FurnacePlugin plugin, String name) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(name, "name");
        return name.indexOf(':') < 0 ? plugin.description().namespace() + ":" + name : name;
    }

    @Override
    public synchronized CustomItemType register(FurnacePlugin plugin, String name, CustomItemSpec spec, ItemBehavior behavior) {
        Objects.requireNonNull(spec, "spec");
        String key = key(plugin, name);
        ResourceId id = ResourceId.tryParse(key);
        if (id == null || id.path().isEmpty() || !id.toString().equals(key) || id.namespace().equals("minecraft") || id.namespace().equals("furnace")) {
            throw new IllegalArgumentException("invalid custom item name: " + name);
        }
        if (regs.containsKey(key)) throw new IllegalArgumentException("custom item type already registered: " + key);
        var items = host.core().world().itemRegistry();
        // 기본값과 같은 컴포넌트는 빼 둔다 — 명령으로 받은 것과 플러그인이 만든 것이 한 칸에 겹치게
        CustomItemType type = new CustomItemType(key, CustomItemSpec.of(ApiConvert.item(normalized(ApiConvert.item(spec.prototype(), items)), items)), behavior);
        ItemStack stack = ApiConvert.item(type.stack(), items);
        if (ItemTools.component(stack, "minecraft:max_damage") != null && ItemStackCodecs.maxStackSize(stack) > 1) {
            throw new IllegalArgumentException("item cannot be both damageable and stackable: " + key);
        }
        var api = ApiConvert.item(stack, items);
        ItemStack block = host.customBlocks().itemOf(key);
        if (block != null && !same(stack, block)) throw new IllegalArgumentException("custom block " + key + " uses a different item");
        regs.put(key, new Reg(plugin, type, api, stack, new ItemBehaviorsImpl.Reg(plugin, behavior)));
        changed();
        return type;
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String name) {
        String key = key(plugin, name);
        Reg r = regs.get(key);
        if (r == null || r.plugin() != plugin) return false;
        remove(key, r);
        changed();
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        boolean any = false;
        for (var e : Map.copyOf(regs).entrySet()) {
            if (e.getValue().plugin() != plugin) continue;
            remove(e.getKey(), e.getValue());
            any = true;
        }
        if (any) changed();
    }

    private void remove(String key, Reg r) {
        regs.remove(key);
        r.behavior().live = false;
    }

    /** 꺼낼 아이템이 생기거나 없어졌으면(사용자 블록의 아이템 포함) 입구를 끼우고 빼고, 클라이언트가 제안을 서버에 묻도록 명령 트리를 다시 보낸다. */
    synchronized void changed() {
        host.itemBehaviors().sync();
        boolean now = !regs.isEmpty() || !host.customBlocks().itemKeys().isEmpty();
        if (now == installed) return;
        installed = now;
        if (now) CustomItemLookup.install(this);
        else CustomItemLookup.uninstall(this);
        if (host.core().players().isEmpty()) return;
        // 잠금 밖(전역 스레드)에서 — 트리 전송 이벤트 처리기가 다시 등록을 부를 수 있다
        host.core().scheduler().global().execute(() -> { for (var p : host.core().players()) host.core().commands().sendCommands(p); });
    }

    boolean isEmpty() { return regs.isEmpty(); }

    /** 키의 동작 등록, 없으면 null. */
    ItemBehaviorsImpl.Reg behavior(String key) {
        Reg r = regs.get(key);
        return r == null ? null : r.behavior();
    }

    /** 같은 키의 사용자 블록이 다른 아이템을 쓰려 하면 IllegalArgumentException. */
    void checkBlockItem(String key, org.domi.furnace.api.item.ItemStack blockItem) {
        Reg r = regs.get(key);
        if (r == null || blockItem == null) return;
        if (!same(r.stack(), ApiConvert.item(blockItem, host.core().world().itemRegistry()))) throw new IllegalArgumentException("custom item " + key + " is a different item");
    }

    private static ItemStack normalized(ItemStack s) { return new ItemStack(s.itemId(), s.count(), s.patch().normalizedFor(ItemTools.itemName(s))); }

    private static boolean same(ItemStack a, ItemStack b) { return a.itemId() == b.itemId() && a.patch().equals(normalized(b).patch()); }

    // ------------------------------------------------------------------ 명령(CustomItemLookup)

    @Override
    public ItemStack lookup(String key) {
        Reg r = regs.get(key);
        return r != null ? r.stack() : host.customBlocks().itemOf(key);
    }

    @Override
    public Collection<ResourceId> keys() {
        var out = new java.util.TreeSet<ResourceId>();
        for (String k : regs.keySet()) out.add(ResourceId.parse(k));
        for (String k : host.customBlocks().itemKeys()) if (ResourceId.tryParse(k) != null) out.add(ResourceId.parse(k));
        return out;
    }

    // ------------------------------------------------------------------ 찾기(공개 API)

    @Override
    public Optional<CustomItemType> type(String key) {
        Reg r = regs.get(Objects.requireNonNull(key, "key"));
        return r == null ? Optional.empty() : Optional.of(r.type());
    }

    @Override
    public Optional<CustomItemType> typeOf(org.domi.furnace.api.item.ItemStack stack) {
        if (stack.isEmpty() || regs.isEmpty()) return Optional.empty();
        String key = host.itemBehaviors().keyOf(stack);
        return key == null ? Optional.empty() : type(key);
    }

    @Override
    public Collection<CustomItemType> types() {
        List<CustomItemType> out = new ArrayList<>(regs.size());
        for (Reg r : regs.values()) out.add(r.type());
        return out;
    }

    @Override
    public Optional<org.domi.furnace.api.item.ItemStack> stack(String key) {
        Reg r = regs.get(Objects.requireNonNull(key, "key"));
        if (r != null) return Optional.of(r.api());
        ItemStack block = host.customBlocks().itemOf(key);
        return block == null ? Optional.empty() : Optional.of(ApiConvert.item(block, host.core().world().itemRegistry()));
    }
}

// 바닐라 ServerAdvancementManager + AdvancementTree — 데이터 팩 advancement/ 를 읽어 트리를 만들고 화면 배치를 정한다.
// 순서: 파일 id(path → namespace) 순으로 HashMap(바닐라 ResourceLocation 해시)에 넣어 읽고, 과제 표도 그 해시 순서다.
package org.domi.furnace.server.advancement;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.loot.LootRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.ServerAdvancementManager", "net.minecraft.advancements.AdvancementTree"})
public final class AdvancementManager {

    private static final Logger log = LoggerFactory.getLogger(AdvancementManager.class);

    private final Map<ResourceId, Advancement> advancements;
    private final Map<ResourceId, AdvancementNode> nodes = new HashMap<>();
    private final Set<AdvancementNode> roots = new LinkedHashSet<>();

    private AdvancementManager(Map<ResourceId, Advancement> advancements) {
        this.advancements = Collections.unmodifiableMap(advancements);
    }

    /** 과제 원문 JSON(읽어 받아들인 것만 — NMS ServerAdvancementManager 다리가 Paper 코덱으로 다시 읽는다). 데이터 팩 것 다음 플러그인이 더한 차례. */
    private final Map<ResourceId, JsonElement> sources = new LinkedHashMap<>();
    /** 플러그인이 더한 과제(UnsafeValues.loadAdvancement), 더한 차례. */
    private final Set<ResourceId> added = new LinkedHashSet<>();
    private volatile org.domi.furnace.server.data.JsonSources sourceView;

    /** 원문 한 벌(이 매니저마다 한 객체 — 다시 읽기·더하기는 새 매니저라 새 객체). */
    public org.domi.furnace.server.data.JsonSources sources() {
        var v = sourceView;
        if (v == null) {
            synchronized (this) {
                if ((v = sourceView) == null) {
                    List<String> order = new ArrayList<>(sources.size());
                    Map<String, String> json = new LinkedHashMap<>();
                    for (var e : sources.entrySet()) if (!added.contains(e.getKey())) order.add(e.getKey().toString());
                    int fromPacks = order.size();
                    for (ResourceId id : added) order.add(id.toString());
                    for (var e : sources.entrySet()) json.put(e.getKey().toString(), e.getValue().toString());
                    sourceView = v = new org.domi.furnace.server.data.JsonSources(List.copyOf(order), fromPacks, Collections.unmodifiableMap(json));
                }
            }
        }
        return v;
    }

    /** 발전 과제 하나의 네트워크 바이트(바닐라 1.20.1: id + Advancement.Builder.serializeToNetwork) — 배치가 끝난 뒤 한 번 만든다. */
    private final Map<ResourceId, byte[]> encoded = new HashMap<>();

    byte[] encoded(ResourceId id) { return encoded.get(id); }

    /** 대기 조건 하나: 플레이어 표의 키(Listener)와 그 기준. */
    record IndexEntry(PlayerAdvancements.Listener listener, Criterion criterion) {}

    /**
     * inventory_changed 색인(매니저 단위 불변 표): 바뀐 칸의 아이템 → 그 아이템일 때만 맞을 수 있는 기준들(순서 없음).
     * 아이템 id 로 제한한 기준은 id 별로, 태그로 제한한 기준은 이 매니저가 읽을 때 쓴 LootRegistries(기준의 ItemPredicate 가
     * 파싱 때 잡아 둔 것과 같은 객체)로 만들 때 바로 풀어 그 태그의 아이템마다 넣는다. 레지스트리를 모르면(load 를 안 거친 매니저)
     * 태그 기준은 항상 후보(general). 아이템으로 거를 수 없는 나머지도 general.
     * 매니저가 새로 만들어지면(/reload) 색인도 새로 만든다.
     */
    record TriggerIndex(Map<String, List<IndexEntry>> byItem, List<IndexEntry> general) {}

    /** load 가 받은 레지스트리 — 기준 파싱에 쓴 것과 같다(태그 색인용). */
    private LootRegistries regs;

    private volatile TriggerIndex inventoryIndex;

    TriggerIndex inventoryIndex() {
        TriggerIndex idx = inventoryIndex;
        if (idx == null) {
            synchronized (this) {
                idx = inventoryIndex;
                if (idx == null) inventoryIndex = idx = buildInventoryIndex();
            }
        }
        return idx;
    }

    private TriggerIndex buildInventoryIndex() {
        Map<String, List<IndexEntry>> byItem = new HashMap<>();
        List<IndexEntry> general = new ArrayList<>();
        for (Advancement a : advancements.values()) {
            for (var e : a.criteria().entrySet()) {
                Criterion c = e.getValue();
                if (!c.trigger().equals("minecraft:inventory_changed")) continue;
                IndexEntry entry = new IndexEntry(new PlayerAdvancements.Listener(a.id(), e.getKey()), c);
                Criterion.InventoryKey key = c.inventoryKey();
                if (key == null) general.add(entry);
                else if (key.tag() != null) {
                    if (regs == null) general.add(entry);
                    else for (String member : regs.tag("minecraft:item", key.tag())) {
                        List<IndexEntry> l = byItem.computeIfAbsent(member, k -> new ArrayList<>());
                        if (l.isEmpty() || l.get(l.size() - 1) != entry) l.add(entry);   // 태그에 같은 아이템이 두 번 있어도 후보는 한 번
                    }
                } else for (String item : key.items()) byItem.computeIfAbsent(item, k -> new ArrayList<>()).add(entry);
            }
        }
        return new TriggerIndex(byItem, List.copyOf(general));
    }

    /** furnace.properties advancements.disabled(Spigot 과 같다): 과제 이름·네임스페이스·"*" 중 하나라도 적혀 있으면 읽지 않는다. */
    private static boolean disabled(ResourceId id) {
        String text = org.domi.furnace.server.config.PaperSettings.current().disabledAdvancements();
        if (text.isBlank()) return false;
        for (String part : text.split(",")) {
            String t = part.strip();
            if (t.equals("*") || t.equals(id.toString()) || t.equals(id.namespace())) return true;
        }
        return false;
    }

    public static AdvancementManager load(ResourceManager rm, LootRegistries regs, org.domi.furnace.server.loot.NetworkComponents items) {
        Map<ResourceId, JsonElement> prepared = new HashMap<>();
        String prefix = "advancements/";
        for (var e : rm.listResources("advancements", id -> id.path().endsWith(".json")).entrySet()) {
            ResourceId file = e.getKey();
            ResourceId id = file.withPath(file.path().substring(prefix.length(), file.path().length() - ".json".length()));
            if (disabled(id)) continue;
            try (InputStream in = e.getValue().open().get()) {
                prepared.put(id, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
            } catch (Exception ex) {
                log.error("Couldn't parse data file {} from {}", id, file, ex);
            }
        }
        Map<ResourceId, Advancement> parsed = new HashMap<>();
        Map<ResourceId, JsonElement> sources = new LinkedHashMap<>();
        for (var e : prepared.entrySet()) {
            try {
                parsed.put(e.getKey(), Advancement.parse(e.getKey(), e.getValue(), regs));
                sources.put(e.getKey(), e.getValue());
            } catch (RuntimeException ex) {
                log.error("Parsing error loading custom advancement {}: {}", e.getKey(), ex.getMessage());
            }
        }
        // 바닐라 AdvancementList.add: 부모가 이미 든 것부터 HashMap 에 넣는다. getAllAdvancements 순서가 이 HashMap 순서다(부모 없는 것은 빠진다)
        Map<ResourceId, Advancement> all = new HashMap<>();
        Map<ResourceId, Advancement> waiting = new HashMap<>(parsed);
        while (!waiting.isEmpty()) {
            boolean any = false;
            for (var it = waiting.values().iterator(); it.hasNext(); ) {
                Advancement a = it.next();
                if (a.parent() != null && !all.containsKey(a.parent())) continue;
                all.put(a.id(), a);
                it.remove();
                any = true;
            }
            if (!any) {
                log.error("Couldn't load advancements: {}", waiting.keySet());
                break;
            }
        }
        sources.keySet().retainAll(all.keySet());
        AdvancementManager m = new AdvancementManager(all);
        m.sources.putAll(sources);
        m.regs = regs;
        m.buildTree();
        for (AdvancementNode root : m.roots) if (root.advancement().display() != null) TreeNodePosition.run(root);
        for (Advancement a : m.advancements.values()) m.encoded.put(a.id(), encode(a, items));
        return m;
    }

    /** 표시 아이콘(바닐라 DisplayInfo.icon) — 태그까지 든 서버 스택. */
    public static org.domi.furnace.server.entity.ItemStack iconStack(DisplayInfo d, org.domi.furnace.server.loot.NetworkComponents items) {
        org.domi.furnace.server.loot.LootStack icon = new org.domi.furnace.server.loot.LootStack(d.iconItem, 1);
        if (d.iconTag != null) icon.setTag(d.iconTag.copy());
        return items.toItemStack(icon);
    }

    private static byte[] encode(Advancement a, org.domi.furnace.server.loot.NetworkComponents items) {
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        try {
            org.domi.furnace.server.net.io.Types.writeString(buf, a.id().toString());
            buf.writeBoolean(a.parent() != null);
            if (a.parent() != null) org.domi.furnace.server.net.io.Types.writeString(buf, a.parent().toString());
            DisplayInfo d = a.display();
            buf.writeBoolean(d != null);
            if (d != null) {
                var json = org.domi.furnace.api.text.serializer.JsonTextSerializer.json();
                org.domi.furnace.server.net.io.Types.writeText(buf, json.deserialize(d.title.toString()));
                org.domi.furnace.server.net.io.Types.writeText(buf, json.deserialize(d.description.toString()));
                var stack = iconStack(d, items);
                org.domi.furnace.server.item.ItemStackCodecs.writeStack(buf, stack);
                org.domi.furnace.server.net.io.Types.writeVarInt(buf, d.frame.ordinal());
                int flags = (d.background != null ? 1 : 0) | (d.showToast ? 2 : 0) | (d.hidden ? 4 : 0);
                buf.writeInt(flags);
                if (d.background != null) org.domi.furnace.server.net.io.Types.writeString(buf, d.background);
                buf.writeFloat(d.x);
                buf.writeFloat(d.y);
            }
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, a.criteria().size());   // 조건은 이름만 실린다
            for (String name : a.criteria().keySet()) org.domi.furnace.server.net.io.Types.writeString(buf, name);
            org.domi.furnace.server.net.io.Types.writeVarInt(buf, a.requirements().size());
            for (List<String> g : a.requirements()) {
                org.domi.furnace.server.net.io.Types.writeVarInt(buf, g.size());
                for (String n : g) org.domi.furnace.server.net.io.Types.writeString(buf, n);
            }
            buf.writeBoolean(a.sendsTelemetryEvent());
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    /** 바닐라 AdvancementTree.addAll — 부모가 먼저 들어간 것부터 차례로, 끝내 못 넣은 것은 오류로 남긴다. */
    private void buildTree() {
        List<Advancement> list = new ArrayList<>(advancements.values());
        while (!list.isEmpty()) {
            if (!list.removeIf(this::tryInsert)) {
                log.error("Couldn't load advancements: {}", list.stream().map(Advancement::id).toList());
                break;
            }
        }
        log.info("Loaded {} advancements", nodes.size());
    }

    private boolean tryInsert(Advancement a) {
        AdvancementNode parent = a.parent() == null ? null : nodes.get(a.parent());
        if (parent == null && a.parent() != null) return false;
        AdvancementNode node = new AdvancementNode(a, parent);
        if (parent != null) parent.children().add(node);
        nodes.put(a.id(), node);
        if (parent == null) roots.add(node);
        return true;
    }

    /** 이 매니저의 레지스트리로 과제 JSON 하나를 읽는다(바닐라 Advancement.CODEC). 틀리면 RuntimeException(코덱 오류 문구). */
    public Advancement parse(ResourceId id, JsonElement json) { return Advancement.parse(id, json, regs); }

    /**
     * Paper UnsafeValues#loadAdvancement: 과제 하나를 더한 새 매니저(json 은 그 원문). 옛 트리는 같은 순서로 다시 넣어 같은 모양이 되고,
     * 새 과제는 AdvancementTree.addAll(List.of(과제)) 처럼 넣는다(부모가 없으면 오류 로그, 표에는 남음). 넣었고 뿌리에 화면이 있으면 그 트리 배치를 다시 한다.
     */
    public AdvancementManager withAdded(Advancement a, JsonElement json, org.domi.furnace.server.loot.NetworkComponents items) {
        Map<ResourceId, Advancement> all = new HashMap<>(advancements);
        all.put(a.id(), a);
        AdvancementManager m = new AdvancementManager(all);
        m.sources.putAll(sources);
        m.added.addAll(added);
        m.sources.remove(a.id());
        m.added.remove(a.id());
        m.sources.put(a.id(), json);
        m.added.add(a.id());
        m.regs = regs;
        List<Advancement> old = new ArrayList<>(advancements.values());
        while (!old.isEmpty() && old.removeIf(m::tryInsert)) { }   // 옛 고아는 load 때 이미 알렸다
        if (m.tryInsert(a)) {
            AdvancementNode root = m.nodes.get(a.id()).root();
            if (root.advancement().display() != null) TreeNodePosition.run(root);
        } else {
            log.error("Couldn't load advancements: {}", List.of(a.id()));
        }
        log.info("Loaded {} advancements", m.nodes.size());
        for (Advancement x : m.advancements.values()) m.encoded.put(x.id(), encode(x, items));
        return m;
    }

    public Advancement get(ResourceId id) { return advancements.get(id); }

    /** 전부(트리에 못 들어간 고아 포함), 바닐라 순서. */
    public Collection<Advancement> all() { return advancements.values(); }

    public AdvancementNode node(ResourceId id) { return nodes.get(id); }

    public Set<AdvancementNode> roots() { return roots; }

    public int treeSize() { return nodes.size(); }
}

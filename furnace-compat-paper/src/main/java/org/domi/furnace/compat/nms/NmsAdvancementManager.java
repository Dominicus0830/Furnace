package org.domi.furnace.compat.nms;

import com.google.common.collect.ForwardingMap;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementList;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.world.level.storage.loot.LootDataManager;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 서버 발전 과제 표를 비추는 Paper {@code ServerAdvancementManager}(2026-12-20, {@code MinecraftServer.resources} 다리).
 * 서버 표가 바뀔 때마다(다시 읽기·플러그인이 더한 과제) 서버가 받아들인 원문 JSON 을 Paper {@code Advancement.Builder.fromJson} 으로 읽어 Paper 와 같은 순서로
 * 쌓는다: 데이터 팩 과제는 {@code apply} 처럼 한꺼번에 넣고 표시가 있는 뿌리마다 자리를 정하고, 플러그인이 더한 과제는 더한 차례로
 * {@code CraftMagicNumbers.loadAdvancement} 처럼 하나씩 넣는다. 공개 칸 {@code advancements} 도 지금 한 벌을 가리키는 보기다. 검사는 서버가 이미 했다.
 */
public final class NmsAdvancementManager extends ServerAdvancementManager {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ServerAdvancementManager.class);

    private record Snapshot(Internals.DataSources sources, AdvancementList list) {}

    private final LootDataManager loot;
    private volatile Snapshot snapshot;

    public NmsAdvancementManager(LootDataManager loot) {
        super(loot);
        this.loot = loot;
        this.advancements = new Live();
    }

    private AdvancementList list() {
        Internals.DataSources src = CompatInternals.get().advancementSources();
        Snapshot s = snapshot;
        if (s != null && s.sources() == src) return s.list();
        synchronized (this) {
            s = snapshot;
            if (s == null || s.sources() != src) snapshot = s = new Snapshot(src, build(src));
            return s.list();
        }
    }

    @Override
    public Advancement getAdvancement(ResourceLocation id) { return list().get(id); }

    @Override
    public Collection<Advancement> getAllAdvancements() { return list().getAllAdvancements(); }

    /** {@code advancements} 칸: 읽기는 지금 서버 표 한 벌, 더하고 빼기는 서버 표로 간다. */
    private final class Live extends AdvancementList {

        Live() {
            try {   // 공개 칸 advancements.advancements(표 그 자체)도 지금 한 벌을 보인다
                var f = AdvancementList.class.getField("advancements");
                f.setAccessible(true);
                f.set(this, new ForwardingMap<ResourceLocation, Advancement>() {
                    @SuppressWarnings("unchecked")
                    @Override protected Map<ResourceLocation, Advancement> delegate() { 
                        try {
                            return java.util.Collections.unmodifiableMap((Map<ResourceLocation, Advancement>) f.get(list()));
                        } catch (IllegalAccessException e) {
                            throw new IllegalStateException(e);
                        }
                    }
                });
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("AdvancementList#advancements", "the full shell AdvancementList is not loaded");
            }
        }

        @Override public Advancement get(ResourceLocation id) { return list().get(id); }

        @Override public Iterable<Advancement> getRoots() { return list().getRoots(); }

        @Override public Collection<Advancement> getAllAdvancements() { return list().getAllAdvancements(); }

        /** 바닐라처럼 부모가 먼저 들어가게 여러 번 돌며 서버에 넣는다. 끝내 부모가 없는 것은 바닐라와 같은 오류 줄. */
        @Override
        public void add(Map<ResourceLocation, Advancement.Builder> builders) {
            Map<ResourceLocation, Advancement.Builder> left = new HashMap<>(builders);
            while (!left.isEmpty()) {
                boolean moved = left.entrySet().removeIf(e -> e.getValue().canBuild(this::get)
                        && load(e.getKey(), e.getValue().serializeToJson().toString()));
                if (moved) continue;
                left.forEach((id, b) -> LOGGER.error("Couldn't load advancement {}: {}", id, b));
                return;
            }
        }

        private boolean load(ResourceLocation id, String json) {
            org.domi.furnace.compat.paper.Compat.furnace().advancements().load(id.toString(), json);
            return true;
        }

        @Override
        public void remove(Set<ResourceLocation> ids) {
            for (ResourceLocation id : ids) {
                if (get(id) == null) LOGGER.warn("Told to remove advancement {} but I don't know what that is", id);
                else org.domi.furnace.compat.paper.Compat.furnace().advancements().deleteFile(id.toString());
            }
        }

        @Override public void clear() { throw new UnsupportedNmsCall("AdvancementList#clear", "the server owns the advancement table - remove advancements one by one"); }
    }

    private AdvancementList build(Internals.DataSources src) {
        AdvancementList out = new AdvancementList();
        if (src == null) return out;
        List<String> order = src.order();
        int packs = Math.min(src.fromPacks(), order.size());
        Map<ResourceLocation, Advancement.Builder> made = new HashMap<>();
        for (int i = 0; i < packs; i++) {
            ResourceLocation id = new ResourceLocation(order.get(i));
            Advancement.Builder b = decode(id, src.json().get(order.get(i)));
            if (b != null) made.put(id, b);
        }
        out.add(made);
        for (Advancement root : out.getRoots()) if (root.getDisplay() != null) TreeNodePosition.run(root);
        for (int i = packs; i < order.size(); i++) {   // CraftMagicNumbers.loadAdvancement: 하나씩
            ResourceLocation id = new ResourceLocation(order.get(i));
            Advancement.Builder b = decode(id, src.json().get(order.get(i)));
            if (b != null) out.add(new HashMap<>(Map.of(id, b)));
        }
        return out;
    }

    private Advancement.Builder decode(ResourceLocation id, String json) {
        if (json == null) return null;   // 서버는 과제마다 원문을 가진다 — 없으면 표가 바뀌는 중에 지워진 것
        try {
            return Advancement.Builder.fromJson(com.google.gson.JsonParser.parseString(json).getAsJsonObject(), new DeserializationContext(id, loot));
        } catch (Exception e) {
            LOGGER.error("Parsing error loading custom advancement {}: {}", id, e.getMessage());   // Paper apply 와 같은 문구
            return null;
        }
    }
}

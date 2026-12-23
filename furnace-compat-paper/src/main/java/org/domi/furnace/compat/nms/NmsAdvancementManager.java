package org.domi.furnace.compat.nms;

import com.google.common.collect.ForwardingMap;
import com.google.common.collect.ImmutableMap;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 서버 발전 과제 표를 비추는 Paper {@code ServerAdvancementManager}(2026-12-20, {@code MinecraftServer.resources} 다리).
 * 서버 표가 바뀔 때마다(다시 읽기·플러그인이 더한 과제) 서버가 받아들인 원문 JSON 을 Paper {@code Advancement.CODEC} 으로 읽어 Paper 와 같은 순서로
 * 쌓는다: 데이터 팩 과제는 {@code apply} 처럼(HashMap, 트리에 한꺼번에 넣고 표시가 있는 뿌리마다 자리 계산), 플러그인이 더한 과제는 더한 차례로
 * {@code CraftMagicNumbers.loadAdvancement} 처럼(ImmutableMap 에 덧붙이고, 트리에 하나씩 넣고 그 뿌리 자리를 다시 계산). 공개 칸
 * {@code advancements} 도 지금 한 벌을 가리키는 보기다. 검사·"Loaded" 로그는 서버가 이미 했으므로 다시 하지 않는다.
 */
public final class NmsAdvancementManager extends ServerAdvancementManager {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ServerAdvancementManager.class);

    private record Snapshot(Internals.DataSources sources, Map<ResourceLocation, AdvancementHolder> advancements, AdvancementTree tree) {}

    private volatile Snapshot snapshot;

    public NmsAdvancementManager() {
        super(net.minecraft.core.RegistryAccess.SERVER);
        Fields.ADVANCEMENTS.set(this, new Live());
    }

    private Snapshot snapshot() {
        Internals.DataSources src = CompatInternals.get().advancementSources();
        Snapshot s = snapshot;
        if (s != null && s.sources() == src) return s;
        synchronized (this) {
            s = snapshot;
            if (s != null && s.sources() == src) return s;
            snapshot = s = Lib.build(src);
            return s;
        }
    }

    @Override
    public AdvancementHolder get(ResourceLocation id) { return snapshot().advancements().get(id); }

    @Override
    public AdvancementTree tree() { return snapshot().tree(); }

    @Override
    public Collection<AdvancementHolder> getAllAdvancements() { return snapshot().advancements().values(); }

    /** {@code advancements} 칸: 지금 서버 표 한 벌. */
    private final class Live extends ForwardingMap<ResourceLocation, AdvancementHolder> {
        @Override protected Map<ResourceLocation, AdvancementHolder> delegate() { return snapshot().advancements(); }
    }

    /** DFU 를 만지는 몸통 — DFU 가 붙은 뒤에만 링크된다(CompatLinkTest). */
    static final class Lib {

        private Lib() {}

        static Snapshot build(Internals.DataSources src) {
            if (src == null) return new Snapshot(null, Map.of(), new AdvancementTree());
            var ops = net.minecraft.resources.RegistryOps.create(NmsDataDrivenRegistries.Lib.jsonOps(), net.minecraft.core.RegistryAccess.SERVER);
            com.mojang.serialization.Codec<Advancement> codec = codec();
            List<String> order = src.order();
            int packs = Math.min(src.fromPacks(), order.size());
            // Paper apply: ImmutableMap.Builder(원문 순서) → new HashMap
            ImmutableMap.Builder<ResourceLocation, AdvancementHolder> builder = ImmutableMap.builder();
            for (int i = 0; i < packs; i++) {
                AdvancementHolder h = decode(codec, ops, order.get(i), src.json().get(order.get(i)));
                if (h != null) builder.put(h.id(), h);
            }
            Map<ResourceLocation, AdvancementHolder> map = new HashMap<>(builder.buildOrThrow());
            AdvancementTree tree = new AdvancementTree();
            tree.addAll(map.values());
            for (AdvancementNode root : tree.roots()) {
                if (root.holder().value().display().isPresent()) TreeNodePosition.run(root);
            }
            // CraftMagicNumbers.loadAdvancement: 하나씩
            for (int i = packs; i < order.size(); i++) {
                AdvancementHolder h = decode(codec, ops, order.get(i), src.json().get(order.get(i)));
                if (h == null) continue;
                map = ImmutableMap.<ResourceLocation, AdvancementHolder>builder().putAll(map).put(h.id(), h).build();
                tree.addAll(List.of(h));
                AdvancementNode node = tree.get(h.id());
                if (node != null) {
                    AdvancementNode root = node.root();
                    if (root.holder().value().display().isPresent()) TreeNodePosition.run(root);
                }
            }
            return new Snapshot(src, map, tree);
        }

        private static AdvancementHolder decode(com.mojang.serialization.Codec<Advancement> codec,
                                                com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> ops, String id, String json) {
            ResourceLocation key = ResourceLocation.parse(id);
            if (json == null) return null;   // 서버는 과제마다 원문을 가진다 — 없으면 표가 바뀌는 중에 지워진 것
            try {
                Advancement a = codec.parse(ops, com.google.gson.JsonParser.parseString(json)).getOrThrow(com.google.gson.JsonParseException::new);
                return new AdvancementHolder(key, a);
            } catch (Exception e) {
                LOGGER.error("Parsing error loading custom advancement {}: {}", key, e.getMessage());   // Paper apply 와 같은 문구
                return null;
            }
        }

        @SuppressWarnings("unchecked")
        private static com.mojang.serialization.Codec<Advancement> codec() {
            try {
                return (com.mojang.serialization.Codec<Advancement>) Advancement.class.getField("CODEC").get(null);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("ServerAdvancementManager", "the full shell Advancement is not loaded");
            }
        }
    }

    /** 껍데기(Paper) 공개 칸 — 이 클래스가 상속하므로 틀에 칸을 적을 수 없어(감싸개 검사) 이름으로 닿는다. */
    private static final class Fields {
        static final VarHandle ADVANCEMENTS;

        static {
            try {
                ADVANCEMENTS = MethodHandles.publicLookup().findVarHandle(ServerAdvancementManager.class, "advancements", Map.class);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("ServerAdvancementManager.advancements", "the full shell ServerAdvancementManager is not loaded");
            }
        }
    }
}

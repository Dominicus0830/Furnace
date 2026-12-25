// 발전 과제 API 구현 — 서버 AdvancementManager(데이터 팩)와 플레이어별 PlayerAdvancements 를 API 값으로 보여 준다.
package org.domi.furnace.server.plugin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.loot.NetworkComponents;
import org.domi.furnace.server.advancement.Advancement;
import org.domi.furnace.server.advancement.AdvancementManager;
import org.domi.furnace.server.advancement.DisplayInfo;
import org.domi.furnace.server.advancement.PlayerAdvancements;
import org.domi.furnace.server.data.ResourceId;

final class AdvancementsImpl implements Advancements {

    private final Supplier<AdvancementManager> manager;
    private final Supplier<NetworkComponents> items;
    /** 과제 더하기(load)·파일 지우기에 쓴다. 시험의 매니저만 든 구현은 null. */
    private final ServerCore core;

    AdvancementsImpl(Supplier<AdvancementManager> manager, Supplier<NetworkComponents> items) { this(manager, items, null); }

    private AdvancementsImpl(Supplier<AdvancementManager> manager, Supplier<NetworkComponents> items, ServerCore core) {
        this.manager = manager;
        this.items = items;
        this.core = core;
    }

    /** 서버 핵심의 현재 데이터 팩(리로드하면 바뀐다)을 따라간다. */
    static AdvancementsImpl of(ServerCore core) {
        return new AdvancementsImpl(() -> core.dataPacks() == null ? null : core.dataPacks().advancements(),
                () -> core.dataPacks().network(), core);
    }

    /** Paper getBukkitDataPackFolder + "data/<이름공간>/advancements/<경로>.json"(1.21 은 advancement 폴더를 읽지만 Paper 는 옛 이름에 쓴다). */
    private java.nio.file.Path bukkitFile(ResourceId id) {
        var dir = core == null || core.dataPacks() == null ? null : core.dataPacks().repository().worldPacksDir();
        if (dir == null) return null;
        return dir.resolve("bukkit").resolve("data").resolve(id.namespace()).resolve("advancements").resolve(id.path() + ".json");
    }

    @Override
    public boolean load(String key, String json) {
        var dp = core == null ? null : core.dataPacks();
        if (dp == null || dp.advancements() == null) return false;
        ResourceId id = ResourceId.parse(key);
        com.google.gson.JsonElement element = new com.google.gson.Gson().fromJson(json, com.google.gson.JsonElement.class);
        Advancement a;
        try {
            a = dp.advancements().parse(id, element);
        } catch (com.google.gson.JsonParseException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new com.google.gson.JsonParseException(e.getMessage());
        }
        var added = dp.advancements().withAdded(a, element, dp.network());
        dp.replaceAdvancements(added);
        var file = bukkitFile(id);
        if (file != null) {
            try {
                java.nio.file.Files.createDirectories(file.getParent());
                java.nio.file.Files.writeString(file, json, java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException e) {
                org.slf4j.LoggerFactory.getLogger("Minecraft").error("Error saving advancement " + key, e);
            }
        }
        for (var p : core.players()) {
            PlayerAdvancements adv = p.advancements();
            if (adv != null) adv.reload(added);   // 보내기는 다음 틱 flushDirty
        }
        return true;
    }

    @Override
    public boolean deleteFile(String key) {
        var file = bukkitFile(ResourceId.parse(key));
        return file != null && file.toFile().delete();
    }

    private AdvancementManager manager() { return manager.get(); }

    /** 플러그인이 넘긴 id 문자열 → 키. 모양이 틀리면 null(없는 과제). */
    private static ResourceId id(String key) {
        if (key == null) return null;
        try {
            return ResourceId.parse(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Advancement find(String key) {
        var m = manager();
        var id = id(key);
        return m == null || id == null ? null : m.get(id);
    }

    @Override
    public List<String> keys() {
        var m = manager();
        List<String> out = new ArrayList<>();
        if (m != null) for (Advancement a : m.all()) out.add(a.id().toString());
        return out;
    }

    @Override
    public Info get(String key) {
        var a = find(key);
        if (a == null) return null;
        var d = a.display();
        return new Info(a.id().toString(), List.copyOf(a.criteria().keySet()), d == null ? null : display(d), PlayerAdvancements.name(a),
                a.parent() == null ? null : a.parent().toString(), a.requirements());
    }

    private Display display(DisplayInfo d) {
        var json = JsonTextSerializer.json();
        Text title = json.deserialize(d.title().toString());
        Text description = json.deserialize(d.description().toString());
        var icon = ChunkInternalsImpl.apiItem(AdvancementManager.iconStack(d, items.get()));
        return new Display(title, description, icon, Frame.values()[d.frame().ordinal()], d.showToast(), d.announceChat(), d.hidden(),
                d.x(), d.y(), d.background(), PlayerAdvancements.decorateName(d));
    }

    @Override
    public List<String> children(String key) {
        var m = manager();
        var id = id(key);
        var node = m == null || id == null ? null : m.node(id);
        List<String> out = new ArrayList<>();
        if (node != null) for (var c : node.children()) out.add(c.advancement().id().toString());
        return out;
    }

    @Override
    public String root(String key) {
        var m = manager();
        var id = id(key);
        var node = m == null || id == null ? null : m.node(id);
        return node == null ? null : node.root().advancement().id().toString();
    }

    @Override
    public Progress progress(Player player, String key) {
        var a = find(key);
        if (a == null || !(player instanceof PlayerHandle ph)) return null;
        var data = ph.handle().advancements();
        return data == null ? null : new ProgressImpl(data, a);
    }

    private static final class ProgressImpl implements Progress {
        private final PlayerAdvancements data;
        private final Advancement advancement;

        ProgressImpl(PlayerAdvancements data, Advancement advancement) {
            this.data = data;
            this.advancement = advancement;
        }

        private org.domi.furnace.server.advancement.AdvancementProgress handle() { return data.getOrStartProgress(advancement); }

        @Override public boolean isDone() { return handle().isDone(); }

        @Override public boolean award(String criterion) { return data.award(advancement, criterion); }

        @Override public boolean revoke(String criterion) { return data.revoke(advancement, criterion); }

        @Override
        public Instant dateAwarded(String criterion) { return handle().obtained(criterion); }

        @Override public List<String> remainingCriteria() { return handle().remainingCriteria(); }

        @Override public List<String> awardedCriteria() { return handle().completedCriteria(); }

        @Override
        public Snapshot snapshot() {
            synchronized (data) {   // 진행 맵은 PlayerAdvancements 잠금 아래에서 바뀐다
                var h = handle();
                var names = h.criteriaNames();
                List<Instant> dates = new java.util.ArrayList<>(names.size());
                for (String n : names) dates.add(h.obtained(n));
                return new Snapshot(names, dates, h.requirements());
            }
        }
    }
}

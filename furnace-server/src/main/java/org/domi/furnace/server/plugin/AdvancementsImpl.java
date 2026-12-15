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

    AdvancementsImpl(Supplier<AdvancementManager> manager, Supplier<NetworkComponents> items) {
        this.manager = manager;
        this.items = items;
    }

    /** 서버 핵심의 현재 데이터 팩(리로드하면 바뀐다)을 따라간다. */
    static AdvancementsImpl of(ServerCore core) {
        return new AdvancementsImpl(() -> core.dataPacks() == null ? null : core.dataPacks().advancements(),
                () -> core.dataPacks().network());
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
                a.parent() == null ? null : a.parent().toString());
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
    }
}

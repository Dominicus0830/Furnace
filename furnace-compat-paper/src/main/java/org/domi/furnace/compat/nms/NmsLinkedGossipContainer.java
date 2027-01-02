package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoublePredicate;
import java.util.function.Predicate;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.Villager;

/**
 * Paper {@code Villager.gossips}(2026-12-22): 주민의 소문 표는 서버 주민이 들고 있고, 이 보기는 Paper 처럼 {@link GossipContainer} 이면서 공개 메서드를 서버 표로 넘긴다
 * ({@code EntityEdit.OnGossip} — 주민 주인 스레드). 읽을 때마다 서버 표를 Paper 가 쓰는 공개 필드 {@code gossips} 에 사본으로 다시 채워 Paper 몸통(getReputation·
 * store 등)이 그대로 돈다. 쓰기는 서버 표에 한 뒤 다시 채운다. {@code transferFrom} 은 Paper 몸통이 임시 표에 고르고(플러그인의 난수 순서 그대로) 결과를 큰 값으로 합친다.
 * 차이: 필드 {@code gossips} 의 사본을 고쳐도 서버에는 닿지 않는다(메서드로만 쓴다).
 */
public final class NmsLinkedGossipContainer extends GossipContainer {

    private static final GossipType[] TYPES = GossipType.values();

    private final Villager villager;

    private NmsLinkedGossipContainer(Villager villager) {
        this.villager = villager;
    }

    /** 필드 읽기: 주민마다 같은 보기(Paper 도 주민마다 하나다). */
    public static GossipContainer of(Villager self) {
        NmsLinkedGossipContainer v = self.furnacePaperValue("view:gossips", () -> new NmsLinkedGossipContainer(self));   // 전역 약한 맵에 두면 보기가 주민을 붙들어 영영 안 지워진다
        v.refresh();   // 저장 코덱(CODEC)은 공개 메서드를 거치지 않고 사본 칸을 바로 읽는다
        return v;
    }

    private Object edit(String op, UUID target, int type, int value) {
        return villager.furnaceGossipEdit("Villager#gossips." + op, op, target, type, value);
    }

    /** 서버 표를 공개 필드로 다시 채운다(Paper 몸통이 읽는 칸). */
    @SuppressWarnings("unchecked")
    private void refresh() {
        Map<UUID, int[]> snapshot = (Map<UUID, int[]>) edit("entries", null, 0, 0);
        this.gossips.clear();
        snapshot.forEach((target, values) -> {
            for (int i = 0; i < values.length; i++) if (values[i] != 0) super.add(target, TYPES[i], values[i]);
        });
    }

    @Override
    public Map<UUID, Object2IntMap<GossipType>> getGossipEntries() {
        refresh();
        return super.getGossipEntries();
    }

    @Override
    public void decay() {
        edit("decay", null, 0, 0);
        refresh();
    }

    @Override
    public void transferFrom(GossipContainer other, RandomSource random, int count) {
        if (other instanceof NmsLinkedGossipContainer l) l.refresh();
        GossipContainer picked = new GossipContainer();
        picked.transferFrom(other, random, count);
        picked.getGossipEntries().forEach((target, byType) -> byType.object2IntEntrySet().forEach(e -> edit("mergeMax", target, e.getKey().ordinal(), e.getIntValue())));
        refresh();
    }

    @Override
    public int getReputation(UUID target, Predicate<GossipType> filter) {
        refresh();
        return super.getReputation(target, filter);
    }

    @Override
    public long getCountForType(GossipType type, DoublePredicate predicate) {
        refresh();
        return super.getCountForType(type, predicate);
    }

    @Override
    public void add(UUID target, GossipType type, int value) {
        edit("add", target, type.ordinal(), value);
        refresh();
    }

    @Override
    public void remove(UUID target, GossipType type, int value) {
        edit("add", target, type.ordinal(), -value);
        refresh();
    }

    @Override
    public void remove(UUID target, GossipType type) {
        edit("removeType", target, type.ordinal(), 0);
        refresh();
    }

    @Override
    public void remove(GossipType type) {
        edit("removeType", null, type.ordinal(), 0);
        refresh();
    }

    @Override
    public void clear() {
        for (UUID target : java.util.List.copyOf(getGossipEntries().keySet())) for (int i = 0; i < TYPES.length; i++) edit("removeType", target, i, 0);
        refresh();
    }

    @Override
    public void putAll(GossipContainer other) {
        other.getGossipEntries().forEach((target, byType) -> byType.object2IntEntrySet().forEach(e -> edit("put", target, e.getKey().ordinal(), e.getIntValue())));
        refresh();
    }

    @Override
    public GossipContainer copy() {
        refresh();
        return super.copy();
    }
}

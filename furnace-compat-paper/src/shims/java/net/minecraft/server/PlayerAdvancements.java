package net.minecraft.server;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * 플레이어 발전 과제 보기(Mojang 이름 shim, 2026-12-18): 진행은 서버 발전 과제(world/advancements/&lt;uuid&gt;.json 의 서버 {@code PlayerAdvancements})가
 * 가진다 — 달성·취소·보내기·탭 고르기·저장을 그 길로 보낸다. {@code ServerPlayer.advancements} 리다이렉트가 플레이어마다 하나를 준다
 * ({@code NmsAdvancements.playerAdvancements}). 트리거({@code CriteriaTriggers.*.trigger})는 이 객체를 거치지 않고 서버 트리거로 간다
 * (연결 줄 8-server-commands-stats.links).
 * 진행 객체({@code getOrStartProgress})는 서버 진행을 부를 때마다 비추는 {@code NmsAdvancementProgress}(과제마다 하나).
 * <p>Paper 와 다른 점: 리스너 표({@code criterionData})는 Paper 처럼 있지만 바닐라 과제의 리스너는 서버가 들어 비어서 시작한다 —
 * 플러그인이 붙인 리스너(자기 트리거)는 Paper 몸통 그대로 돈다.
 * 월드 밖 플레이어(플러그인이 만든 가짜 플레이어)는 서버 발전 과제가 없어 달성·취소가 늘 거짓이다(Paper 는 저장되지 않는 메모리 진행을 든다).
 */
class PlayerAdvancements {

    private ServerPlayer player;

    /** Paper criterionData: 트리거마다 이 플레이어의 리스너(SimpleCriterionTrigger 의 Paper 몸통이 읽고 쓴다). 바닐라 과제의 리스너는 서버가 든다. */
    public final java.util.Map<Object, java.util.Set<Object>> criterionData = new java.util.IdentityHashMap<>();

    private final java.util.Map<String, net.minecraft.advancements.AdvancementProgress> furnaceProgress = new java.util.concurrent.ConcurrentHashMap<>();

    /** 호환 모듈 전용. */
    public PlayerAdvancements(ServerPlayer player) {
        super();
        this.player = java.util.Objects.requireNonNull(player, "player");
    }

    /** 바닐라 setPlayer: 되살아난 플레이어 객체로 바꿔 단다(같은 진행). */
    public void setPlayer(ServerPlayer player) { this.player = java.util.Objects.requireNonNull(player, "player"); }

    private org.domi.furnace.api.entity.Player api() {
        ServerPlayer p = player;
        return p.furnaceDetached() ? null : (org.domi.furnace.api.entity.Player) p.getBukkitEntity().furnaceHandle();
    }

    private org.domi.furnace.api.advancement.Advancements.Progress progress(AdvancementHolder advancement) {
        return progress(advancement.id().toString());
    }

    private org.domi.furnace.api.advancement.Advancements.Progress progress(String id) {
        var api = api();
        return api == null ? null : org.domi.furnace.api.Furnace.server().advancements().progress(api, id);
    }

    /** 바닐라 getOrStartProgress: 그 과제의 진행(같은 과제면 같은 객체, 서버 진행을 비춘다 — 모르는 과제·월드 밖 플레이어는 빈 진행). */
    public net.minecraft.advancements.AdvancementProgress getOrStartProgress(AdvancementHolder advancement) {
        return furnaceProgress.computeIfAbsent(advancement.id().toString(),
                id -> new org.domi.furnace.compat.nms.NmsAdvancementProgress(() -> progress(id)));
    }

    /** 바닐라 stopListening: 모든 트리거에서 이 플레이어의 리스너를 떼고(Paper 몸통), 서버 리스너도 뗀다 — 다시 붙이는 것은 reload. */
    public void stopListening() {
        org.domi.furnace.compat.nms.NmsAdvancements.removeTriggerListeners(this);
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsStopListening(api);
    }

    /** 바닐라 reload: 리스너를 떼고 저장 파일을 지금 과제 표로 다시 읽는다(저장하지 않은 진행은 버린다). 과제 표는 서버 것이라 인자는 쓰지 않는다. */
    public void reload(ServerAdvancementManager manager) {
        stopListening();
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsReload(api);
    }

    /** 바닐라 award: 그 기준을 달성(이미 했거나 없는 기준이면 거짓). 과제를 다 이루면 서버가 보상·알림·이벤트를 바닐라 순서대로 낸다. */
    public boolean award(AdvancementHolder advancement, String criterionName) {
        var p = progress(advancement);
        return p != null && p.award(criterionName);
    }

    /** 바닐라 revoke: 그 기준을 취소(안 했거나 없는 기준이면 거짓). */
    public boolean revoke(AdvancementHolder advancement, String criterionName) {
        var p = progress(advancement);
        return p != null && p.revoke(criterionName);
    }

    /** 바닐라 비공개 asData: 하나라도 이룬 진행. */
    private PlayerAdvancements.Data asData() { return org.domi.furnace.compat.nms.NmsAdvancementData.read(PlayerAdvancements.Data.CODEC, api()); }

    /** 바닐라 비공개 applyFrom: 보상·알림 없이 진행만 덮어 넣는다. */
    private void applyFrom(ServerAdvancementManager manager, PlayerAdvancements.Data data) {
        org.domi.furnace.compat.nms.NmsAdvancementData.apply(PlayerAdvancements.Data.CODEC, api(), data);
    }

    /** 바닐라 비공개 startProgress: 그 진행을 과제의 조건에 맞춰 서버에 넣는다. */
    private void startProgress(AdvancementHolder advancement, net.minecraft.advancements.AdvancementProgress progress) {
        progress.update(advancement.value().requirements());
        org.domi.furnace.compat.nms.NmsAdvancementData.apply(api(), advancement, progress);
    }

    /** 바닐라 비공개 load: 저장 파일을 지금 과제 표로 다시 읽는다. */
    private void load(ServerAdvancementManager manager) {
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsReload(api);
    }

    private void markForVisibilityUpdate(AdvancementHolder advancement) {
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsMarkVisibility(api, advancement.id().toString());
    }

    /** 처음 쓸 때 서버가 보이는 집합을 베낀다. 여기서 바꾼 것은 서버로 보내지 않는다(서버는 같은 식으로 스스로 센다). */
    private java.util.Set<String> furnaceVisible;

    private void updateTreeVisibility(net.minecraft.advancements.AdvancementNode root, java.util.Set<AdvancementHolder> added,
                                      java.util.Set<net.minecraft.resources.ResourceLocation> removed) {
        if (furnaceVisible == null) {
            var api = api();
            furnaceVisible = new java.util.HashSet<>(api == null ? java.util.Set.<String>of() : org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsVisible(api));
        }
        net.minecraft.server.advancements.AdvancementVisibilityEvaluator.evaluateVisibility(root, node -> getOrStartProgress(node.holder()).isDone(),
                (node, visible) -> {
                    AdvancementHolder holder = node.holder();
                    if (visible) {
                        if (furnaceVisible.add(holder.id().toString())) added.add(holder);
                    } else if (furnaceVisible.remove(holder.id().toString())) removed.add(holder.id());
                });
    }

    /** 바닐라 flushDirty: 바뀐 진행을 그 플레이어에게 바로 보낸다(서버가 틱마다도 보낸다). 인자 플레이어는 바닐라처럼 받는 쪽이다. */
    public void flushDirty(ServerPlayer player) {
        if (player.furnaceDetached()) return;
        org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsFlush((org.domi.furnace.api.entity.Player) player.getBukkitEntity().furnaceHandle());
    }

    /** 바닐라 setSelectedTab: 보이는 뿌리 과제면 그 탭, 아니면 없음 — 바뀌면 알린다. */
    public void setSelectedTab(AdvancementHolder advancement) {
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsSelectTab(api, advancement == null ? null : advancement.id().toString());
    }

    /** 바닐라 save: 진행을 지금 파일에 쓴다. */
    public void save() {
        var api = api();
        if (api != null) org.domi.furnace.compat.nms.NmsChunks.bridge().advancementsSave(api);
    }
}

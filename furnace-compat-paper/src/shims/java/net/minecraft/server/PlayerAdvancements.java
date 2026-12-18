package net.minecraft.server;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * 플레이어 발전 과제 보기(Mojang 이름 shim, 2026-12-18): 진행은 서버 발전 과제(world/advancements/&lt;uuid&gt;.json 의 서버 {@code PlayerAdvancements})가
 * 가진다 — 달성·취소·보내기·탭 고르기·저장을 그 길로 보낸다. {@code ServerPlayer.advancements} 리다이렉트가 플레이어마다 하나를 준다
 * ({@code NmsAdvancements.playerAdvancements}). 트리거({@code CriteriaTriggers.*.trigger})는 이 객체를 거치지 않고 서버 트리거로 간다
 * (연결 줄 8-server-commands-stats.links).
 * <p>Paper 와 다른 점: 트리거 리스너 표({@code criterionData})·진행 객체({@code getOrStartProgress})·파일 다시 읽기({@code reload})·리스너 떼기({@code stopListening})는 없다(부르면 던진다 — 서버가 진행을 들고, NMS 진행 객체는 다음 차례 후보).
 * 월드 밖 플레이어(플러그인이 만든 가짜 플레이어)는 서버 발전 과제가 없어 달성·취소가 늘 거짓이다(Paper 는 저장되지 않는 메모리 진행을 든다).
 */
class PlayerAdvancements {

    private ServerPlayer player;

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
        var api = api();
        return api == null ? null : org.domi.furnace.api.Furnace.server().advancements().progress(api, advancement.id().toString());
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

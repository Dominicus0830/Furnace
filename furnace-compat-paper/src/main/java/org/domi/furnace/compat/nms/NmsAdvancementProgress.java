package org.domi.furnace.compat.nms;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.network.FriendlyByteBuf;
import org.domi.furnace.api.advancement.Advancements;

/**
 * 한 플레이어·한 과제의 NMS 진행 보기({@code PlayerAdvancements.getOrStartProgress}, 2026-12-18): 진행은 서버 발전 과제가 들고,
 * 이 객체는 부를 때마다 서버 진행 한 장({@link Advancements.Snapshot})을 떠서 바닐라 AdvancementProgress 와 같은 답을 낸다 —
 * 같은 플레이어·같은 과제면 같은 객체이고, 서버에서 바뀐 진행이 바로 보인다(바닐라처럼 살아 있는 객체).
 * <p>바닐라와 다른 점: {@code grantProgress}·{@code revokeProgress} 는 서버 award·revoke 로 간다(바닐라는 진행 객체만 바꾸고 보상·알림은
 * {@code PlayerAdvancements.award} 가 낸다 — 진행 객체만 바꾸는 길이 서버에 없다). {@code update} 는 서버 과제 정의가 정하므로 아무 일도 하지 않는다.
 * {@code getCriterion} 은 그때의 달성 시각을 든 새 CriterionProgress 를 준다.
 */
public final class NmsAdvancementProgress extends AdvancementProgress {

    private static final Advancements.Snapshot EMPTY = new Advancements.Snapshot(List.of(), List.of(), List.of());

    private final Supplier<Advancements.Progress> progress;

    /** 호환 모듈 전용(손 PlayerAdvancements 가 과제마다 하나 만든다). progress 는 서버 진행, 없으면(모르는 과제·월드 밖 플레이어) null. */
    public NmsAdvancementProgress(Supplier<Advancements.Progress> progress) {
        super();
        this.progress = progress;
    }

    private Advancements.Snapshot snap() {
        var p = progress.get();
        return p == null ? EMPTY : p.snapshot();
    }

    private static boolean done(Advancements.Snapshot s, String criterion) {
        int i = s.criteria().indexOf(criterion);
        return i >= 0 && s.obtained().get(i) != null;
    }

    /** 바닐라 countCompletedRequirements: 하나라도 이룬 요구사항 묶음 수. */
    private static int completedRequirements(Advancements.Snapshot s) {
        int n = 0;
        for (List<String> group : s.requirements()) {
            for (String c : group) {
                if (done(s, c)) { n++; break; }
            }
        }
        return n;
    }

    /** 서버 과제 정의가 요구사항을 정한다 — 바닐라처럼 진행을 고쳐 맞출 것이 없다. */
    public void update(Map<String, net.minecraft.advancements.Criterion> criteria, String[][] requirements) {}

    public boolean isDone() {
        var p = progress.get();
        return p != null && p.isDone();
    }

    public boolean hasProgress() {
        for (Instant t : snap().obtained()) if (t != null) return true;
        return false;
    }

    public boolean grantProgress(String criterion) {
        var p = progress.get();
        return p != null && p.award(criterion);
    }

    public boolean revokeProgress(String criterion) {
        var p = progress.get();
        return p != null && p.revoke(criterion);
    }

    public CriterionProgress getCriterion(String criterion) {
        var s = snap();
        int i = s.criteria().indexOf(criterion);
        if (i < 0) return null;
        Instant t = s.obtained().get(i);
        return criterion(t);
    }

    /** 달성 시각을 든 바닐라 기준 진행(1.20.1 에는 시각을 받는 생성자가 없고 저장 글은 초까지라, 밀리초가 남는 통신 꼴로 만든다). */
    private static CriterionProgress criterion(Instant t) {
        if (t == null) return new CriterionProgress();
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeBoolean(true);
        buf.writeLong(t.toEpochMilli());
        return CriterionProgress.fromNetwork(buf);
    }

    public float getPercent() {
        var s = snap();
        if (s.criteria().isEmpty()) return 0.0F;
        return (float) completedRequirements(s) / (float) s.requirements().size();
    }

    public String getProgressText() {
        var s = snap();
        if (s.criteria().isEmpty()) return null;
        int total = s.requirements().size();
        if (total <= 1) return null;
        return completedRequirements(s) + "/" + total;
    }

    public Iterable<String> getRemainingCriteria() {
        var s = snap();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < s.criteria().size(); i++) if (s.obtained().get(i) == null) out.add(s.criteria().get(i));
        return out;
    }

    public Iterable<String> getCompletedCriteria() {
        var s = snap();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < s.criteria().size(); i++) if (s.obtained().get(i) != null) out.add(s.criteria().get(i));
        return out;
    }

    public Date getFirstProgressDate() {
        Instant min = null;
        for (Instant t : snap().obtained()) if (t != null && (min == null || t.isBefore(min))) min = t;
        return min == null ? null : Date.from(min);
    }

    /** 바닐라 compareTo: 처음 달성한 시각이 이른 쪽이 앞, 아무것도 안 이룬 쪽이 뒤. */
    public int compareTo(AdvancementProgress other) {
        Date a = getFirstProgressDate(), b = other.getFirstProgressDate();
        if (a == null && b != null) return 1;
        if (a != null && b == null) return -1;
        return a == null ? 0 : a.compareTo(b);
    }

    private Map<String, CriterionProgress> criteria(Advancements.Snapshot s) {
        Map<String, CriterionProgress> m = new LinkedHashMap<>();
        for (int i = 0; i < s.criteria().size(); i++) {
            Instant t = s.obtained().get(i);
            m.put(s.criteria().get(i), criterion(t));
        }
        return m;
    }

    /** 바닐라 serializeToNetwork: 기준 이름 → 달성 시각(진행 맵 순서). */
    public void serializeToNetwork(FriendlyByteBuf buf) {
        buf.writeMap(criteria(snap()), FriendlyByteBuf::writeUtf, (b, c) -> c.serializeToNetwork(b));
    }

    @Override
    public String toString() {
        var s = snap();
        return "AdvancementProgress{criteria=" + criteria(s) + ", requirements=" + s.requirements() + "}";
    }
}

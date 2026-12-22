// Paper PaperLootableInventoryData: 전리품 용기(상자류 블록 엔티티·상자 수레·상자 배)의 다시 채우기 기록.
// 마지막으로 채운 때·다음 채울 때(벽시계 밀리초)·다시 채운 횟수·털어 간 플레이어. 저장은 루트 "Paper.LootableData".
// 판정 순서·난수(java.util.Random 하나, 씨앗 없음)·NBT 읽기(있는 칸만 덮어씀)까지 Paper 1.21.1 과 같다.
package org.domi.furnace.server.loot;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.config.LootableSettings;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class LootableData {

    private static final Random RANDOM = new Random();

    public static final String ROOT = "Paper.LootableData";
    private static final String LAST_FILL = "lastFill";
    private static final String NEXT_REFILL = "nextRefill";
    private static final String NUM_REFILLS = "numRefills";
    private static final String LOOTED_PLAYERS = "lootedPlayers";

    private long lastFill = -1;
    private long nextRefill = -1;
    private int numRefills = 0;
    private Map<UUID, Long> lootedPlayers;

    /** Paper LootableInventoryReplenishEvent 자리: 다시 채우기 직전, 연 플레이어와 "털 수 있는가"(취소 초기값의 반대)를 받아 채울지 정한다. */
    @FunctionalInterface
    public interface ReplenishGate {
        boolean allow(boolean canPlayerLoot);

        ReplenishGate NONE = canLoot -> canLoot;
    }

    public long lastFill() { return lastFill; }

    /** 호환 필드 리다이렉트(Paper lastFill 대입)용 — 바닐라 필드 대입처럼 값만 바꾼다. */
    public void setLastFill(long v) { this.lastFill = v; }

    public void setNumRefills(int v) { this.numRefills = v; }

    public long nextRefill() { return nextRefill; }

    public int numRefills() { return numRefills; }

    /** Paper setNextRefill: 이전 값을 돌려준다. */
    public long setNextRefill(long next) {
        long prev = this.nextRefill;
        this.nextRefill = next;
        return prev;
    }

    /**
     * Paper shouldReplenish: 표가 있을 때 지금 채울지. 처음 채우기거나 다시 채우기가 꺼져 있으면 늘 참(바닐라).
     * 다시 채우기는 플레이어가 열 때만, 예약돼 있고, 횟수 상한 안이고, 시간이 됐을 때 — 마지막으로 이벤트(gate)가 정한다.
     */
    public boolean shouldReplenish(boolean hasLootTable, LootableSettings cfg, UUID opener, ReplenishGate gate) {
        if (!hasLootTable) return false;
        if (this.lastFill == -1 || !cfg.autoReplenish()) return true;
        if (opener == null) return false;
        if (this.nextRefill == -1) return false;
        if (cfg.maxRefills() != -1 && this.numRefills >= cfg.maxRefills()) return false;
        if (this.nextRefill > System.currentTimeMillis()) return false;
        return gate.allow(canPlayerLoot(opener, cfg));
    }

    /**
     * Paper shouldClearLootTable: 채운 직후. 다시 채우기가 켜져 있으면 다음 때를 [min, max] 초에서 고르고 횟수를 올리며
     * (설정이면 씨앗을 0 으로 — resetSeed 가 한다) 연 플레이어를 털어 간 사람으로 적은 뒤 거짓(표를 남김). 꺼져 있으면 참(바닐라처럼 지움).
     */
    public boolean shouldClearLootTable(LootableSettings cfg, UUID opener, Runnable resetSeed) {
        this.lastFill = System.currentTimeMillis();
        if (cfg.autoReplenish()) {
            long min = cfg.refreshMinSeconds();
            long max = cfg.refreshMaxSeconds();
            this.nextRefill = this.lastFill + (min + RANDOM.nextLong(max - min + 1)) * 1000L;
            this.numRefills++;
            if (cfg.resetSeedOnFill()) resetSeed.run();
            if (opener != null) setPlayerLootedState(opener, true);
            return false;
        }
        return true;
    }

    /** Paper loadNbt: 루트가 있으면 있는 칸만 덮어쓴다(없는 칸·빈 목록은 이전 값을 남긴다). */
    public void load(NbtCompound base) {
        if (!(base.tags().get(ROOT) instanceof NbtCompound comp)) return;
        if (comp.contains(LAST_FILL)) this.lastFill = comp.getLong(LAST_FILL);
        if (comp.contains(NEXT_REFILL)) this.nextRefill = comp.getLong(NEXT_REFILL);
        if (comp.contains(NUM_REFILLS)) this.numRefills = comp.getInt(NUM_REFILLS);
        if (comp.tags().get(LOOTED_PLAYERS) instanceof NbtList) {
            NbtList list = comp.getList(LOOTED_PLAYERS, NbtIo.TAG_COMPOUND);
            if (!list.items().isEmpty()) this.lootedPlayers = new HashMap<>(list.items().size());
            for (Object o : list.items()) {
                if (!(o instanceof NbtCompound c)) continue;
                int[] u = c.getIntArray("UUID");
                if (u.length != 4) continue;   // 가정: Paper 는 깨진 UUID 에서 예외 — 여기서는 그 줄만 건너뛴다
                this.lootedPlayers.put(uuid(u), c.getLong("Time"));
            }
        }
    }

    /** Paper saveNbt: 기본값이 아닌 칸만, 비지 않았으면 루트로. */
    public void save(NbtCompound base) {
        NbtCompound comp = new NbtCompound();
        if (this.nextRefill != -1) comp.putLong(NEXT_REFILL, this.nextRefill);
        if (this.lastFill != -1) comp.putLong(LAST_FILL, this.lastFill);
        if (this.numRefills != 0) comp.putInt(NUM_REFILLS, this.numRefills);
        if (this.lootedPlayers != null && !this.lootedPlayers.isEmpty()) {
            NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
            for (Map.Entry<UUID, Long> e : this.lootedPlayers.entrySet()) {
                NbtCompound c = new NbtCompound();
                c.putIntArray("UUID", ints(e.getKey()));
                c.putLong("Time", e.getValue());
                list.add(c);
            }
            comp.putList(LOOTED_PLAYERS, list);
        }
        if (!comp.tags().isEmpty()) base.putCompound(ROOT, comp);
    }

    public void setPlayerLootedState(UUID player, boolean looted) {
        if (looted && this.lootedPlayers == null) this.lootedPlayers = new HashMap<>();
        if (looted) this.lootedPlayers.put(player, System.currentTimeMillis());
        else if (this.lootedPlayers != null) this.lootedPlayers.remove(player);
    }

    /** Paper canPlayerLoot: 제한이 꺼졌거나 턴 적이 없으면 참, 제한 시간이 "disabled" 면 거짓, 아니면 그 시간이 지났는가. */
    public boolean canPlayerLoot(UUID player, LootableSettings cfg) {
        Long lastLooted = getLastLooted(player);
        if (!cfg.restrictPlayerReloot() || lastLooted == null) return true;
        if (cfg.restrictPlayerRelootSeconds() == LootableSettings.DISABLED) return false;
        return TimeUnit.SECONDS.toMillis(cfg.restrictPlayerRelootSeconds()) + lastLooted < System.currentTimeMillis();
    }

    public boolean hasPlayerLooted(UUID player) { return this.lootedPlayers != null && this.lootedPlayers.containsKey(player); }

    public Long getLastLooted(UUID player) { return this.lootedPlayers != null ? this.lootedPlayers.get(player) : null; }

    private static UUID uuid(int[] a) {
        return new UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL);
    }

    private static int[] ints(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return new int[]{(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }
}

// 바닐라 BeaconBlockEntity: 피라미드 단수(levels)·고른 효과 두 개·빛줄기 검사. 주변 플레이어에게 효과를 거는 일.
// 빛줄기는 클라이언트가 자기 월드에서 다시 계산해 그린다. 서버는 "빛줄기가 열려 있는가"만 알면 된다.
package org.domi.furnace.server.block.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.light.LightTables;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.BeaconBlockEntity")
public class BeaconBlockEntity extends BlockEntity {

    /** 고를 수 있는 효과(단계별): 신호기 레벨 1..4. */
    public static final List<List<String>> BEACON_EFFECTS = List.of(List.of("minecraft:speed", "minecraft:haste"),
            List.of("minecraft:resistance", "minecraft:jump_boost"), List.of("minecraft:strength"), List.of("minecraft:regeneration"));
    private static final Set<String> VALID_EFFECTS = Set.copyOf(BEACON_EFFECTS.stream().flatMap(List::stream).toList());

    private static final class Section {
        final String color;
        int height = 1;
        Section(String color) { this.color = color; }
    }

    private List<Section> beamSections = new ArrayList<>();
    private List<Section> checkingBeamSections = new ArrayList<>();
    public int levels;
    private int lastCheckY = Integer.MIN_VALUE;
    public String primaryPower, secondaryPower;
    public String customName;
    /** Paper 효과 범위(API setEffectRange). 0 미만이면 바닐라 식 levels*10+10 (Paper getEffectRange). NBT Paper.Range. */
    public double effectRange = -1;

    public BeaconBlockEntity(Pos pos, int state) { super("minecraft:beacon", pos, state); }

    @Override public boolean isValid(int state) { return B.is(state, "beacon"); }

    @Override public boolean ticking() { return true; }

    /** 유효한 효과만 받는다(바닐라 filterEffect). */
    public static String filterEffect(String effect) { return effect != null && VALID_EFFECTS.contains(effect) ? effect : null; }

    /** MobEffect.getIdFromNullable: 효과 레지스트리 번호(1부터), 없으면 -1. */
    public static int effectId(String effect) {
        Integer id = effect == null ? null : ItemContext.id("minecraft:mob_effect", effect);
        return id == null ? -1 : id;
    }

    /** 바닐라 getValidEffectById: 신호기 효과가 아니면 null. */
    private static String effectById(int id) { return id <= 0 ? null : filterEffect(ItemContext.name("minecraft:mob_effect", id)); }

    /** 마지막으로 올라간 레벨(제거 때 이벤트·소리에 쓴다). 디스크에서 읽은 비콘은 첫 틱 전에는 없다. */
    private volatile BlockLevel level;

    @Override
    public void attachLevel(BlockLevel level) { this.level = level; }

    /** 플러그인이 NMS 틱·틱커를 부를 때: 서버 틱 한 번(레벨에 놓이기 전이면 아무것도 안 한다). */
    public void tickByPlugin() {
        var lv = level;
        if (lv != null) tick(lv);
    }

    /** Paper BeaconBlockEntity.setRemoved: 제거(블록이 사라지거나 청크가 내려갈 때)마다 BeaconDeactivatedEvent, 빛줄기가 살아 있었으면 끄는 소리. 같은 제거가 두 번 불려도 한 번만. */
    @Override
    public void setRemoved() {
        var lv = level;
        if (!isRemoved() && lv != null) {
            lv.gameEvents().beaconDeactivated(lv.dimension(), pos);
            if (levels > 0 && !beamSections.isEmpty()) lv.playSound(null, pos, "minecraft:block.beacon.deactivate", "blocks", 1.0F, 1.0F);
        }
        super.setRemoved();
    }

    public boolean isBeamActive() { return !beamSections.isEmpty(); }

    /** BeaconBeamBlock(신호기·색 유리·색 유리판) 이면 색 이름. */
    private static String stainedGlass(int state) {
        String n = B.BLOCKS.nameOfState(state);
        if (n.equals("minecraft:beacon")) return "white";
        if (n.endsWith("_stained_glass")) return n.substring(10, n.length() - "_stained_glass".length());
        if (n.endsWith("_stained_glass_pane")) return n.substring(10, n.length() - "_stained_glass_pane".length());
        return null;
    }

    @Override
    public void tick(BlockLevel level) {
        this.level = level;
        int x = pos.x(), y = pos.y(), z = pos.z();
        if (lastCheckY == Integer.MIN_VALUE) lastCheckY = level.minBuildHeight() - 1;   // 바닐라 setLevel
        Pos origin;
        if (lastCheckY < y) {
            origin = pos;
            checkingBeamSections = new ArrayList<>();
            lastCheckY = y - 1;
        } else {
            origin = new Pos(x, lastCheckY + 1, z);
        }
        Section section = checkingBeamSections.isEmpty() ? null : checkingBeamSections.get(checkingBeamSections.size() - 1);
        int topY = level.worldSurfaceHeight(x, z);
        for (int i = 0; i < 10 && origin.y() <= topY; i++) {
            int state = level.getBlockState(origin);
            String color = stainedGlass(state);
            if (color != null) {
                if (checkingBeamSections.size() <= 1) {
                    section = new Section(color);
                    checkingBeamSections.add(section);
                } else if (section != null) {
                    if (color.equals(section.color)) section.height++;
                    else {   // 색이 달라지면 새 구간(바닐라는 평균 색 — 서버가 보는 값이 아니라 구간 이름만 쓴다)
                        section = new Section(color);
                        checkingBeamSections.add(section);
                    }
                }
            } else {
                // 바닐라: getLightBlock(state) >= 15 && 기반암이 아니면 빛줄기가 끊긴다.
                if (section == null || LightTables.lightBlock(state) >= 15 && !B.is(state, "bedrock")) {
                    checkingBeamSections.clear();
                    lastCheckY = topY;
                    break;
                }
                section.height++;
            }
            origin = origin.above();
            lastCheckY++;
        }
        int before = levels;
        if (level.gameTime() % 80L == 0L) {
            if (!beamSections.isEmpty()) levels = updateBase(level, x, y, z);
            if (levels > 0 && !beamSections.isEmpty()) {
                applyEffects(level, pos, levels, primaryPower, secondaryPower, this);
                level.playSound(null, pos, "minecraft:block.beacon.ambient", "blocks", 1.0F, 1.0F);
            }
        }
        // 플러그인 BeaconActivated/DeactivatedEvent: Paper 와 같은 자리(80틱 점검 직후, 단 수가 켜짐/꺼짐 경계를 넘을 때)
        if (before <= 0 && levels > 0) level.gameEvents().beaconActivated(level.dimension(), pos);
        else if (before > 0 && levels <= 0) level.gameEvents().beaconDeactivated(level.dimension(), pos);
        if (lastCheckY >= topY) {
            lastCheckY = level.minBuildHeight() - 1;
            boolean wasActive = before > 0;
            beamSections = checkingBeamSections;
            boolean active = levels > 0;
            if (!wasActive && active) {
                level.playSound(null, pos, "minecraft:block.beacon.activate", "blocks", 1.0F, 1.0F);
                // 바닐라: AABB(x, y, z, x, y-4, z).inflate(10, 5, 10) 안 플레이어에게 construct_beacon(단수)
                int lv = levels;
                level.forEachPlayerIn(AABB.of(pos.x(), pos.y() - 4, pos.z(), pos.x(), pos.y(), pos.z()).inflate(10.0, 5.0, 10.0),
                        pl -> pl.triggerAdvancement(a -> a.triggerConstructBeacon(lv)));
            } else if (wasActive && !active) {
                level.playSound(null, pos, "minecraft:block.beacon.deactivate", "blocks", 1.0F, 1.0F);
            }
        }
    }

    /** 바닐라 applyEffects: 범위 levels*10+10 안(아래로 월드 높이만큼) 플레이어에게 primary, 4단이면 secondary 도. */
    public static void applyEffects(BlockLevel level, Pos pos, int levels, String primary, String secondary) {
        applyEffects(level, pos, levels, primary, secondary, null);
    }

    /** Paper getEffectRange: 범위를 정했으면(0 이상) 그것, 아니면 levels*10+10. */
    public double getEffectRange() { return effectRange < 0 ? levels * 10 + 10 : effectRange; }

    /**
     * Paper applyEffects(…, blockEntity) + getHumansInRange: 범위는 블록 엔티티의 getEffectRange(없으면 levels*10+10). 범위가 128 이하면 바닐라처럼
     * 상자 안 플레이어 전부(관전자 포함), 넘으면 Paper 는 레벨 플레이어를 돌며 관전자를 빼고 상자와 겹치는 것만 모은다.
     */
    public static void applyEffects(BlockLevel level, Pos pos, int levels, String primary, String secondary, BeaconBlockEntity be) {
        MobEffect p = primary == null ? null : MobEffect.byName(primary);
        if (p == null) return;
        double range = be != null ? be.getEffectRange() : levels * 10 + 10;
        int amp = levels >= 4 && primary.equals(secondary) ? 1 : 0;
        int duration = (9 + levels * 2) * 20;
        AABB box = AABB.of(pos.x(), pos.y(), pos.z(), pos.x() + 1, pos.y() + 1, pos.z() + 1).inflate(range)
                .expandTowards(0.0, level.maxBuildHeight() - level.minBuildHeight(), 0.0);
        List<Player> players = new ArrayList<>();
        if (range <= 128.0) level.forEachPlayerIn(box, players::add);
        else level.forEachPlayerIn(box, pl -> { if (!pl.isSpectator()) players.add(pl); });
        for (Player pl : players) giveEffect(level, pos, pl, new MobEffectInstance(p, duration, amp, true, true), true);
        MobEffect s = secondary == null ? null : MobEffect.byName(secondary);
        if (levels >= 4 && !primary.equals(secondary) && s != null) {
            for (Player pl : players) giveEffect(level, pos, pl, new MobEffectInstance(s, duration, 0, true, true), false);
        }
    }

    /** Paper applyEffect 의 플레이어 한 명 몫: BeaconEffectEvent(플레이어마다, 취소·효과 바꾸기) 뒤에 BEACON 원인으로 건다. */
    private static void giveEffect(BlockLevel level, Pos pos, Player pl, MobEffectInstance effect, boolean primary) {
        var given = level.gameEvents().beaconEffect(level.dimension(), pos, pl, effect, primary);
        if (given != null) pl.vitals().addEffect(given, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.BEACON);
    }

    /** 바닐라 updateBase: 단 1..4 가 각각 전부 beacon_base_blocks 인 단 수. */
    private static int updateBase(BlockLevel level, int x, int y, int z) {
        int n = 0;
        for (int tier = 1; tier <= 4; n = tier++) {
            int yy = y - tier;
            if (yy < level.minBuildHeight()) break;
            boolean ok = true;
            for (int xx = x - tier; xx <= x + tier && ok; xx++) {
                for (int zz = z - tier; zz <= z + tier; zz++) {
                    if (!B.isTag(level.getBlockState(new Pos(xx, yy, zz)), "minecraft:beacon_base_blocks")) { ok = false; break; }
                }
            }
            if (!ok) break;
        }
        return n;
    }

    /** 바닐라 data 1 set: 빛줄기가 열려 있으면 선택음. */
    public void setPrimary(String effect, BlockLevel level) {
        if (level != null && !beamSections.isEmpty()) level.playSound(null, pos, "minecraft:block.beacon.power_select", "blocks", 1.0F, 1.0F);
        primaryPower = filterEffect(effect);
    }

    public void setSecondary(String effect) { secondaryPower = filterEffect(effect); }

    @Override
    public void load(NbtCompound tag) {
        primaryPower = effectById(tag.getInt("Primary"));
        secondaryPower = effectById(tag.getInt("Secondary"));
        if (tag.tags().get("CustomName") instanceof String s) customName = s;
        lock = tag.tags().get("Lock") instanceof String l && !l.isEmpty() ? l : null;
        effectRange = tag.tags().get("Paper.Range") instanceof Double d ? d : -1;
    }

    /** 잠금(LockCode 열쇠 이름) — 보존만. */
    public String lock;

    @Override
    protected void applyImplicitComponents(ComponentInput in) {
        customName = in.get("minecraft:custom_name") instanceof String n ? n : null;
        lock = in.get("minecraft:lock") instanceof String l && !l.isEmpty() ? l : null;
    }

    @Override
    protected void collectImplicitComponents(java.util.Map<String, Object> out) {
        out.put("minecraft:custom_name", customName);
        if (lock != null) out.put("minecraft:lock", lock);
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        tag.putInt("Primary", effectId(primaryPower));
        tag.putInt("Secondary", effectId(secondaryPower));
        tag.putInt("Levels", levels);
        if (customName != null) tag.putString("CustomName", customName);
        if (lock != null) tag.putString("Lock", lock);
        // Paper 는 늘 적지만(-1 포함) 범위를 안 정했으면 바닐라 저장물과 바이트까지 같게 적지 않는다(읽을 때 없음 = -1 로 같다)
        if (effectRange != -1) tag.putDouble("Paper.Range", effectRange);
    }

    /** 청크 패킷/갱신: 바닐라 getUpdateTag = saveCustomOnly(Levels·효과·CustomName·Lock). */
    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    /** 바닐라 getUpdatePacket: ClientboundBlockEntityDataPacket.create(this). */
    @Override public boolean hasUpdatePacket() { return true; }
}

// 플레이어의 위치에 따라 켜지는 마법 부여. 규칙은 LocationEffects 가 하고, 여기는 플레이어 값(틱마다 다시 맞추는 속성 수정자)을 잇는다.
// 소유권: 플레이어를 가진 region 스레드에서만 부른다. 영혼 블록 판정은 호출자가 넘긴다(Entity.getBlockPosBelowThatAffectsMyMovement ∈ #soul_speed_blocks).
package org.domi.furnace.server.entity;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

public final class PlayerLocationEffects {
    private PlayerLocationEffects() {}

    /** 플레이어별 상태(바닐라 lastPos, activeLocationDependentEnchantments, 이 효과들이 단 수정자). */
    public static final class State {
        private Pos lastPos;
        private ItemStack lastBoots = ItemStack.EMPTY;
        private int version;
        private final LocationEffects effects = new LocationEffects();
        private final Map<Attribute, AttributeModifier> located = new LinkedHashMap<>();

        /** 수정자 집합이 바뀔 때마다 오른다(Player.syncAttributes 가 맵을 다시 맞출 신호). */
        public int version() { return version; }

        public Collection<AttributeModifier> modifiers(Attribute attr) {
            AttributeModifier m = located.get(attr);
            return m == null ? List.of() : List.of(m);
        }

        public boolean soulSpeedActive() { return located.containsKey(Attribute.MOVEMENT_SPEED); }

        public boolean soulEfficiencyActive() { return located.containsKey(Attribute.MOVEMENT_EFFICIENCY); }
    }

    /** 켜진 효과(LocationEffects.describe) — 호환 계층의 activeLocationDependentEnchantments. */
    public static List<String> describe(Player p) { return p.locationEffects.effects.describe(new Host(p, () -> false)); }

    private record Host(Player p, BooleanSupplier soulBlock) implements LocationEffects.Host {
        @Override public Targetable self() { return p; }
        @Override public Rider rider() { return p; }
        @Override public ItemStack boots() { return p.equipment(EquipmentSlot.FEET); }
        @Override public boolean isPassenger() { return p.vehicle() != null; }
        @Override public boolean isFlying() { return p.isFallFlying() || p.vitals().isFlying(); }
        @Override public boolean onGround() { return p.onGround(); }
        @Override public boolean onSoulBlock() { return soulBlock.getAsBoolean(); }

        @Override
        public boolean hasModifier(Attribute attr, String id) {
            var m = p.locationEffects.located.get(attr);
            return m != null && m.id().equals(id);
        }

        @Override
        public void addModifier(Attribute attr, AttributeModifier modifier) {
            p.locationEffects.located.put(attr, modifier);
            p.locationEffects.version++;
        }

        @Override
        public void removeModifier(Attribute attr, String id) {
            if (p.locationEffects.located.remove(attr) != null) p.locationEffects.version++;
        }

        @Override public double[] knownMovement() { return p.knownMovement(); }
        @Override public int tickCount() { return p.combatTicks(); }
        @Override public org.domi.furnace.server.block.RandomSource random() { return p.random(); }
        @Override public boolean isSilent() { return false; }   // 플레이어는 조용할 수 없다
        @Override public String soundSource() { return "player"; }
    }

    /** 새 플레이어(리스폰)처럼 처음부터 — 마지막 위치를 잊고 켜진 효과를 모두 끈다. */
    public static void reset(Player p) {
        State st = p.locationEffects;
        st.lastPos = null;
        st.lastBoots = ItemStack.EMPTY;
        st.effects.clear();
        if (!st.located.isEmpty()) {
            st.located.clear();
            st.version++;
        }
    }

    /** 한 틱: 블록 칸이 바뀌었으면 효과를 돌리고(baseTick), 발 장비가 바뀌었으면 끈 뒤 다시 돌린다(detectEquipmentUpdates). onSoulBlock 은 필요할 때만 평가한다. */
    public static void tick(Player p, ChunkLevel level, BooleanSupplier onSoulBlock) {
        State st = p.locationEffects;
        if (level == null || !p.isAlive()) return;
        var host = new Host(p, onSoulBlock);
        Pos cur = new Pos((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()));
        if (!cur.equals(st.lastPos)) {
            st.lastPos = cur;
            st.effects.run(level, host);
        }
        ItemStack boots = p.equipment(EquipmentSlot.FEET);
        if (!boots.equals(st.lastBoots) && !(boots.isEmpty() && st.lastBoots.isEmpty())) {
            ItemStack last = st.lastBoots;
            st.lastBoots = boots;
            st.effects.bootsChanged(level, host, last, boots);
        }
    }

    /** LivingEntity.checkFallDamage 머리: 떨어진 뒤 땅에 닿으면 칸이 그대로여도 다시 돌린다. */
    public static void landed(Player p, ChunkLevel level, BooleanSupplier onSoulBlock) {
        p.locationEffects.effects.run(level, new Host(p, onSoulBlock));
    }

    /** 매 틱 효과(LocationEffects.tick — 영혼 가속의 입자와 소리). */
    public static void tickEffects(Player p, ChunkLevel level, BooleanSupplier onSoulBlock) {
        if (level == null || !p.isAlive()) return;
        LocationEffects.tick(level, new Host(p, onSoulBlock));
    }
}

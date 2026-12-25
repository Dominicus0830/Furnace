package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;

/**
 * 필드 리다이렉트 대상(entity.spec, 2026-12-22): 모든 엔티티·생물이 함께 드는 값 가운데 서버와 꼴이 다른 것.
 * 값은 서버의 {@code CommonNamedFields}(접속한 플레이어는 {@code PlayerNamedFields})가 준다. 월드 밖 엔티티의 쓰기는 기록했다가 넣을 때 재생한다.
 */
public final class NmsEntityCommonFields {

    private NmsEntityCommonFields() {}

    private static Object named(Entity self, String key) { return NmsEntityFields.named(self, key); }

    private static void set(Entity self, String key, Object value) { NmsEntityFields.setNamed(self, key, value); }

    // ---- Entity

    /**
     * Paper {@code Entity#applyEffectsFromBlocks} 가 한 번 도는 동안 쓰는 빈 그릇들과 이름 풀이용 명령 출처 — 서버에 짝이 없고 부르는 사이에는 늘 비어 있어 shim 객체가 든다.
     * 플러그인이 {@code recordMovementThroughBlocks} 로 적은 길은 플러그인이 부른 {@code applyEffectsFromBlocks} 만 본다(서버 틱은 서버가 적은 길만 본다).
     */
    public static final class Scratch {
        final List<Object> movements = new java.util.ArrayList<>();
        final java.util.Set<net.minecraft.world.level.block.state.BlockState> blocksInside = new it.unimi.dsi.fastutil.objects.ReferenceArraySet<>();
        final it.unimi.dsi.fastutil.longs.LongSet visited = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        net.minecraft.commands.CommandSource source;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List movementThisTick(Entity self) { return self.furnaceScratch().movements; }

    public static java.util.Set<net.minecraft.world.level.block.state.BlockState> blocksInside(Entity self) { return self.furnaceScratch().blocksInside; }

    public static it.unimi.dsi.fastutil.longs.LongSet visitedBlocks(Entity self) { return self.furnaceScratch().visited; }

    /** Paper {@code Entity.commandSource}: 메시지는 버리고, 보낸이는 이 엔티티. */
    public static net.minecraft.commands.CommandSource commandSource(Entity self) {
        Scratch s = self.furnaceScratch();
        if (s.source == null) s.source = new NameSource(self);
        return s.source;
    }

    private record NameSource(Entity entity) implements net.minecraft.commands.CommandSource {
        @Override public void sendSystemMessage(net.minecraft.network.chat.Component message) {}
        @Override public boolean acceptsSuccess() { return !Boolean.FALSE.equals(entity.getBukkitEntity().getWorld().getGameRuleValue(org.bukkit.GameRule.SEND_COMMAND_FEEDBACK)); }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return true; }
        @Override public org.bukkit.command.CommandSender getBukkitSender(net.minecraft.commands.CommandSourceStack wrapper) { return entity.getBukkitEntity(); }
    }

    /** {@code bb}: 지금 경계 상자(읽기는 getBoundingBox 와 같은 길). */
    public static AABB bb(Entity self) { return self.getBoundingBox(); }

    public static void bb(Entity self, AABB v) { set(self, "Entity#bb", new double[] {v.minX, v.minY, v.minZ, v.maxX, v.maxY, v.maxZ}); }

    /** Paper {@code spawnReason}: 월드 밖이면 아직 안 정해졌을 때 null, 월드의 엔티티는 서버가 아는 이유. */
    public static SpawnReason spawnReason(Entity self) { return self.furnaceSpawnReason(); }

    public static void spawnReason(Entity self, SpawnReason value) { self.furnaceSpawnReason(value); }

    /** Paper {@code origin}: 처음 나타난 자리(모르면 null). 돌려주는 벡터는 사본이다. */
    public static org.bukkit.util.Vector origin(Entity self) {
        double[] d = !self.furnaceNotInWorld() && self instanceof Player p ? player(p).spawnOrigin() : (double[]) named(self, "Entity#spawnOrigin");
        return d == null ? null : new org.bukkit.util.Vector(d[0], d[1], d[2]);
    }

    public static void origin(Entity self, org.bukkit.util.Vector v) {
        set(self, "Entity#spawnOrigin", v == null ? null : new double[] {v.getX(), v.getY(), v.getZ()});
    }

    /** Paper {@code originWorld}: 그 자리의 월드 UID(모르면 null). */
    public static UUID originWorld(Entity self) {
        return !self.furnaceNotInWorld() && self instanceof Player p ? player(p).spawnOriginWorld() : (UUID) named(self, "Entity#spawnOriginWorld");
    }

    public static void originWorld(Entity self, UUID v) { set(self, "Entity#spawnOriginWorld", v); }

    private static org.domi.furnace.api.entity.Player player(Player p) { return (org.domi.furnace.api.entity.Player) p.getBukkitEntity().furnaceHandle(); }

    /** Paper {@code visibleByDefault}: 엔티티 보임 규칙의 기본값(Bukkit isVisibleByDefault). */
    public static boolean visibleByDefault(Entity self) { return self.getBukkitEntity().isVisibleByDefault(); }

    public static void visibleByDefault(Entity self, boolean v) { self.getBukkitEntity().setVisibleByDefault(v); }

    /** {@code pistonDeltas}: 이번 틱에 피스톤이 민 축별 합(서버 배열 그 자체). */
    public static double[] pistonDeltas(Entity self) { return (double[]) self.furnaceArrayField("Entity#pistonDeltas", "Entity#pistonDeltas"); }

    /** {@code packetPositionCodec}: 클라이언트가 이동 패킷을 풀 때만 쓰는 기준 자리(서버는 읽지 않는다 — Paper 도 처음 값 ZERO 그대로). 엔티티마다 제 것. */
    public static net.minecraft.network.protocol.game.VecDeltaCodec packetPositionCodec(Entity self) {
        return (net.minecraft.network.protocol.game.VecDeltaCodec) self.furnacePositionCodec(net.minecraft.network.protocol.game.VecDeltaCodec::new);
    }

    // ---- LivingEntity

    /** {@code effectsDirty}: 서버가 효과를 바꿀 때마다 바로 갱신해 늘 거짓이다. 참을 쓰면 바닐라가 다음 틱에 할 갱신을 지금 한다. */
    public static boolean effectsDirty(LivingEntity self) { return (Boolean) named(self, "LivingEntity#effectsDirty"); }

    public static void effectsDirty(LivingEntity self, boolean v) { set(self, "LivingEntity#effectsDirty", v); }

    public static NonNullList<ItemStack> lastHandItemStacks(LivingEntity self) { return last(self, EquipmentSlot.Type.HAND); }

    public static NonNullList<ItemStack> lastArmorItemStacks(LivingEntity self) { return last(self, EquipmentSlot.Type.HUMANOID_ARMOR); }

    public static ItemStack lastBodyItemStack(LivingEntity self) { return lastStack(self, EquipmentSlot.BODY); }

    public static void lastBodyItemStack(LivingEntity self, ItemStack v) { lastStack(self, EquipmentSlot.BODY, v); }

    private static ItemStack stack(org.domi.furnace.api.item.ItemStack v) { return v.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(v, v.amount()); }

    /** 마지막으로 알린 장비 한 칸(바닐라도 알릴 때의 사본이라 여기서도 사본 — 바꾸려면 칸에 넣는다). */
    private static ItemStack lastStack(LivingEntity self, EquipmentSlot slot) {
        return stack((org.domi.furnace.api.item.ItemStack) named(self, "LivingEntity#lastEquipment/" + slot.name()));
    }

    private static void lastStack(LivingEntity self, EquipmentSlot slot, ItemStack v) { set(self, "LivingEntity#lastEquipment/" + slot.name(), v.furnaceValue()); }

    private static NonNullList<ItemStack> last(LivingEntity self, EquipmentSlot.Type type) {
        return self.furnacePaperValue("LivingEntity#lastEquipment/" + type.name(), () -> new LastEquipment(self, type));
    }

    private static final class LastEquipment extends NonNullList<ItemStack> {
        LastEquipment(LivingEntity self, EquipmentSlot.Type type) {
            super(new Slots(self, java.util.Arrays.stream(EquipmentSlot.values()).filter(s -> s.getType() == type)
                    .sorted(java.util.Comparator.comparingInt(EquipmentSlot::getIndex)).toList()), ItemStack.EMPTY);
        }
    }

    private static final class Slots extends AbstractList<ItemStack> {
        private final LivingEntity self;
        private final List<EquipmentSlot> slots;

        Slots(LivingEntity self, List<EquipmentSlot> slots) {
            this.self = self;
            this.slots = slots;
        }

        @Override
        public ItemStack get(int i) { return lastStack(self, slots.get(i)); }

        @Override
        public ItemStack set(int i, ItemStack v) {
            ItemStack old = get(i);
            lastStack(self, slots.get(i), v);
            return old;
        }

        @Override
        public int size() { return slots.size(); }
    }

    /** {@code autoSpinAttackTicks}·{@code Dmg}·{@code ItemStack}: 급류는 플레이어만 쓴다. 다른 생물은 서버에 그 상태가 없어 늘 0 이고 쓰면 UnsupportedNmsCall. */
    public static int autoSpinAttackTicks(LivingEntity self) { return self instanceof Player ? (Integer) named(self, "LivingEntity#autoSpinAttackTicks") : 0; }

    public static void autoSpinAttackTicks(LivingEntity self, int v) { set(spinner(self), "LivingEntity#autoSpinAttackTicks", v); }

    public static float autoSpinAttackDmg(LivingEntity self) { return self instanceof Player ? (Float) named(self, "LivingEntity#autoSpinAttackDmg") : 0.0F; }

    public static void autoSpinAttackDmg(LivingEntity self, float v) { set(spinner(self), "LivingEntity#autoSpinAttackDmg", v); }

    public static ItemStack autoSpinAttackItemStack(LivingEntity self) {
        var v = self instanceof Player ? (org.domi.furnace.api.item.ItemStack) named(self, "LivingEntity#autoSpinAttackItemStack") : null;
        return v == null ? null : stack(v);
    }

    public static void autoSpinAttackItemStack(LivingEntity self, ItemStack v) { set(spinner(self), "LivingEntity#autoSpinAttackItemStack", v == null ? null : v.furnaceValue()); }

    private static LivingEntity spinner(LivingEntity self) {
        if (self instanceof Player) return self;
        throw new UnsupportedNmsCall("LivingEntity#autoSpinAttackTicks", "only players spin in Furnace");
    }

    // ---- AreaEffectCloud

    @SuppressWarnings("unchecked")
    private static com.mojang.serialization.Codec<PotionContents> contentsCodec() {
        var type = NmsDataComponentTypes.registry().getValue(net.minecraft.resources.ResourceLocation.parse("minecraft:potion_contents"));
        return (com.mojang.serialization.Codec<PotionContents>) type.codec();
    }

    /** {@code potionContents}: 물약 내용(사본). 쓰기는 내용만 바꾼다 — 입자 색은 바닐라처럼 updateColor 가 맞춘다. */
    public static PotionContents potionContents(AreaEffectCloud self) {
        return NmsComponentCodecs.decode(contentsCodec(), "minecraft:potion_contents", (String) named(self, "AreaEffectCloud#potionContents"));
    }

    public static void potionContents(AreaEffectCloud self, PotionContents v) {
        set(self, "AreaEffectCloud#potionContents", NmsComponentCodecs.encode(contentsCodec(), "minecraft:potion_contents", v));
    }

    // ---- 종류별

    /** 알레이 가방(한 칸)·약탈자 가방(다섯 칸): 서버 몹의 칸에 묶인 보기. */
    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.animal.allay.Allay self) { return self.furnaceInventoryField(() -> 1); }

    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.monster.Pillager self) { return self.furnaceInventoryField(() -> 5); }

    /** {@code AbstractArrow.soundEvent}: 땅에 박힐 때의 소리. */
    public static net.minecraft.sounds.SoundEvent soundEvent(net.minecraft.world.entity.projectile.AbstractArrow self) {
        var id = net.minecraft.resources.ResourceLocation.parse((String) named(self, "AbstractArrow#soundEvent"));
        var known = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(id);
        return known != null ? known : net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
    }

    public static void soundEvent(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.sounds.SoundEvent v) {
        // 서버는 바닐라 소리를 이름공간 없이 든다
        var id = v.location();
        set(self, "AbstractArrow#soundEvent", id.getNamespace().equals("minecraft") ? id.getPath() : id.toString());
    }

    /**
     * Paper {@code ItemFrame.cachedMapId}: 든 아이템의 지도 번호(지도가 아니면 null). 서버는 아이템에서 바로 알아 따로 기억하지 않는다 — 아이템과 다른 번호를
     * 쓰면 UnsupportedNmsCall.
     */
    public static net.minecraft.world.level.saveddata.maps.MapId cachedMapId(net.minecraft.world.entity.decoration.ItemFrame self) {
        String id = self.getEntityData().get(net.minecraft.world.entity.decoration.ItemFrame.DATA_ITEM).furnaceValue().components().get("minecraft:map_id");
        return id == null ? null : new net.minecraft.world.level.saveddata.maps.MapId(Integer.parseInt(id));
    }

    public static void cachedMapId(net.minecraft.world.entity.decoration.ItemFrame self, net.minecraft.world.level.saveddata.maps.MapId v) {
        if (!java.util.Objects.equals(cachedMapId(self), v)) throw new UnsupportedNmsCall("ItemFrame#cachedMapId", "the map id follows the framed item - set the item instead");
    }
}

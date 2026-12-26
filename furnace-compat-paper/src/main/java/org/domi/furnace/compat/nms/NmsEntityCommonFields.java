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
import net.minecraft.world.item.alchemy.Potion;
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

    /** 물약 구름의 내용(서버 저장 모양): potion, custom_effects, custom_color. */
    private static org.domi.furnace.api.nbt.NbtCompound cloud(AreaEffectCloud self) {
        return org.domi.furnace.api.nbt.NbtCompound.parse((String) named(self, "AreaEffectCloud#potionContents"));
    }

    private static void cloud(AreaEffectCloud self, org.domi.furnace.api.nbt.NbtCompound tag) { set(self, "AreaEffectCloud#potionContents", tag.toString()); }

    /** {@code potion}: 기본 물약(없으면 바닐라처럼 minecraft:empty). */
    public static Potion cloudPotion(AreaEffectCloud self) {
        var tag = cloud(self);
        return Potion.byName(tag.contains("potion") ? tag.getString("potion") : "minecraft:empty");
    }

    public static void cloudPotion(AreaEffectCloud self, Potion v) {
        var name = net.minecraft.core.RegistryAccess.SERVER.registryOrThrow(net.minecraft.core.registries.Registries.POTION).getKey(v);
        if (name == null) throw new IllegalArgumentException("a potion without a registry name");
        var tag = cloud(self);
        if (name.equals(new net.minecraft.resources.ResourceLocation("empty"))) tag.remove("potion");
        else tag.putString("potion", name.toString());
        cloud(self, tag);
    }

    /** {@code effects}: 플러그인이 더한 효과. 읽을 때마다 서버 값을 보고, 더하고 빼면 서버에 닿는다. */
    public static java.util.List<net.minecraft.world.effect.MobEffectInstance> cloudEffects(AreaEffectCloud self) {
        return new java.util.AbstractList<>() {
            private java.util.List<net.minecraft.world.effect.MobEffectInstance> now() {
                var out = new java.util.ArrayList<net.minecraft.world.effect.MobEffectInstance>();
                var list = cloud(self).getList("custom_effects");
                for (int i = 0; i < list.size(); i++) {
                    var e = net.minecraft.world.effect.MobEffectInstance.load((net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(list.getCompound(i)));
                    if (e != null) out.add(e);
                }
                return out;
            }

            private void put(java.util.List<net.minecraft.world.effect.MobEffectInstance> all) {
                var list = new org.domi.furnace.api.nbt.NbtList();
                for (var e : all) list.add(net.minecraft.nbt.NbtBridge.toFurnace(e.save(new net.minecraft.nbt.CompoundTag())));
                var tag = cloud(self);
                if (list.isEmpty()) tag.remove("custom_effects");
                else tag.putList("custom_effects", list);
                cloud(self, tag);
            }

            @Override
            public net.minecraft.world.effect.MobEffectInstance get(int i) { return now().get(i); }

            @Override
            public int size() { return now().size(); }

            @Override
            public void add(int i, net.minecraft.world.effect.MobEffectInstance e) {
                var all = now();
                all.add(i, e);
                put(all);
            }

            @Override
            public net.minecraft.world.effect.MobEffectInstance remove(int i) {
                var all = now();
                var old = all.remove(i);
                put(all);
                return old;
            }
        };
    }

    /** {@code fixedColor}: 색을 직접 정했는가(정했으면 효과가 바뀌어도 색이 그대로다). */
    public static boolean cloudFixedColor(AreaEffectCloud self) { return cloud(self).contains("custom_color"); }

    public static void cloudFixedColor(AreaEffectCloud self, boolean v) {
        var tag = cloud(self);
        if (v) tag.putInt("custom_color", self.getColor());
        else tag.remove("custom_color");
        cloud(self, tag);
    }

    // ---- 종류별

    /** 알레이 가방(한 칸)·약탈자 가방(다섯 칸): 서버 몹의 칸에 묶인 보기. */
    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.animal.allay.Allay self) { return self.furnaceInventoryField(() -> 1); }

    public static net.minecraft.world.SimpleContainer inventory(net.minecraft.world.entity.monster.Pillager self) { return self.furnaceInventoryField(() -> 5); }

    /** {@code AbstractArrow.soundEvent}: 땅에 박힐 때의 소리. */
    public static net.minecraft.sounds.SoundEvent soundEvent(net.minecraft.world.entity.projectile.AbstractArrow self) {
        var id = new net.minecraft.resources.ResourceLocation((String) named(self, "AbstractArrow#soundEvent"));
        var known = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(id);
        return known != null ? known : net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
    }

    public static void soundEvent(net.minecraft.world.entity.projectile.AbstractArrow self, net.minecraft.sounds.SoundEvent v) {
        // 서버는 바닐라 소리를 이름공간 없이 든다
        var id = v.getLocation();
        set(self, "AbstractArrow#soundEvent", id.getNamespace().equals("minecraft") ? id.getPath() : id.toString());
    }

    /**
     * Paper {@code ItemFrame.cachedMapId}: 든 아이템의 지도 번호(지도가 아니면 null). 서버는 아이템에서 바로 알아 따로 기억하지 않는다 — 아이템과 다른 번호를
     * 쓰면 UnsupportedNmsCall.
     */
    public static Integer cachedMapId(net.minecraft.world.entity.decoration.ItemFrame self) {
        var tag = self.getItem().getTag();
        return tag != null && tag.contains("map", 99) ? tag.getInt("map") : null;
    }

    public static void cachedMapId(net.minecraft.world.entity.decoration.ItemFrame self, Integer v) {
        if (!java.util.Objects.equals(cachedMapId(self), v)) throw new UnsupportedNmsCall("ItemFrame#cachedMapId", "the map id follows the framed item - set the item instead");
    }
}

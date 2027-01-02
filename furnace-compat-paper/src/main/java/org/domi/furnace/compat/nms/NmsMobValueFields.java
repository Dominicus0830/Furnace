package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * 필드 리다이렉트 대상(2026-12-22, docs/compat/mob-values-2026-12-22.md): 몹·발사체가 드는 값 가운데 서버와 꼴이 다른 것.
 * 서버의 {@code CommonNamedFields} 가 원시형·UUID·글로 주고받고 여기서 Paper 형으로 바꾼다. 화살의 두 모음은 고치면 서버 값이 바뀌는 보기이고,
 * 나머지는 사본이다(Paper 코드도 새 값을 통째로 넣는다).
 */
public final class NmsMobValueFields {

    private NmsMobValueFields() {}

    private static String text(Entity self, String key) { return (String) NmsEntityFields.named(self, key); }

    private static void set(Entity self, String key, Object value) { NmsEntityFields.setNamed(self, key, value); }

    private static List<String> split(String joined) { return joined.isEmpty() ? List.of() : Arrays.asList(joined.split(",")); }

    private static Entity byId(Entity near, String id, String key) {
        Entity e = near.furnaceByUuid(UUID.fromString(id), key);
        if (e == null) throw new UnsupportedNmsCall(key, "the entity " + id + " is no longer in this level");
        return e;
    }

    // ---- 화살

    private static final String IGNORED = "AbstractArrow#piercingIgnoreEntityIds", KILLED = "AbstractArrow#piercedAndKilledEntities";

    /** {@code piercingIgnoreEntityIds}: 이미 꿰뚫은 엔티티 번호(없으면 null). */
    public static IntOpenHashSet piercingIgnoreEntityIds(AbstractArrow self) {
        String ids = text(self, IGNORED);
        return ids == null ? null : new PiercedIds(self, split(ids));
    }

    public static void piercingIgnoreEntityIds(AbstractArrow self, IntOpenHashSet value) {
        set(self, IGNORED, value == null ? null : value.intStream().mapToObj(Integer::toString).collect(Collectors.joining(",")));
    }

    /** 서버 집합의 보기: 더하고 빼고 비우면 서버 값도 바뀐다. */
    private static final class PiercedIds extends IntOpenHashSet {
        private final transient AbstractArrow arrow;

        PiercedIds(AbstractArrow arrow, List<String> ids) {
            for (String id : ids) super.add(Integer.parseInt(id));
            this.arrow = arrow;
        }

        private boolean store(boolean changed) {
            if (changed && arrow != null) piercingIgnoreEntityIds(arrow, this);
            return changed;
        }

        @Override public boolean add(int k) { return store(super.add(k)); }

        @Override public boolean remove(int k) { return store(super.remove(k)); }

        @Override
        public void clear() {
            super.clear();
            store(true);
        }
    }

    /** {@code piercedAndKilledEntities}: 관통으로 죽인 엔티티(없으면 null). */
    public static List<Entity> piercedAndKilledEntities(AbstractArrow self) { return text(self, KILLED) == null ? null : new Killed(self); }

    public static void piercedAndKilledEntities(AbstractArrow self, List<Entity> value) {
        set(self, KILLED, value == null ? null : value.stream().map(e -> e.getUUID().toString()).collect(Collectors.joining(",")));
    }

    /** 서버 목록의 보기(Paper 는 더하기와 비우기만 한다). */
    private static final class Killed extends AbstractList<Entity> {
        private final AbstractArrow arrow;

        Killed(AbstractArrow arrow) { this.arrow = arrow; }

        private List<String> ids() {
            String s = text(arrow, KILLED);
            return s == null ? List.of() : split(s);
        }

        private void store(List<String> ids) { NmsMobValueFields.set(arrow, KILLED, String.join(",", ids)); }

        @Override public Entity get(int index) { return byId(arrow, ids().get(index), KILLED); }

        @Override public int size() { return ids().size(); }

        @Override
        public void add(int index, Entity e) {
            var ids = new ArrayList<>(ids());
            ids.add(index, e.getUUID().toString());
            store(ids);
        }

        @Override
        public Entity remove(int index) {
            var ids = new ArrayList<>(ids());
            Entity old = byId(arrow, ids.remove(index), KILLED);
            store(ids);
            return old;
        }

        @Override public void clear() { store(List.of()); }
    }

    // ---- 번개·폭죽·낚시찌·크리퍼

    /** {@code LightningBolt.hitEntities}: 맞은 것 가운데 아직 살아 있는 엔티티(읽기만 — 서버 번개가 채운다). */
    public static Set<Entity> hitEntities(LightningBolt self) {
        var out = new LinkedHashSet<Entity>();
        for (String id : split(text(self, "LightningBolt#hitEntities"))) out.add(byId(self, id, "LightningBolt#hitEntities"));
        return java.util.Collections.unmodifiableSet(out);
    }

    /** CraftBukkit {@code isEffect}: 모양뿐인 번개(World#strikeLightningEffect). */
    public static boolean isEffect(LightningBolt self) { return (Boolean) NmsEntityFields.named(self, "LightningBolt#isEffect"); }

    public static void isEffect(LightningBolt self, boolean value) { set(self, "LightningBolt#isEffect", value); }

    /** Paper {@code spawningEntity}: 폭죽을 쏜 엔티티. */
    public static UUID spawningEntity(FireworkRocketEntity self) { return (UUID) NmsEntityFields.named(self, "FireworkRocketEntity#spawningEntity"); }

    public static void spawningEntity(FireworkRocketEntity self, UUID value) { set(self, "FireworkRocketEntity#spawningEntity", value); }

    public static FishingHook fishing(Player self) { return NmsEntityFields.namedEntity(self, "Player#fishing", FishingHook.class); }

    public static void fishing(Player self, FishingHook value) { NmsEntityFields.setNamedEntity(self, "Player#fishing", value); }

    public static Entity entityIgniter(Creeper self) { return NmsEntityFields.namedEntity(self, "Creeper#entityIgniter", Entity.class); }

    public static void entityIgniter(Creeper self, Entity value) { NmsEntityFields.setNamedEntity(self, "Creeper#entityIgniter", value); }

    // ---- 상호작용 상자

    public static Interaction.PlayerAction attack(Interaction self) { return action(text(self, "Interaction#attack")); }

    public static void attack(Interaction self, Interaction.PlayerAction value) { set(self, "Interaction#attack", action(value)); }

    public static Interaction.PlayerAction interaction(Interaction self) { return action(text(self, "Interaction#interaction")); }

    public static void interaction(Interaction self, Interaction.PlayerAction value) { set(self, "Interaction#interaction", action(value)); }

    private static Interaction.PlayerAction action(String v) {
        if (v == null) return null;
        int at = v.indexOf(' ');
        return new Interaction.PlayerAction(UUID.fromString(v.substring(0, at)), Long.parseLong(v.substring(at + 1)));
    }

    private static String action(Interaction.PlayerAction v) { return v == null ? null : v.player() + " " + v.timestamp(); }

    // ---- 몹 전리품 표(NBT DeathLootTable)

    private static final ResourceKey<net.minecraft.core.Registry<LootTable>> LOOT_TABLES = ResourceKey.createRegistryKey(ResourceLocation.parse("minecraft:loot_table"));

    public static java.util.Optional<ResourceKey<LootTable>> lootTable(Mob self) {
        String id = text(self, "LivingEntity#deathLootTable");
        return id == null ? java.util.Optional.empty() : java.util.Optional.of(ResourceKey.create(LOOT_TABLES, ResourceLocation.parse(id)));
    }

    public static void lootTable(Mob self, java.util.Optional<ResourceKey<LootTable>> value) {
        set(self, "LivingEntity#deathLootTable", value.map(k -> k.location().toString()).orElse(null));
    }

    public static long lootTableSeed(Mob self) { return (Long) NmsEntityFields.named(self, "LivingEntity#deathLootTableSeed"); }

    public static void lootTableSeed(Mob self, long value) { set(self, "LivingEntity#deathLootTableSeed", value); }

    // ---- 버섯소·판다·좀비 주민

    /** {@code MushroomCow.stewEffects}: 꽃을 먹여 얻은 다음 수프의 효과(없으면 null). */
    public static SuspiciousStewEffects stewEffects(MushroomCow self) {
        String v = text(self, "MushroomCow#stewEffects");
        if (v == null) return null;
        var out = new ArrayList<SuspiciousStewEffects.Entry>();
        for (String e : split(v)) {
            int at = e.indexOf('=');
            var effect = BuiltInRegistries.MOB_EFFECT.get(ResourceLocation.parse(e.substring(0, at))).orElseThrow();
            out.add(new SuspiciousStewEffects.Entry(effect, Integer.parseInt(e.substring(at + 1))));
        }
        return new SuspiciousStewEffects(out);
    }

    public static void stewEffects(MushroomCow self, SuspiciousStewEffects value) {
        set(self, "MushroomCow#stewEffects", value == null ? null
                : value.effects().stream().map(e -> e.effect().unwrapKey().orElseThrow().location() + "=" + e.duration()).collect(Collectors.joining(",")));
    }

    public static Vec3 rollDelta(Panda self) {
        double[] d = (double[]) NmsEntityFields.named(self, "Panda#rollDelta");
        return new Vec3(d[0], d[1], d[2]);
    }

    public static void rollDelta(Panda self, Vec3 value) { set(self, "Panda#rollDelta", new double[] {value.x, value.y, value.z}); }

    /** {@code ShoulderRidingEntity.rideCooldownCounter}: 어깨에 다시 앉을 때까지 센 틱(바닐라에서 이 형은 앵무새뿐). */
    public static int rideCooldownCounter(net.minecraft.world.entity.animal.ShoulderRidingEntity self) {
        return (Integer) NmsEntityFields.named(self, "Parrot#rideCooldownCounter");
    }

    public static void rideCooldownCounter(net.minecraft.world.entity.animal.ShoulderRidingEntity self, int value) {
        set(self, "Parrot#rideCooldownCounter", value);
    }

    /** {@code ZombieVillager.tradeOffers}: 치료되면 돌려줄 거래(사본, 없으면 null). */
    @SuppressWarnings("unchecked")
    public static MerchantOffers tradeOffers(ZombieVillager self) {
        var recipes = (List<org.domi.furnace.api.entity.MerchantRecipe>) NmsEntityFields.named(self, "ZombieVillager#tradeOffers");
        if (recipes == null) return null;
        var out = new MerchantOffers();
        for (var r : recipes) out.add(NmsLinkedOffers.offer(r));
        return out;
    }

    public static void tradeOffers(ZombieVillager self, MerchantOffers value) {
        set(self, "ZombieVillager#tradeOffers", value == null ? null : NmsLinkedOffers.recipes(value));
    }

    /** {@code ZombieVillager.gossips}: 주민 시절 소문(사본, 없으면 null). */
    public static net.minecraft.world.entity.ai.gossip.GossipContainer gossips(ZombieVillager self) {
        String v = text(self, "ZombieVillager#gossips");
        if (v == null) return null;
        Tag list = ((net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(org.domi.furnace.api.nbt.Snbt.parse(v))).get("v");
        return net.minecraft.world.entity.ai.gossip.GossipContainer.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, list).getOrThrow();
    }

    public static void gossips(ZombieVillager self, net.minecraft.world.entity.ai.gossip.GossipContainer value) {
        if (value == null) {
            set(self, "ZombieVillager#gossips", null);
            return;
        }
        var box = new net.minecraft.nbt.CompoundTag();
        box.put("v", net.minecraft.world.entity.ai.gossip.GossipContainer.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, value).getOrThrow());
        set(self, "ZombieVillager#gossips", box.toString());
    }
}

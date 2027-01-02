package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.test.FurnaceTestServer;

/** 모든 엔티티 공통 필드·효과·속성·전투 기록(2026-12-22, docs/compat/entity-common-fields-2026-12-22.md) — 전체 껍데기 쪽({@link EntityCommonShellTest}). */
public final class ShimEntityCommonProbe {
    private static ServerLevel level;

    private ShimEntityCommonProbe() {}

    private static Entity make(EntityType<?> type) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.snapTo(4.5, 100.0, 4.5, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type) {
        Entity m = make(type);
        level.addFreshEntity(m, SpawnReason.CUSTOM);
        return m;
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld world = (CraftWorld) Bukkit.getWorlds().get(0);
            level = world.getHandle();
            var fw = world.furnaceHandle();
            fw.loadChunkAsync(0, 0, true).get(60, TimeUnit.SECONDS);
            fw.scheduler(new org.domi.furnace.api.world.BlockPos(0, 100, 0)).submit(() -> {
                part(out, "entity", () -> entity(out));
                part(out, "effects", () -> effects(out));
                part(out, "cloud", () -> cloud(out));
                part(out, "attributes", () -> attributes(out));
                part(out, "combat", () -> combat(out));
                part(out, "kinds", () -> kinds(out));
                return null;
            }).get(60, TimeUnit.SECONDS);
        }
        return out;
    }

    /** 한 묶음이 던져도 나머지를 마저 본다. */
    private static void part(List<String> out, String what, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | Error e) {
            StringBuilder at = new StringBuilder();
            for (int i = 0; i < Math.min(8, e.getStackTrace().length); i++) at.append("\n    ").append(e.getStackTrace()[i]);
            out.add(what + " threw " + e + at);
        }
    }

    private static void entity(List<String> out) {
        Entity pig = make(EntityType.PIG);
        check(out, "reason before adding", null, get(pig, "Entity$spawnReason"));
        check(out, "no origin before adding", null, call(pig, "getOriginVector"));
        level.addFreshEntity(pig, SpawnReason.EGG);
        check(out, "reason", SpawnReason.EGG, get(pig, "Entity$spawnReason"));
        check(out, "bukkit reason", SpawnReason.EGG, pig.getBukkitEntity().getEntitySpawnReason());
        set(pig, "Entity$spawnReason", SpawnReason.BREEDING);
        check(out, "written reason", SpawnReason.BREEDING, pig.getBukkitEntity().getEntitySpawnReason());
        check(out, "raw bukkit entity", pig.getBukkitEntity(), call(pig, "getBukkitEntityRaw"));
        var at = (org.bukkit.util.Vector) call(pig, "getOriginVector");
        check(out, "origin", pig.getBukkitEntity().getOrigin().toVector(), at);
        call(pig, "setOrigin", new org.bukkit.Location(level.getWorld(), 1.0, 2.0, 3.0));
        check(out, "written origin", new org.bukkit.util.Vector(1, 2, 3), pig.getBukkitEntity().getOrigin().toVector());
        check(out, "origin world", level.getWorld().getUID(), call(pig, "getOriginWorld"));
        set(pig, "Entity$origin", null);
        check(out, "no origin", null, pig.getBukkitEntity().getOrigin());
        AABB box = new AABB(4.0, 100.0, 4.0, 6.0, 103.0, 6.0);
        call(pig, "setBoundingBox", box);
        check(out, "box", box, pig.getBoundingBox());
        check(out, "bukkit box", 3.0, pig.getBukkitEntity().getBoundingBox().getHeight());
        check(out, "spawner mark", false, get(pig, "Entity$spawnedViaMobSpawner"));
        set(pig, "Entity$spawnedViaMobSpawner", true);
        CompoundTag tag = new CompoundTag();
        pig.furnaceSaveWithoutId(tag);
        check(out, "saved spawner mark", true, tag.getBoolean("Paper.FromMobSpawner"));
        check(out, "saved reason", "BREEDING", tag.getString("Paper.SpawnReason"));
        // 저장에 이유가 없으면 Paper 처럼 짐작한다
        tag.remove("Paper.SpawnReason");
        tag.putIntArray("UUID", org.domi.furnace.compat.nms.NbtUuids.ints(UUID.randomUUID()));
        Entity copy = make(EntityType.PIG);
        copy.furnaceLoad(tag);
        check(out, "guessed reason", SpawnReason.SPAWNER, get(copy, "Entity$spawnReason"));
        level.addFreshEntity(copy, SpawnReason.CUSTOM);
        check(out, "the loaded reason stays", SpawnReason.SPAWNER, copy.getBukkitEntity().getEntitySpawnReason());
        check(out, "visible by default", true, get(pig, "Entity$visibleByDefault"));
        set(pig, "Entity$visibleByDefault", false);
        check(out, "hidden by default", false, pig.getBukkitEntity().isVisibleByDefault());
        // 한 틱에 피스톤이 미는 거리는 축마다 0.51 까지 — 두 번째는 남은 것만
        Vec3 first = (Vec3) call(pig, "limitPistonMovement", new Vec3(0.4, 0.0, 0.0));
        Vec3 second = (Vec3) call(pig, "limitPistonMovement", new Vec3(0.4, 0.0, 0.0));
        check(out, "piston push", 0.4, first.x);
        check(out, "piston push is limited", 0.51 - 0.4, second.x);
    }

    private static net.minecraft.core.Holder<MobEffect> effect(String id) {
        return BuiltInRegistries.MOB_EFFECT.get(ResourceLocation.parse(id)).orElseThrow();
    }

    private static void effects(List<String> out) {
        LivingEntity zombie = (LivingEntity) spawn(EntityType.ZOMBIE);
        var bukkit = (org.bukkit.entity.LivingEntity) zombie.getBukkitEntity();
        check(out, "quiet add", true, call(zombie, "addEffect", new MobEffectInstance(effect("minecraft:invisibility"), 200), null, Cause.PLUGIN, false));
        check(out, "dirty after add", true, get(zombie, "LivingEntity$effectsDirty"));
        check(out, "not yet invisible", false, zombie.isInvisible());   // 바닐라: 투명은 다음 tickEffects 에서
        call(zombie, "tickEffects");
        check(out, "invisible", true, zombie.isInvisible());
        check(out, "not dirty", false, get(zombie, "LivingEntity$effectsDirty"));
        zombie.setInvisible(false);
        set(zombie, "LivingEntity$effectsDirty", true);
        call(zombie, "tickEffects");
        check(out, "dirty refreshes", true, zombie.isInvisible());
        var gone = (MobEffectInstance) call(zombie, "removeEffectNoUpdate", effect("minecraft:invisibility"), Cause.PLUGIN);
        check(out, "removed effect", 198, gone == null ? null : gone.getDuration());
        check(out, "no longer listed", false, bukkit.hasPotionEffect(PotionEffectType.INVISIBILITY));
        check(out, "still shown", true, zombie.isInvisible());
        call(zombie, "onEffectsRemoved", List.of(gone));
        call(zombie, "tickEffects");
        check(out, "cleaned up", false, zombie.isInvisible());
        check(out, "nothing to remove", null, call(zombie, "removeEffectNoUpdate", effect("minecraft:invisibility"), Cause.PLUGIN));
        call(zombie, "addEffect", new MobEffectInstance(effect("minecraft:speed"), 100), null, Cause.PLUGIN, true);
        call(zombie, "tickEffects");
        check(out, "effect tick", 99, bukkit.getPotionEffect(PotionEffectType.SPEED).getDuration());
        check(out, "no glide", 0, call(zombie, "getFallFlyingTicks"));
        check(out, "no spin", 0, get(zombie, "LivingEntity$autoSpinAttackTicks"));
        check(out, "last hand", true, ((ItemStack) call(zombie, "getLastHandItem", net.minecraft.world.entity.EquipmentSlot.MAINHAND)).isEmpty());
        call(zombie, "setLastHandItem", net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.STONE, 2));
        check(out, "written last hand", 2, ((ItemStack) call(zombie, "getLastHandItem", net.minecraft.world.entity.EquipmentSlot.OFFHAND)).getCount());
        check(out, "last chest", true, ((ItemStack) call(zombie, "getLastArmorItem", net.minecraft.world.entity.EquipmentSlot.CHEST)).isEmpty());
    }

    private static void cloud(List<String> out) {
        Entity cloud = make(EntityType.AREA_EFFECT_CLOUD);
        call(cloud, "setPotionContents", contents("minecraft:swiftness"));
        level.addFreshEntity(cloud, SpawnReason.CUSTOM);
        var bukkit = (org.bukkit.entity.AreaEffectCloud) cloud.getBukkitEntity();
        check(out, "potion set before adding", PotionType.SWIFTNESS, bukkit.getBasePotionType());
        call(cloud, "addEffect", new MobEffectInstance(effect("minecraft:poison"), 77, 1));
        check(out, "custom effect", List.of(new PotionEffect(PotionEffectType.POISON, 77, 1, false)), bukkit.getCustomEffects());
        check(out, "potion stays", PotionType.SWIFTNESS, bukkit.getBasePotionType());
        bukkit.clearCustomEffects();
        check(out, "read back", false, String.valueOf(get(cloud, "AreaEffectCloud$potionContents")).contains("poison"));
    }

    private static Object contents(String potion) {
        try {
            var registry = (net.minecraft.core.Registry<?>) BuiltInRegistries.class.getField("POTION").get(null);
            return Class.forName("net.minecraft.world.item.alchemy.PotionContents", true, ShimEntityCommonProbe.class.getClassLoader())
                    .getConstructor(net.minecraft.core.Holder.class).newInstance(registry.get(ResourceLocation.parse(potion)).orElseThrow());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void attributes(List<String> out) {
        LivingEntity from = (LivingEntity) spawn(EntityType.ZOMBIE), to = (LivingEntity) spawn(EntityType.HUSK);
        var saved = new AttributeModifier(ResourceLocation.parse("test:saved"), 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        var brief = new AttributeModifier(ResourceLocation.parse("test:brief"), 2.0, AttributeModifier.Operation.ADD_VALUE);
        AttributeInstance speed = from.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.setBaseValue(0.4);
        speed.addPermanentModifier(saved);
        speed.addTransientModifier(brief);
        CompoundTag tag = speed.save();
        check(out, "saved id", "minecraft:movement_speed", tag.getString("id"));
        check(out, "saved base", 0.4, tag.getDouble("base"));
        ListTag mods = tag.getListOrEmpty("modifiers");
        check(out, "only the permanent modifier", 1, mods.size());
        check(out, "modifier tag", saved, AttributeModifierTag.read(mods.getCompoundOrEmpty(0)));
        AttributeMap map = to.getAttributes();
        map.assignAllValues(from.getAttributes());
        AttributeInstance copied = to.getAttribute(Attributes.MOVEMENT_SPEED);
        check(out, "copied value", speed.getValue(), copied.getValue());
        check(out, "copied modifiers", speed.getModifiers(), copied.getModifiers());
        check(out, "copied transience", tag, copied.save());
        LivingEntity other = (LivingEntity) spawn(EntityType.HUSK);
        AttributeInstance loaded = other.getAttribute(Attributes.MOVEMENT_SPEED);
        loaded.load(tag);
        check(out, "loaded base", 0.4, loaded.getBaseValue());
        check(out, "loaded modifier", saved, loaded.getModifier(saved.id()));
        check(out, "loaded has no transient one", null, loaded.getModifier(brief.id()));
        ListTag all = map.save();
        other.getAttributes().load(all);
        check(out, "whole map", all, other.getAttributes().save());
        other.getAttributes().assignBaseValues(((LivingEntity) spawn(EntityType.ZOMBIE)).getAttributes());
        check(out, "base only", saved, loaded.getModifier(saved.id()));
        check(out, "no flying speed", null, other.getAttribute(Attributes.FLYING_SPEED));
        other.getAttributes().registerAttribute(Attributes.FLYING_SPEED);
        check(out, "registered", Attributes.FLYING_SPEED.value().getDefaultValue(), other.getAttribute(Attributes.FLYING_SPEED).getValue());
        // 붙지 않은 속성도 같은 규칙
        AttributeInstance plain = new AttributeInstance(Attributes.MOVEMENT_SPEED, i -> { });
        plain.replaceFrom(speed);
        check(out, "plain copy", speed.getValue(), plain.getValue());
        check(out, "plain save", tag, plain.save());
    }

    /** 저장 모양을 시험이 따로 읽는다. */
    private static final class AttributeModifierTag {
        static AttributeModifier read(CompoundTag t) {
            for (var op : AttributeModifier.Operation.values()) {
                if (op.getSerializedName().equals(t.getStringOr("operation", ""))) return new AttributeModifier(ResourceLocation.parse(t.getStringOr("id", "")), t.getDoubleOr("amount", 0.0), op);
            }
            return null;
        }
    }

    private static void combat(List<String> out) {
        LivingEntity pig = (LivingEntity) spawn(EntityType.PIG), zombie = (LivingEntity) spawn(EntityType.ZOMBIE);
        var tracker = (net.minecraft.world.damagesource.CombatTracker) call(pig, "getCombatTracker");
        check(out, "one tracker", true, tracker == call(pig, "getCombatTracker"));
        check(out, "no damage yet", "death.attack.generic", key(tracker.getDeathMessage()));
        tracker.recordDamage(level.damageSources().mobAttack(zombie), 2.0F);
        check(out, "killed by a mob", "death.attack.mob", key(tracker.getDeathMessage()));
        check(out, "just started", 0, tracker.getCombatDuration());
        tracker.recheckStatus();
        check(out, "still in combat", "death.attack.mob", key(tracker.getDeathMessage()));
        ((org.bukkit.entity.LivingEntity) pig.getBukkitEntity()).damage(1.0);
        check(out, "server damage is recorded", "death.attack.generic", key(tracker.getDeathMessage()));
    }

    private static String key(net.minecraft.network.chat.Component c) {
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(io.papermc.paper.adventure.PaperAdventure.asAdventure(c)).replaceAll(".*?\"translate\":\"(death[^\"]*)\".*", "$1");
    }

    private static void kinds(List<String> out) {
        for (EntityType<?> type : List.of(EntityType.ALLAY, EntityType.PILLAGER)) {
            Entity mob = spawn(type);
            var bag = (net.minecraft.world.SimpleContainer) call(mob, "getInventory");
            int last = type == EntityType.ALLAY ? 0 : 4;
            check(out, "bag size", last + 1, bag.getContainerSize());
            bag.setItem(last, new ItemStack(Items.STONE, 3));
            var inv = ((org.bukkit.inventory.InventoryHolder) mob.getBukkitEntity()).getInventory();
            check(out, "bag slot", 3, inv.getItem(last) == null ? null : inv.getItem(last).getAmount());
        }
        Entity sheep = spawn(EntityType.SHEEP);
        check(out, "sheep is not eating", 0.0F, call(sheep, "getHeadEatPositionScale", 0.0F));
        set(sheep, "Sheep$eatAnimationTick", 20);
        check(out, "sheep eats", 1.0F, call(sheep, "getHeadEatPositionScale", 0.0F));
        Entity arrow = make(EntityType.ARROW);
        var bell = BuiltInRegistries.SOUND_EVENT.getValue(ResourceLocation.parse("minecraft:block.bell.use"));
        check(out, "arrow sound", "minecraft:entity.arrow.hit", ((net.minecraft.sounds.SoundEvent) call(arrow, "getHitGroundSoundEvent")).location().toString());
        call(arrow, "setSoundEvent", bell);
        level.addFreshEntity(arrow, SpawnReason.CUSTOM);
        check(out, "written arrow sound", org.bukkit.Sound.BLOCK_BELL_USE, ((org.bukkit.entity.AbstractArrow) arrow.getBukkitEntity()).getHitSound());
        check(out, "arrow sound in the world", bell, call(arrow, "getHitGroundSoundEvent"));
    }
}

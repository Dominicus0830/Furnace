// 물약·경험치 병·효과 구름·스포너·동물·주민·화살 수 이벤트 다리. Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockSnapshot;

final class PotionMobMappings {

    private PotionMobMappings() {}

    static void register() {
        potions();
        spawners();
        mobs();
    }

    private static Block hitBlock(BlockSnapshot hit) { return hit == null ? null : Compat.block(hit.world(), hit.pos()); }

    private static Entity handle(LivingEntity le) { return ((org.bukkit.craftbukkit.entity.CraftEntity) le).furnaceHandle(); }

    private static List<LivingEntity> living(Collection<Entity> list) {
        var out = new java.util.ArrayList<LivingEntity>(list.size());
        for (var e : list) if (Compat.entity(e) instanceof LivingEntity le) out.add(le);
        return out;
    }

    /** Bukkit 쪽 모음이 달라졌을 때만 Furnace 목록을 갈아 끼운다. */
    private static void store(List<Entity> to, Collection<LivingEntity> from) {
        if (new HashSet<>(living(to)).equals(new HashSet<>(from))) return;
        to.clear();
        for (var le : from) if (le instanceof org.bukkit.craftbukkit.entity.CraftEntity) to.add(handle(le));
    }

    private static void show(Collection<LivingEntity> to, List<Entity> from) {
        var now = living(from);
        if (new HashSet<>(to).equals(new HashSet<>(now))) return;
        to.clear();
        to.addAll(now);
    }

    private static void potions() {
        EventBridge.reg(org.domi.furnace.api.event.entity.PotionSplashEvent.class, org.bukkit.event.entity.PotionSplashEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.ThrownPotion potion)) return null;
                    var affected = new java.util.LinkedHashMap<LivingEntity, Double>();
                    for (var e : f.affectedEntities()) if (Compat.entity(e) instanceof LivingEntity le) affected.put(le, f.intensity(e));
                    return new org.bukkit.event.entity.PotionSplashEvent(potion, Compat.entity(f.hitEntity()), hitBlock(f.hitBlock()), face(f.hitFace()), affected);
                },
                (f, b) -> {
                    for (var e : f.affectedEntities()) if (Compat.entity(e) instanceof LivingEntity le && b.getIntensity(le) == 0.0) f.intensity(e, 0.0);
                    for (var le : b.getAffectedEntities()) if (le instanceof org.bukkit.craftbukkit.entity.CraftEntity && f.intensity(handle(le)) != b.getIntensity(le)) f.intensity(handle(le), b.getIntensity(le));
                },
                (f, b) -> {
                    for (var le : List.copyOf(b.getAffectedEntities())) if (f.intensity(handle(le)) != b.getIntensity(le)) b.setIntensity(le, f.intensity(handle(le)));
                    for (var e : f.affectedEntities()) if (Compat.entity(e) instanceof LivingEntity le && b.getIntensity(le) != f.intensity(e)) b.setIntensity(le, f.intensity(e));
                });
        // PotionSplashEvent 의 처리기 목록을 같이 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.WaterBottleSplashEvent.class, io.papermc.paper.event.entity.WaterBottleSplashEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.ThrownPotion potion)) return null;
                    var damage = new java.util.LinkedHashMap<LivingEntity, Double>();
                    for (var le : living(f.toDamage())) damage.put(le, 1.0);
                    return new io.papermc.paper.event.entity.WaterBottleSplashEvent(potion, Compat.entity(f.hitEntity()), hitBlock(f.hitBlock()), face(f.hitFace()), damage,
                            new java.util.LinkedHashSet<>(living(f.toRehydrate())), new java.util.LinkedHashSet<>(living(f.toExtinguish())));
                },
                (f, b) -> {
                    store(f.toDamage(), b.getToDamage());
                    store(f.toRehydrate(), b.getToRehydrate());
                    store(f.toExtinguish(), b.getToExtinguish());
                },
                (f, b) -> {
                    var damage = living(f.toDamage());
                    for (var le : b.getToDamage()) if (!damage.contains(le)) b.doNotDamageAsWaterSensitive(le);
                    for (var le : damage) if (!b.getToDamage().contains(le)) b.damageAsWaterSensitive(le);
                    show(b.getToRehydrate(), f.toRehydrate());
                    show(b.getToExtinguish(), f.toExtinguish());
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.LingeringPotionSplashEvent.class, org.bukkit.event.entity.LingeringPotionSplashEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.ThrownPotion potion && Compat.entity(f.cloud()) instanceof org.bukkit.entity.AreaEffectCloud cloud
                        ? new org.bukkit.event.entity.LingeringPotionSplashEvent(potion, Compat.entity(f.hitEntity()), hitBlock(f.hitBlock()), face(f.hitFace()), cloud) : null,
                (f, b) -> f.allowsEmptyCreation(b.allowsEmptyCreation()), (f, b) -> b.allowsEmptyCreation(f.allowsEmptyCreation()));
        EventBridge.reg(org.domi.furnace.api.event.entity.ExpBottleEvent.class, org.bukkit.event.entity.ExpBottleEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.ThrownExpBottle bottle
                        ? new org.bukkit.event.entity.ExpBottleEvent(bottle, Compat.entity(f.hitEntity()), hitBlock(f.hitBlock()), face(f.hitFace()), f.experience()) : null,
                (f, b) -> {
                    f.experience(b.getExperience());
                    f.showEffect(b.getShowEffect());
                },
                (f, b) -> {
                    b.setExperience(f.experience());
                    b.setShowEffect(f.showEffect());
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.AreaEffectCloudApplyEvent.class, org.bukkit.event.entity.AreaEffectCloudApplyEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.AreaEffectCloud cloud ? new org.bukkit.event.entity.AreaEffectCloudApplyEvent(cloud, living(f.affectedEntities())) : null,
                (f, b) -> store(f.affectedEntities(), b.getAffectedEntities()), (f, b) -> show(b.getAffectedEntities(), f.affectedEntities()));
        EventBridge.reg(org.domi.furnace.api.event.entity.ProjectileCollideEvent.class, com.destroystokyo.paper.event.entity.ProjectileCollideEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Projectile projectile
                        ? new com.destroystokyo.paper.event.entity.ProjectileCollideEvent(projectile, Compat.entity(f.collidedWith())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.ArrowBodyCountChangeEvent.class, org.bukkit.event.entity.ArrowBodyCountChangeEvent.class,
                f -> Compat.entity(f.entity()) instanceof LivingEntity le ? new org.bukkit.event.entity.ArrowBodyCountChangeEvent(le, f.oldAmount(), f.newAmount(), f.reset()) : null,
                (f, b) -> f.newAmount(b.getNewAmount()), (f, b) -> b.setNewAmount(f.newAmount()));
    }

    private static org.bukkit.block.BlockFace face(String f) { return f == null ? null : Mappings.face(f); }

    /** EntitySpawnEvent 의 처리기 목록을 같이 쓴다. 뒤이은 CreatureSpawnEvent 는 서버가 월드에 넣을 때 따로 온다. */
    private static void spawners() {
        EventBridge.reg(org.domi.furnace.api.event.entity.SpawnerSpawnEvent.class, org.bukkit.event.entity.SpawnerSpawnEvent.class,
                f -> new org.bukkit.event.entity.SpawnerSpawnEvent(Compat.entity(f.entity()),
                        f.spawner() != null && Compat.block(f.world(), f.spawner()).getState() instanceof org.bukkit.block.CreatureSpawner s ? s : null), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.TrialSpawnerSpawnEvent.class, org.bukkit.event.entity.TrialSpawnerSpawnEvent.class,
                f -> new org.bukkit.event.entity.TrialSpawnerSpawnEvent(Compat.entity(f.entity()),
                        Compat.block(f.world(), f.spawner()).getState() instanceof org.bukkit.block.TrialSpawner s ? s : null), (f, b) -> {});
    }

    private static void mobs() {
        // 돼지는 하위 PigZapEvent 로(처리기 목록은 EntityZapEvent 하나)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityZapEvent.class, com.destroystokyo.paper.event.entity.EntityZapEvent.class,
                f -> {
                    if (!(Compat.entity(f.bolt()) instanceof org.bukkit.entity.LightningStrike bolt)) return null;
                    var e = Compat.entity(f.entity());
                    var to = Compat.entity(f.replacement());
                    return e instanceof org.bukkit.entity.Pig pig && to instanceof org.bukkit.entity.PigZombie piglin ? new org.bukkit.event.entity.PigZapEvent(pig, bolt, piglin)
                            : new com.destroystokyo.paper.event.entity.EntityZapEvent(e, bolt, to);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.class, org.bukkit.event.entity.VillagerCareerChangeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Villager v ? new org.bukkit.event.entity.VillagerCareerChangeEvent(v, profession(f.profession()),
                        org.bukkit.event.entity.VillagerCareerChangeEvent.ChangeReason.valueOf(f.reason().name())) : null,
                (f, b) -> f.profession(b.getProfession().getKey().toString()), (f, b) -> b.setProfession(profession(f.profession())));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityEnterLoveModeEvent.class, org.bukkit.event.entity.EntityEnterLoveModeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Animals a
                        ? new org.bukkit.event.entity.EntityEnterLoveModeEvent(a, f.player() == null ? null : Compat.player(f.player()), f.ticksInLove()) : null,
                (f, b) -> f.ticksInLove(b.getTicksInLove()), (f, b) -> b.setTicksInLove(f.ticksInLove()));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntitySpellCastEvent.class, org.bukkit.event.entity.EntitySpellCastEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Spellcaster s
                        ? new org.bukkit.event.entity.EntitySpellCastEvent(s, org.bukkit.entity.Spellcaster.Spell.valueOf(f.spell().name())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.BatToggleSleepEvent.class, org.bukkit.event.entity.BatToggleSleepEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Bat bat ? new org.bukkit.event.entity.BatToggleSleepEvent(bat, f.awake()) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.PiglinBarterEvent.class, org.bukkit.event.entity.PiglinBarterEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Piglin piglin ? new org.bukkit.event.entity.PiglinBarterEvent(piglin, CompatItems.copyOf(f.input()), bukkit(f.outcome())) : null,
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>();
                    for (var s : b.getOutcome()) if (s != null) now.add(CompatItems.toFurnace(s));
                    if (now.equals(f.outcome())) return;
                    f.outcome().clear();
                    f.outcome().addAll(now);
                },
                (f, b) -> {
                    var now = bukkit(f.outcome());
                    if (now.equals(b.getOutcome())) return;
                    b.getOutcome().clear();
                    b.getOutcome().addAll(now);
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.HorseJumpEvent.class, org.bukkit.event.entity.HorseJumpEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.AbstractHorse horse ? new org.bukkit.event.entity.HorseJumpEvent(horse, f.power()) : null,
                (f, b) -> f.power(b.getPower()), (f, b) -> b.setPower(f.power()));
        EventBridge.reg(org.domi.furnace.api.event.entity.StriderTemperatureChangeEvent.class, org.bukkit.event.entity.StriderTemperatureChangeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Strider s ? new org.bukkit.event.entity.StriderTemperatureChangeEvent(s, f.shivering()) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.WitchReadyPotionEvent.class, com.destroystokyo.paper.event.entity.WitchReadyPotionEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Witch w
                        ? new com.destroystokyo.paper.event.entity.WitchReadyPotionEvent(w, f.potion() == null ? null : CompatItems.copyOf(f.potion())) : null,
                (f, b) -> {
                    var now = b.getPotion() == null ? null : CompatItems.toFurnace(b.getPotion());
                    if (!java.util.Objects.equals(now, f.potion())) f.potion(now);
                },
                (f, b) -> b.setPotion(f.potion() == null ? null : CompatItems.copyOf(f.potion())));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityFertilizeEggEvent.class, io.papermc.paper.event.entity.EntityFertilizeEggEvent.class,
                f -> Compat.entity(f.entity()) instanceof LivingEntity mother && Compat.entity(f.father()) instanceof LivingEntity father
                        ? new io.papermc.paper.event.entity.EntityFertilizeEggEvent(mother, father, f.breeder() == null ? null : Compat.player(f.breeder()),
                                f.bredWith() == null ? null : CompatItems.copyOf(f.bredWith()), f.experience()) : null,
                (f, b) -> f.experience(b.getExperience()), (f, b) -> b.setExperience(f.experience()));
    }

    private static org.bukkit.entity.Villager.Profession profession(String key) { return Registry.VILLAGER_PROFESSION.get(NamespacedKey.fromString(key)); }

    private static List<org.bukkit.inventory.ItemStack> bukkit(List<org.domi.furnace.api.item.ItemStack> list) {
        var out = new java.util.ArrayList<org.bukkit.inventory.ItemStack>(list.size());
        for (var s : list) if (s != null) out.add(CompatItems.copyOf(s));
        return out;
    }
}

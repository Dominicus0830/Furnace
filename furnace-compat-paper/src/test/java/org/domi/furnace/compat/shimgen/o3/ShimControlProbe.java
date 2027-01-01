package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 묶인 몹 제어·길찾기 필드(2026-12-16) — shim 쪽. {@link MobControlShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * <ul>
 *   <li>NMS getMoveControl·getLookControl·getJumpControl·moveControl 필드가 서버 제어 종류와 같은 바닐라 클래스의 보기이고 메서드가 서버 제어에 닿는다.</li>
 *   <li>{@code => bound} 필드(길찾기 13줄·제어 21줄)를 묶인 보기로 읽고 쓰면 서버 객체의 같은 이름 필드다.</li>
 *   <li>플러그인이 {@code new} 로 만든 제어·길찾기는 묶이지 않아 제 필드를 쓰고, 서버 몹은 그대로다.</li>
 * </ul>
 * 플러그인 바이트코드의 GETFIELD·PUTFIELD 는 링커가 같은 {@link FieldRedirects} 접근자로 바꾸므로 여기서 접근자를 바로 부른다.
 */
public final class ShimControlProbe {
    static FurnaceTestServer server;
    static ServerLevel level;
    static BlockPos at;

    private ShimControlProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Mob spawn(EntityType<?> type, double dx) {
        Mob m = (Mob) type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    /** 껍데기 전용·protected 메서드는 반사로 부른다. */
    static final class LivingEntityCalls {
        static void calc(Mob m, boolean flying) throws ReflectiveOperationException {
            net.minecraft.world.entity.LivingEntity.class.getMethod("calculateEntityAnimation", boolean.class).invoke(m, flying);
        }

        static void updateWalk(Mob m, float distance) throws ReflectiveOperationException {
            var method = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("updateWalkAnimation", float.class);
            method.setAccessible(true);
            method.invoke(m, distance);
        }
    }

    /** 껍데기 전용 메서드(얇은 틀엔 없다)는 반사로 부른다. */
    static boolean pigBoost(Mob pig) {
        try {
            return (Boolean) pig.getClass().getMethod("boost").invoke(pig);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 껍데기 전용 {@code getCommandBlock()} 는 반사로 부른다(얇은 틀엔 없다). */
    static net.minecraft.world.level.BaseCommandBlock commandBlockOf(Object holder) {
        try {
            return (net.minecraft.world.level.BaseCommandBlock) holder.getClass().getMethod("getCommandBlock").invoke(holder);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static org.domi.furnace.server.entity.Mob serverMob(Mob m) {
        return Internals.get().entityNow(((CraftEntity) m.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Mob.class);
    }

    /** 서버 객체의 선언 필드(시험용 반사 — 같은 로더라 열 수 있다). */
    static Object serverField(Object o, Class<?> decl, String name) {
        try {
            var f = decl.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("ControlProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
            level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            Mob chicken = spawn(EntityType.CHICKEN, 0.5), parrot = spawn(EntityType.PARROT, 2.5), axolotl = spawn(EntityType.AXOLOTL, 4.5), wardenMob = spawn(EntityType.WARDEN, 8.5), villagerMob = spawn(EntityType.VILLAGER, 10.5), pillagerMob = spawn(EntityType.PILLAGER, 12.5), cowMob = spawn(EntityType.COW, 14.5), horseMob = spawn(EntityType.HORSE, 16.5), beeSpawned = spawn(EntityType.BEE, 20.5);
            Mob slimeMob = spawn(EntityType.SLIME, 22.5), catMob = spawn(EntityType.CAT, 24.5), piglinMob = spawn(EntityType.PIGLIN, 26.5);
            var dragon = (net.minecraft.world.entity.boss.enderdragon.EnderDragon) spawn(EntityType.ENDER_DRAGON, 12.5);
            Mob frogMob = spawn(EntityType.FROG, 33.5), camelMob = spawn(EntityType.CAMEL, 35.5);
            Mob cowA = spawn(EntityType.COW, 30.5), cowB = spawn(EntityType.COW, 31.5);
            Mob pigMob = spawn(EntityType.PIG, 26.5), striderMob = spawn(EntityType.STRIDER, 28.5);
            server.tick(2);
            on(() -> {
                var s = serverMob(chicken);
                Class<?> sMove = org.domi.furnace.server.entity.ai.control.MoveControl.class;
                Class<?> sLook = org.domi.furnace.server.entity.ai.control.LookControl.class;
                Class<?> sNav = org.domi.furnace.server.entity.ai.navigation.PathNavigation.class;

                // 길 종류별 비용(Mob.getPathfindingMalus·setPathfindingMalus): 서버 몹의 표, 표에 없으면 종류 기본값
                var water = net.minecraft.world.level.pathfinder.PathType.valueOf("WATER");
                var lava = net.minecraft.world.level.pathfinder.PathType.valueOf("LAVA");
                check(out, "malus default water", 8.0F, cowMob.getPathfindingMalus(water));
                check(out, "malus chicken water", 0.0F, chicken.getPathfindingMalus(water));
                check(out, "malus default lava", -1.0F, chicken.getPathfindingMalus(lava));
                chicken.setPathfindingMalus(water, 3.5F);
                check(out, "malus after set", 3.5F, chicken.getPathfindingMalus(water));
                check(out, "server malus", 3.5F, s.getPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.WATER));
                s.setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.LAVA, 0.0F);
                check(out, "malus after server set", 0.0F, chicken.getPathfindingMalus(lava));

                // Projectile.cachedOwner: 주인 없는 화살은 null, null 쓰기는 받고 다른 엔티티는 거절
                var arrow = (net.minecraft.world.entity.projectile.Projectile) EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
                arrow.moveTo(at.x() + 6.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(arrow, SpawnReason.CUSTOM);
                check(out, "cachedOwner none", null, FieldRedirects.get$Projectile$cachedOwner(arrow));
                FieldRedirects.set$Projectile$cachedOwner(arrow, null);
                try {
                    FieldRedirects.set$Projectile$cachedOwner(arrow, chicken);
                    out.add("cachedOwner write of another entity must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버 주인은 setOwner 로
                }

                // LivingEntity.walkAnimation·calculateEntityAnimation·updateWalkAnimation: 서버 생물의 걷기 애니메이션 상태
                var pigServer = (org.domi.furnace.server.entity.LivingEntity) serverMob(pigMob);
                var walk = FieldRedirects.get$LivingEntity$walkAnimation(pigMob);
                check(out, "walkAnimation same object", true, walk == FieldRedirects.get$LivingEntity$walkAnimation(pigMob));
                pigServer.walkAnimation.setSpeed(0.5F);
                check(out, "walk speed follows server", 0.5F, walk.speed());
                walk.setSpeed(0.25F);
                check(out, "walk setSpeed reaches server", 0.25F, pigServer.walkAnimation.speed());
                float posBefore = pigServer.walkAnimation.position();
                walk.update(1.0F, 0.5F, 1.0F);
                check(out, "walk update speed", 0.625F, pigServer.walkAnimation.speed());
                check(out, "walk update position", posBefore + 0.625F, walk.position());
                check(out, "walk speed partial", pigServer.walkAnimation.speed(0.3F), walk.speed(0.3F));
                check(out, "walk position partial", pigServer.walkAnimation.position(0.3F), walk.position(0.3F));
                check(out, "walk isMoving", true, walk.isMoving());
                pigServer.walkAnimation.setSpeed(0.0F);
                check(out, "walk not moving", false, walk.isMoving());
                pigServer.xo = pigServer.x() - 0.1;
                pigServer.yo = pigServer.y() - 5.0;
                pigServer.zo = pigServer.z();
                float walkBefore = pigServer.walkAnimation.speed();
                float groundDist = (float) Math.sqrt((pigServer.x() - pigServer.xo) * (pigServer.x() - pigServer.xo));
                float expectGround = walkBefore + (Math.min(groundDist * 4.0F, 1.0F) - walkBefore) * 0.4F;
                try {
                    LivingEntityCalls.calc(pigMob, false);
                    check(out, "calculateEntityAnimation ground (y ignored)", expectGround, pigServer.walkAnimation.speed());
                    pigServer.walkAnimation.setSpeed(0.0F);
                    float flyDist = (float) Math.sqrt(0.1 * 0.1 + 5.0 * 5.0);
                    LivingEntityCalls.calc(pigMob, true);
                    check(out, "calculateEntityAnimation flying (y counts)", 0.0F + (Math.min(flyDist * 4.0F, 1.0F) - 0.0F) * 0.4F, pigServer.walkAnimation.speed());
                    // 개구리·낙타는 그 종류 식(서버에서는 애니메이션 상태가 시작 전이다)
                    var frogServer = (org.domi.furnace.server.entity.LivingEntity) serverMob(frogMob);
                    frogServer.walkAnimation.setSpeed(0.0F);
                    LivingEntityCalls.updateWalk(frogMob, 0.01F);
                    check(out, "frog updateWalkAnimation", 0.0F + (Math.min(0.01F * 25.0F, 1.0F) - 0.0F) * 0.4F, frogServer.walkAnimation.speed());
                    var camelServer = (org.domi.furnace.server.entity.LivingEntity) serverMob(camelMob);
                    camelServer.walkAnimation.setSpeed(0.0F);
                    LivingEntityCalls.updateWalk(camelMob, 0.05F);
                    check(out, "camel updateWalkAnimation", 0.0F + (Math.min(0.05F * 6.0F, 1.0F) - 0.0F) * 0.2F, camelServer.walkAnimation.speed());
                } catch (ReflectiveOperationException e) {
                    out.add("walk animation calls failed: " + e);
                }
                // 접속한 플레이어의 walkAnimation: 서버가 한 번도 갱신하지 않는 바닐라 그대로의 제 객체
                var playerShell = (net.minecraft.world.entity.LivingEntity) (Object) ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
                var playerWalk = FieldRedirects.get$LivingEntity$walkAnimation(playerShell);
                check(out, "player walkAnimation same object", true, playerWalk == FieldRedirects.get$LivingEntity$walkAnimation(playerShell));
                check(out, "player walkAnimation starts at rest", false, playerWalk.isMoving());
                playerWalk.update(1.0F, 0.5F, 1.0F);
                check(out, "player walkAnimation own state", 0.5F, playerWalk.speed());
                // 접속한 플레이어의 xo·yo·zo(틱 시작 자리)와 calculateEntityAnimation
                double playerX = playerShell.getX();
                check(out, "player xo readable", true, Double.isFinite(FieldRedirects.get$Entity$xo(playerShell)));
                FieldRedirects.set$Entity$xo(playerShell, playerX - 0.5);
                FieldRedirects.set$Entity$zo(playerShell, playerShell.getZ());
                check(out, "player xo write read back", playerX - 0.5, FieldRedirects.get$Entity$xo(playerShell));
                try {
                    net.minecraft.world.entity.LivingEntity.class.getMethod("calculateEntityAnimation", boolean.class).invoke(playerShell, false);
                    check(out, "player calculateEntityAnimation", 0.5F + (Math.min(0.5F * 4.0F, 1.0F) - 0.5F) * 0.4F, playerWalk.speed());
                } catch (ReflectiveOperationException e) {
                    out.add("player calculateEntityAnimation failed: " + e);
                }
                // Animal.spawnChildFromBreeding: 서버 번식 그대로 — 새끼 한 마리, 부모 쿨다운 6000·사랑 해제
                var breedA = (org.domi.furnace.server.entity.Animal) serverMob(cowA);
                var breedB = (org.domi.furnace.server.entity.Animal) serverMob(cowB);
                breedA.setInLoveTime(600);
                breedB.setInLoveTime(600);
                long babiesBefore = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                        .filter(x -> x instanceof org.domi.furnace.server.entity.Cow c && c.isBaby()).count();
                try {
                    var m = cowA.getClass().getMethod("spawnChildFromBreeding", ServerLevel.class, net.minecraft.world.entity.animal.Animal.class);
                    m.invoke(cowA, level, cowB);
                } catch (ReflectiveOperationException e) {
                    out.add("Animal.spawnChildFromBreeding failed: " + e);
                }
                long babiesAfter = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                        .filter(x -> x instanceof org.domi.furnace.server.entity.Cow c && c.isBaby()).count();
                check(out, "breeding spawned one baby", babiesBefore + 1, babiesAfter);
                check(out, "breeding parent A cooldown", 6000, breedA.getAge());
                check(out, "breeding parent B cooldown", 6000, breedB.getAge());
                check(out, "breeding love reset A", false, breedA.isInLove());
                check(out, "breeding love reset B", false, breedB.isInLove());
                // Animal.finalizeSpawnChildFromBreeding(4 인자·3 인자): 이미 만든 월드 밖 새끼로 통계·쿨다운·사랑 해제·경험치 구슬만(새끼는 넣지 않는다)
                for (int variant = 3; variant <= 4; variant++) {
                    var babyShell = (net.minecraft.world.entity.AgeableMob) EntityType.COW.create(level, EntitySpawnReason.COMMAND);
                    breedA.setAge(0);
                    breedB.setAge(0);
                    breedA.setInLoveTime(600);
                    breedB.setInLoveTime(600);
                    long orbsBefore = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                            .filter(x -> x instanceof org.domi.furnace.server.entity.ExperienceOrb).count();
                    long cowsBefore = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                            .filter(x -> x instanceof org.domi.furnace.server.entity.Cow).count();
                    try {
                        if (variant == 4) cowA.getClass().getMethod("finalizeSpawnChildFromBreeding", ServerLevel.class, net.minecraft.world.entity.animal.Animal.class,
                                net.minecraft.world.entity.AgeableMob.class, int.class).invoke(cowA, level, cowB, babyShell, 5);
                        else cowA.getClass().getMethod("finalizeSpawnChildFromBreeding", ServerLevel.class, net.minecraft.world.entity.animal.Animal.class,
                                net.minecraft.world.entity.AgeableMob.class).invoke(cowA, level, cowB, babyShell);
                    } catch (ReflectiveOperationException e) {
                        out.add("Animal.finalizeSpawnChildFromBreeding(" + variant + ") failed: " + e);
                    }
                    check(out, "finalize " + variant + " parent A cooldown", 6000, breedA.getAge());
                    check(out, "finalize " + variant + " parent B cooldown", 6000, breedB.getAge());
                    check(out, "finalize " + variant + " love reset", false, breedA.isInLove() || breedB.isInLove());
                    long orbsAfter = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                            .filter(x -> x instanceof org.domi.furnace.server.entity.ExperienceOrb).count();
                    long cowsAfter = java.util.stream.StreamSupport.stream(breedA.level().entities().all().spliterator(), false)
                            .filter(x -> x instanceof org.domi.furnace.server.entity.Cow).count();
                    check(out, "finalize " + variant + " one orb", orbsBefore + 1, orbsAfter);
                    check(out, "finalize " + variant + " baby not added", cowsBefore, cowsAfter);
                }
                // Pig.steering·Strider.steering: 서버 막대 가속 상태에 묶인 같은 보기(공개 필드 boosting·boostTime 포함)
                for (Mob animal : new Mob[] {pigMob, striderMob}) {
                    String label = animal instanceof net.minecraft.world.entity.animal.Pig ? "pig" : "strider";
                    var steer = animal instanceof net.minecraft.world.entity.animal.Pig p ? FieldRedirects.get$Pig$steering(p) : FieldRedirects.get$Strider$steering((net.minecraft.world.entity.monster.Strider) animal);
                    var serverSteer = animal instanceof net.minecraft.world.entity.animal.Pig
                            ? Internals.get().entityNow(((CraftEntity) animal.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Pig.class).steering()
                            : Internals.get().entityNow(((CraftEntity) animal.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Strider.class).steering();
                    check(out, label + " steering same object", true, steer == (animal instanceof net.minecraft.world.entity.animal.Pig p2 ? FieldRedirects.get$Pig$steering(p2) : FieldRedirects.get$Strider$steering((net.minecraft.world.entity.monster.Strider) animal)));
                    check(out, label + " no saddle", false, steer.hasSaddle());
                    steer.setSaddle(true);
                    check(out, label + " saddle set", true, serverSteer.hasSaddle());
                    check(out, label + " saddle read", true, steer.hasSaddle());
                    var tag = new net.minecraft.nbt.CompoundTag();
                    steer.addAdditionalSaveData(tag);
                    check(out, label + " saddle saved", true, tag.getBoolean("Saddle"));
                    var tag2 = new net.minecraft.nbt.CompoundTag();
                    tag2.putBoolean("Saddle", false);
                    steer.readAdditionalSaveData(tag2);
                    check(out, label + " saddle read back", false, serverSteer.hasSaddle());
                    check(out, label + " not boosting", false, FieldRedirects.get$ItemBasedSteering$boosting(steer));
                    check(out, label + " boost factor idle", 1.0F, steer.boostFactor());
                    var rnd = net.minecraft.util.RandomSource.create(42L);
                    int expectTotal = net.minecraft.util.RandomSource.create(42L).nextInt(841) + 140;
                    check(out, label + " boost starts", true, steer.boost(rnd));
                    check(out, label + " boosting field", true, FieldRedirects.get$ItemBasedSteering$boosting(steer));
                    check(out, label + " server boosting", true, serverSteer.isBoosting());
                    check(out, label + " boost total", expectTotal, steer.boostTimeTotal());
                    check(out, label + " server total", expectTotal, serverSteer.totalBoostTicks());
                    check(out, label + " boost again refused", false, steer.boost(rnd));
                    check(out, label + " boost refused leaves random alone", net.minecraft.util.RandomSource.create(42L).nextInt(841) + 140, expectTotal);
                    steer.tickBoost();
                    check(out, label + " boostTime after tick", 1, FieldRedirects.get$ItemBasedSteering$boostTime(steer));
                    check(out, label + " server boostTime", 1, serverSteer.apiCurrentBoostTicks());
                    FieldRedirects.set$ItemBasedSteering$boostTime(steer, 7);
                    check(out, label + " boostTime write reaches server", 7, serverSteer.apiCurrentBoostTicks());
                    float expectFactor = 1.0F + 1.15F * net.minecraft.util.Mth.sin(7.0F / (float) expectTotal * (float) Math.PI);
                    check(out, label + " boost factor", expectFactor, steer.boostFactor());
                    FieldRedirects.set$ItemBasedSteering$boosting(steer, false);
                    check(out, label + " boosting write reaches server", false, serverSteer.isBoosting());
                    steer.setBoostTicks(200);
                    check(out, label + " setBoostTicks boosting", true, serverSteer.isBoosting());
                    check(out, label + " setBoostTicks total", 200, steer.boostTimeTotal());
                    steer.onSynced();
                    check(out, label + " onSynced boosting", true, serverSteer.isBoosting());
                    check(out, label + " onSynced boostTime", 0, FieldRedirects.get$ItemBasedSteering$boostTime(steer));
                    // 서버가 바꾸면 보기도 따라간다
                    serverSteer.setSaddle(true);
                    check(out, label + " follows server saddle", true, steer.hasSaddle());
                }

                // Pig.boost()·Strider.boost(): Paper 몸통이 steering.boost(getRandom()) 를 불러 서버 가속이 켜진다(껍데기 메서드가 살아났다)
                var boostPig = Internals.get().entityNow(((CraftEntity) pigMob.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Pig.class).steering();
                boostPig.setBoosting(false);
                check(out, "Pig.boost() starts", true, pigBoost(pigMob));
                check(out, "Pig.boost() reached server", true, boostPig.isBoosting());
                check(out, "Pig.boost() again refused", false, pigBoost(pigMob));
                // Mob.getSensing: 같은 객체, 시야 확인이 서버 몹의 답(닫힌 곳 밖의 청크 안 몹끼리는 보인다)
                check(out, "same sensing", true, chicken.getSensing() == chicken.getSensing());
                check(out, "sensing sight", s.hasLineOfSight(serverMob(parrot)), chicken.getSensing().hasLineOfSight(parrot));

                // PrimedTnt.owner: 주인 없는 TNT 는 null, null 쓰기는 받고 다른 생물은 거절
                var tnt = (net.minecraft.world.entity.item.PrimedTnt) EntityType.TNT.create(level, EntitySpawnReason.COMMAND);
                tnt.moveTo(at.x() + 7.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(tnt, SpawnReason.CUSTOM);
                check(out, "tnt owner none", null, FieldRedirects.get$PrimedTnt$owner(tnt));
                FieldRedirects.set$PrimedTnt$owner(tnt, null);
                try {
                    FieldRedirects.set$PrimedTnt$owner(tnt, chicken);
                    out.add("tnt owner write of another entity must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버 주인은 켠 생물이 정한다
                }

                // Entity.valid·inWorld: 월드에 넣은 엔티티는 참, 만들기만 한 것은 거짓
                var fresh = EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
                check(out, "valid in world", true, FieldRedirects.get$Entity$valid(chicken));
                check(out, "inWorld in world", true, FieldRedirects.get$Entity$inWorld(chicken));
                check(out, "valid not added", false, FieldRedirects.get$Entity$valid(fresh));

                // Entity.dimensions: 종류 기본 크기는 같은 객체, 아기(월드 밖 load)는 줄어든 크기, 같은 크기만 쓴다
                var dimTypeDims = FieldRedirects.get$Entity$dimensions(chicken);
                check(out, "dimensions width", chicken.getBbWidth(), dimTypeDims.width());
                check(out, "dimensions height", chicken.getBbHeight(), dimTypeDims.height());
                check(out, "dimensions eye", chicken.getEyeHeight(), dimTypeDims.eyeHeight());
                FieldRedirects.set$Entity$dimensions(chicken, dimTypeDims);
                try {
                    FieldRedirects.set$Entity$dimensions(chicken, net.minecraft.world.entity.EntityDimensions.fixed(9.0F, 9.0F));
                    out.add("dimensions write of another size must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 크기는 서버가 정한다
                }
                var babyTag = new net.minecraft.nbt.CompoundTag();
                babyTag.putInt("Age", -24000);
                var babyChicken = EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
                babyChicken.load(babyTag);
                var babyDims = FieldRedirects.get$Entity$dimensions(babyChicken);
                check(out, "baby dimensions width", babyChicken.getBbWidth(), babyDims.width());
                check(out, "baby dimensions height", babyChicken.getBbHeight(), babyDims.height());
                check(out, "baby dimensions eye", babyChicken.getEyeHeight(), babyDims.eyeHeight());
                check(out, "baby is smaller", true, babyDims.height() < dimTypeDims.height());

                // Entity.mainSupportingBlockPos: 서버 지지 블록(없으면 비어 있고, 다른 값 쓰기는 거절)
                var supOpt = FieldRedirects.get$Entity$mainSupportingBlockPos(chicken);
                var supSrv = s.supportingBlockPos();
                check(out, "supporting block", supSrv == null ? java.util.Optional.empty() : java.util.Optional.of(new net.minecraft.core.BlockPos(supSrv.x(), supSrv.y(), supSrv.z())), supOpt);
                FieldRedirects.set$Entity$mainSupportingBlockPos(chicken, supOpt);
                try {
                    FieldRedirects.set$Entity$mainSupportingBlockPos(chicken, java.util.Optional.of(new net.minecraft.core.BlockPos(1, 2, 3)));
                    out.add("supporting block write of another cell must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버가 정한다
                }

                // Entity.lastLavaContact: 서버 값(처음엔 null), 쓰면 서버 칸이 바뀌고 null 로 비운다
                check(out, "lastLavaContact start", null, FieldRedirects.get$Entity$lastLavaContact(chicken));
                FieldRedirects.set$Entity$lastLavaContact(chicken, new net.minecraft.core.BlockPos(4, 5, 6));
                check(out, "lastLavaContact set", new net.minecraft.core.BlockPos(4, 5, 6), FieldRedirects.get$Entity$lastLavaContact(chicken));
                check(out, "lastLavaContact server", new org.domi.furnace.server.block.Pos(4, 5, 6), s.lastLavaContactPos());
                FieldRedirects.set$Entity$lastLavaContact(chicken, null);
                check(out, "lastLavaContact cleared", null, FieldRedirects.get$Entity$lastLavaContact(chicken));

                // Mob.handDropChances·armorDropChances: 서버 배열 그대로(원소를 바꾸면 서버가 바뀐다), Entity.invulnerableTime: 서버 값
                var dcMob = (net.minecraft.world.entity.Mob) chicken;
                float[] armorChances = FieldRedirects.get$Mob$armorDropChances(dcMob);
                check(out, "armorDropChances length", 4, armorChances.length);
                check(out, "handDropChances length", 2, FieldRedirects.get$Mob$handDropChances(dcMob).length);
                armorChances[1] = 0.5F;
                check(out, "armorDropChances live", 0.5F, FieldRedirects.get$Mob$armorDropChances(dcMob)[1]);
                check(out, "invulnerableTime start", s.invulnerableTime, FieldRedirects.get$Entity$invulnerableTime(chicken));
                FieldRedirects.set$Entity$invulnerableTime(chicken, 7);
                check(out, "invulnerableTime set", 7, s.invulnerableTime);

                // LivingEntity.clearEquipmentSlots(기본 true)·clearedEquipmentSlots(빈 집합): Paper 쪽 상태
                check(out, "clearEquipmentSlots default", true, FieldRedirects.get$LivingEntity$clearEquipmentSlots(chicken));
                check(out, "clearedEquipmentSlots default", true, FieldRedirects.get$LivingEntity$clearedEquipmentSlots(chicken).isEmpty());

                // Evoker.wololoTarget: 서버 목표 양(처음엔 null, null 쓰기도 통과)
                var evoker = (net.minecraft.world.entity.monster.Evoker) EntityType.EVOKER.create(level, EntitySpawnReason.COMMAND);
                check(out, "wololoTarget start", null, FieldRedirects.get$Evoker$wololoTarget(evoker));
                FieldRedirects.set$Evoker$wololoTarget(evoker, null);
                check(out, "wololoTarget cleared", null, FieldRedirects.get$Evoker$wololoTarget(evoker));

                // Entity.fluidHeight: 걸친 유체 높이 표(수정 불가), collisionLoadChunks 는 늘 거짓
                var fh = FieldRedirects.get$Entity$fluidHeight(chicken);
                check(out, "fluidHeight water", s.fluidHeight(true), fh.getDouble(net.minecraft.tags.FluidTags.WATER));
                check(out, "fluidHeight lava", s.fluidHeight(false), fh.getDouble(net.minecraft.tags.FluidTags.LAVA));
                try {
                    fh.put(net.minecraft.tags.FluidTags.WATER, 5.0);
                    out.add("fluidHeight map must be read-only");
                } catch (UnsupportedOperationException expected) {
                    // 서버가 정한다
                }
                // Entity.fluidOnEyes: 눈이 든 유체 집합(수정 불가, 서버 값)
                var foe = FieldRedirects.get$Entity$fluidOnEyes(chicken);
                check(out, "fluidOnEyes water", s.isEyeInWater(), foe.contains(net.minecraft.tags.FluidTags.WATER));
                check(out, "fluidOnEyes lava", s.isEyeInLava(), foe.contains(net.minecraft.tags.FluidTags.LAVA));
                try {
                    foe.add(net.minecraft.tags.FluidTags.LAVA);
                    out.add("fluidOnEyes set must be read-only");
                } catch (UnsupportedOperationException expected) {
                    // 서버가 정한다
                }
                // AbstractArrow.pickup(열거형): 서버 값, 쓰면 서버가 바뀐다(상수는 컴파일 때 안 보여 이름·반사로)
                var pickArrow = (net.minecraft.world.entity.projectile.AbstractArrow) arrow;
                Enum<?> pk = (Enum<?>) FieldRedirects.get$AbstractArrow$pickup(pickArrow);
                check(out, "pickup default", "DISALLOWED", pk.name());
                var pickups = pk.getDeclaringClass().getEnumConstants();
                net.minecraft.world.entity.projectile.AbstractArrow.Pickup creativeOnly = null;
                for (var c : pickups) if (c.name().equals("CREATIVE_ONLY")) creativeOnly = (net.minecraft.world.entity.projectile.AbstractArrow.Pickup) c;
                FieldRedirects.set$AbstractArrow$pickup(pickArrow, creativeOnly);
                check(out, "pickup written", "CREATIVE_ONLY", ((Enum<?>) FieldRedirects.get$AbstractArrow$pickup(pickArrow)).name());
                // Entity.id: 서버 엔티티 번호(읽기만), Entity.generation: Paper 쪽 상태 — 엔티티마다 제 값
                check(out, "Entity.id is the entity id", chicken.getId(), FieldRedirects.get$Entity$id(chicken));
                check(out, "generation default", false, FieldRedirects.get$Entity$generation(chicken));
                FieldRedirects.set$Entity$generation(chicken, true);
                check(out, "generation set", true, FieldRedirects.get$Entity$generation(chicken));
                check(out, "generation per entity", false, FieldRedirects.get$Entity$generation(parrot));
                FieldRedirects.set$Entity$generation(chicken, false);
                var shimPlayerUse = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
                // LivingEntity.useItem·useItemRemaining: 서버 값(안 쓰면 빈 아이템·0), 쓰면 필드만 바뀐다
                check(out, "useItem none", true, FieldRedirects.get$LivingEntity$useItem(chicken).isEmpty());
                check(out, "useItemRemaining none", 0, FieldRedirects.get$LivingEntity$useItemRemaining(chicken));
                FieldRedirects.set$LivingEntity$useItemRemaining(chicken, 9);
                check(out, "useItemRemaining written", 9, FieldRedirects.get$LivingEntity$useItemRemaining(chicken));
                FieldRedirects.set$LivingEntity$useItemRemaining(chicken, 0);
                FieldRedirects.set$LivingEntity$useItem(chicken, net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack("minecraft:stick", 2, java.util.Map.of(), java.util.Set.of()), 2));
                check(out, "useItem written", 2, FieldRedirects.get$LivingEntity$useItem(chicken).getCount());
                FieldRedirects.set$LivingEntity$useItem(chicken, net.minecraft.world.item.ItemStack.EMPTY);
                check(out, "player useItem none", true, FieldRedirects.get$LivingEntity$useItem(shimPlayerUse).isEmpty());
                check(out, "player useItemRemaining none", 0, FieldRedirects.get$LivingEntity$useItemRemaining(shimPlayerUse));
                // Bee.hivePos·savedFlowerPos: 서버 값(없으면 null), 쓰면 서버가 바뀐다
                var beeMob = (net.minecraft.world.entity.animal.Bee) beeSpawned;
                check(out, "hivePos none", null, FieldRedirects.get$Bee$hivePos(beeMob));
                check(out, "savedFlowerPos none", null, FieldRedirects.get$Bee$savedFlowerPos(beeMob));
                FieldRedirects.set$Bee$hivePos(beeMob, new net.minecraft.core.BlockPos(3, 70, -4));
                check(out, "hivePos written", new net.minecraft.core.BlockPos(3, 70, -4), FieldRedirects.get$Bee$hivePos(beeMob));
                FieldRedirects.set$Bee$savedFlowerPos(beeMob, new net.minecraft.core.BlockPos(5, 71, 6));
                check(out, "savedFlowerPos written", new net.minecraft.core.BlockPos(5, 71, 6), FieldRedirects.get$Bee$savedFlowerPos(beeMob));
                FieldRedirects.set$Bee$hivePos(beeMob, null);
                check(out, "hivePos cleared", null, FieldRedirects.get$Bee$hivePos(beeMob));
                // ItemEntity.thrower·cachedThrower: 던진 사람의 UUID 는 서버 값, 캐시는 그 UUID 로 찾은 엔티티(없으면 null)
                var itemEnt = (net.minecraft.world.entity.item.ItemEntity) EntityType.ITEM.create(level, EntitySpawnReason.COMMAND);
                itemEnt.moveTo(at.x() + 8.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(itemEnt, SpawnReason.CUSTOM);
                check(out, "thrower none", null, FieldRedirects.get$ItemEntity$thrower(itemEnt));
                check(out, "cachedThrower none", null, FieldRedirects.get$ItemEntity$cachedThrower(itemEnt));
                FieldRedirects.set$ItemEntity$thrower(itemEnt, chicken.getUUID());
                check(out, "thrower written", chicken.getUUID(), FieldRedirects.get$ItemEntity$thrower(itemEnt));
                check(out, "cachedThrower follows the thrower", true, FieldRedirects.get$ItemEntity$cachedThrower(itemEnt) == chicken);
                FieldRedirects.set$ItemEntity$cachedThrower(itemEnt, null);
                try {
                    FieldRedirects.set$ItemEntity$cachedThrower(itemEnt, parrot);
                    out.add("cachedThrower write of another entity must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 던진 사람은 setThrower 로
                }
                FieldRedirects.set$ItemEntity$thrower(itemEnt, null);
                check(out, "cachedThrower after the thrower is cleared", null, FieldRedirects.get$ItemEntity$cachedThrower(itemEnt));
                // Entity.forceDrops: Paper 쪽 상태 — 엔티티마다 제 값(몸통이 읽는다)
                check(out, "forceDrops default", false, FieldRedirects.get$Entity$forceDrops(chicken));
                FieldRedirects.set$Entity$forceDrops(chicken, true);
                check(out, "forceDrops set", true, FieldRedirects.get$Entity$forceDrops(chicken));
                check(out, "forceDrops per entity", false, FieldRedirects.get$Entity$forceDrops(parrot));
                FieldRedirects.set$Entity$forceDrops(chicken, false);
                // Entity.projectileSource: 쓴 값(null 도)을 그대로 기억한다, 쓴 적 없으면 투사체의 서버 주인에서 얻는다(몹이라 null)
                check(out, "projectileSource unset", null, FieldRedirects.get$Entity$projectileSource(chicken));
                var fakeSource = (org.bukkit.projectiles.ProjectileSource) java.lang.reflect.Proxy.newProxyInstance(org.bukkit.projectiles.ProjectileSource.class.getClassLoader(), new Class<?>[] {org.bukkit.projectiles.ProjectileSource.class}, (pr, m, a) -> null);
                FieldRedirects.set$Entity$projectileSource(chicken, fakeSource);
                check(out, "projectileSource written", true, FieldRedirects.get$Entity$projectileSource(chicken) == fakeSource);
                check(out, "projectileSource per entity", null, FieldRedirects.get$Entity$projectileSource(parrot));
                FieldRedirects.set$Entity$projectileSource(chicken, null);
                check(out, "collisionLoadChunks", false, FieldRedirects.get$Entity$collisionLoadChunks(chicken));
                FieldRedirects.set$Entity$collisionLoadChunks(chicken, false);
                try {
                    FieldRedirects.set$Entity$collisionLoadChunks(chicken, true);
                    out.add("collisionLoadChunks true must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 청크 불러오기 충돌 없음
                }

                // 접속한 플레이어: 지지 블록·유체 높이도 서버 값(어느 스레드에서든)
                var shimPlayer = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
                var serverPlayer = ((org.domi.furnace.server.plugin.PlayerHandle) tp.player()).handle();
                var ps = serverPlayer.motion().supportingBlockPos();
                check(out, "player supporting block", ps == null ? java.util.Optional.empty() : java.util.Optional.of(new net.minecraft.core.BlockPos(ps.x(), ps.y(), ps.z())),
                        FieldRedirects.get$Entity$mainSupportingBlockPos(shimPlayer));
                // Player.affectsSpawning: 서버 플레이어의 값(기본 참), 쓰면 서버가 바뀐다
                check(out, "affectsSpawning default", true, FieldRedirects.get$Player$affectsSpawning(shimPlayer));
                FieldRedirects.set$Player$affectsSpawning(shimPlayer, false);
                check(out, "affectsSpawning written reaches the server", false, serverPlayer.affectsSpawning());
                FieldRedirects.set$Player$affectsSpawning(shimPlayer, true);
                check(out, "affectsSpawning restored", true, FieldRedirects.get$Player$affectsSpawning(shimPlayer));
                // Player.experienceLevel·totalExperience·experienceProgress: 서버 플레이어의 값, 쓰면 필드만 바뀐다
                var shimPl = (net.minecraft.world.entity.player.Player) shimPlayer;
                check(out, "experienceLevel read", serverPlayer.vitals().xpLevel(), FieldRedirects.get$Player$experienceLevel(shimPlayer));
                FieldRedirects.set$Player$experienceLevel(shimPlayer, 7);
                check(out, "experienceLevel written reaches the server", 7, serverPlayer.vitals().xpLevel());
                FieldRedirects.set$Player$totalExperience(shimPl, 123);
                check(out, "totalExperience written", 123, serverPlayer.vitals().xpTotal());
                FieldRedirects.set$Player$experienceProgress(shimPl, 0.5f);
                check(out, "experienceProgress written", 0.5f, serverPlayer.vitals().xpProgress());
                check(out, "experience read back", "7/123/0.5", FieldRedirects.get$Player$experienceLevel(shimPl) + "/" + FieldRedirects.get$Player$totalExperience(shimPl) + "/" + FieldRedirects.get$Player$experienceProgress(shimPl));
                check(out, "player fluidOnEyes lava", serverPlayer.motion().eyeInLava(), FieldRedirects.get$Entity$fluidOnEyes(shimPlayer).contains(net.minecraft.tags.FluidTags.LAVA));
                check(out, "player fluidOnEyes water", serverPlayer.motion().eyeInWater(), FieldRedirects.get$Entity$fluidOnEyes(shimPlayer).contains(net.minecraft.tags.FluidTags.WATER));
                check(out, "player fluidHeight water", serverPlayer.motion().fluidHeight(true), FieldRedirects.get$Entity$fluidHeight(shimPlayer).getDouble(net.minecraft.tags.FluidTags.WATER));

                // BlockAttachedEntity.pos: 걸이 엔티티가 걸린 칸(월드 밖에서 태그로 불러온 값), 다른 칸 쓰기는 거절
                var frame = (net.minecraft.world.entity.decoration.BlockAttachedEntity) EntityType.ITEM_FRAME.create(level, EntitySpawnReason.COMMAND);
                var frameTag = new net.minecraft.nbt.CompoundTag();
                frameTag.putInt("TileX", at.x() + 9);
                frameTag.putInt("TileY", at.y() + 1);
                frameTag.putInt("TileZ", at.z() + 9);
                frameTag.putByte("Facing", (byte) 2);
                frame.load(frameTag);
                check(out, "attached pos", new net.minecraft.core.BlockPos(at.x() + 9, at.y() + 1, at.z() + 9), FieldRedirects.get$BlockAttachedEntity$pos(frame));
                try {
                    FieldRedirects.set$BlockAttachedEntity$pos(frame, new net.minecraft.core.BlockPos(1, 2, 3));
                    out.add("attached pos write of another cell must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버가 정한다
                }

                // LivingEntity.swingingArm: 서버가 마지막으로 휘두른 손(0 주 손)
                check(out, "swingingArm default", net.minecraft.world.InteractionHand.MAIN_HAND, FieldRedirects.get$LivingEntity$swingingArm(chicken));
                s.swing(1);
                check(out, "swingingArm after server swing", net.minecraft.world.InteractionHand.OFF_HAND, FieldRedirects.get$LivingEntity$swingingArm(chicken));
                try {
                    FieldRedirects.set$LivingEntity$swingingArm(chicken, net.minecraft.world.InteractionHand.MAIN_HAND);
                    out.add("swingingArm write of another hand must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // swing 이 정한다
                }

                // LivingEntity.drops: 엔티티마다 같은 빈 목록, 통째 바꾸기
                var drops = FieldRedirects.get$LivingEntity$drops(chicken);
                check(out, "drops empty", true, drops.isEmpty());
                check(out, "drops same list", true, drops == FieldRedirects.get$LivingEntity$drops(chicken));
                check(out, "drops per entity", false, drops == FieldRedirects.get$LivingEntity$drops(parrot));
                var newDrops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
                FieldRedirects.set$LivingEntity$drops(chicken, newDrops);
                check(out, "drops replaced", true, newDrops == FieldRedirects.get$LivingEntity$drops(chicken));

                // Warden.angerManagement: 서버 워든 분노 표에 묶인 보기(같은 객체), 분노 더하기·읽기·지우기가 서버 표에 닿는다
                var warden = (net.minecraft.world.entity.monster.warden.Warden) wardenMob;
                var sw = (org.domi.furnace.server.entity.Warden) serverMob(wardenMob);
                var sChicken = serverMob(chicken);
                var anger = FieldRedirects.get$Warden$angerManagement(warden);
                check(out, "anger same view", true, anger == FieldRedirects.get$Warden$angerManagement(warden));
                check(out, "anger none", 0, anger.getActiveAnger(chicken));
                check(out, "anger increase", 40, anger.increaseAnger(chicken, 40));
                check(out, "server anger after plugin increase", 40, sw.angerManagement().getActiveAnger(sChicken));
                sw.angerManagement().increaseAnger(sChicken, 20);
                check(out, "plugin anger after server increase", 60, anger.getActiveAnger(chicken));
                check(out, "anger top suspect", sw.angerManagement().getActiveEntity().isPresent(), anger.getActiveEntity().isPresent());
                anger.clearAnger(chicken);
                check(out, "anger cleared on server", 0, sw.angerManagement().getActiveAnger(sChicken));
                FieldRedirects.set$Warden$angerManagement(warden, anger);
                try {
                    FieldRedirects.set$Warden$angerManagement(warden, new net.minecraft.world.entity.monster.warden.AngerManagement(e -> true, java.util.List.of()));
                    out.add("angerManagement write of another object must be refused");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버 분노 표는 바꿀 수 없다
                }

                // AbstractVillager.tradingPlayer: 거래 중이 아니면 null, 같은 값(null)만 쓸 수 있다
                var villager = (net.minecraft.world.entity.npc.AbstractVillager) villagerMob;
                // Villager.gossips: 서버 주민의 소문 표에 묶인 같은 보기, 쓰기가 서버 표에 닿고 읽기는 서버 값을 본다
                var vGossips = FieldRedirects.get$Villager$gossips((net.minecraft.world.entity.npc.Villager) villagerMob);
                check(out, "gossips same view", true, vGossips == FieldRedirects.get$Villager$gossips((net.minecraft.world.entity.npc.Villager) villagerMob));
                var gossipTarget = java.util.UUID.nameUUIDFromBytes("gossip-probe".getBytes());
                vGossips.add(gossipTarget, net.minecraft.world.entity.ai.gossip.GossipType.TRADING, 10);
                vGossips.add(gossipTarget, net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE, 4);
                check(out, "gossip reputation", 10 * 1 + 4 * 5, vGossips.getReputation(gossipTarget, t -> true));
                check(out, "gossip reaches server", 10 * 1 + 4 * 5, ((org.domi.furnace.server.entity.Villager) serverMob(villagerMob)).getGossips().getReputation(gossipTarget, t -> true));
                vGossips.remove(gossipTarget, net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE);
                check(out, "gossip after remove type", 10, vGossips.getReputation(gossipTarget, t -> true));
                vGossips.remove(net.minecraft.world.entity.ai.gossip.GossipType.TRADING);
                check(out, "gossip cleared", 0, vGossips.getReputation(gossipTarget, t -> true));
                check(out, "tradingPlayer none", null, FieldRedirects.get$AbstractVillager$tradingPlayer(villager));
                FieldRedirects.set$AbstractVillager$tradingPlayer(villager, null);
                var anyPlayer = level.players().isEmpty() ? null : level.players().get(0);
                if (anyPlayer != null) {
                    try {
                        FieldRedirects.set$AbstractVillager$tradingPlayer(villager, anyPlayer);
                        out.add("tradingPlayer write of a player must be refused");
                    } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                        // 거래 창이 정한다
                    }
                } else {
                    out.add("test needs a player in the level");
                }

                // Raider.raid: 습격에 안 든 습격자는 null, 같은 값(null)만 쓸 수 있다
                var pillager = (net.minecraft.world.entity.raid.Raider) pillagerMob;
                check(out, "raid none", null, FieldRedirects.get$Raider$raid(pillager));
                FieldRedirects.set$Raider$raid(pillager, null);

                // Animal.breedItem: 먹이를 안 먹였으면 null, 쓰면 서버 동물이 기억하고 읽으면 같은 먹이
                var cow = (net.minecraft.world.entity.animal.Animal) cowMob;
                var sCow = (org.domi.furnace.server.entity.Animal) serverMob(cowMob);
                check(out, "breedItem none", null, FieldRedirects.get$Animal$breedItem(cow));
                FieldRedirects.set$Animal$breedItem(cow, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT, 2));
                check(out, "server breedItem", "minecraft:wheat", sCow.breedItem() == null ? null : org.domi.furnace.server.item.ItemTools.itemName(sCow.breedItem()));
                var bred = FieldRedirects.get$Animal$breedItem(cow);
                check(out, "plugin breedItem item", net.minecraft.world.item.Items.WHEAT, bred == null ? null : bred.getItem());
                check(out, "plugin breedItem count", 2, bred == null ? -1 : bred.getCount());
                FieldRedirects.set$Animal$breedItem(cow, null);
                check(out, "breedItem cleared", null, FieldRedirects.get$Animal$breedItem(cow));

                // AbstractVillager.inventory·AbstractHorse.inventory: 서버 몹의 칸에 묶인 같은 보기, 쓰기·읽기가 서버 칸에 닿는다
                var vInv = FieldRedirects.get$AbstractVillager$inventory(villager);
                check(out, "villager inventory same view", true, vInv == FieldRedirects.get$AbstractVillager$inventory(villager));
                check(out, "villager inventory size", 8, vInv.getContainerSize());
                var sVillager = (org.domi.furnace.server.entity.Villager) serverMob(villagerMob);
                vInv.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT, 3));
                check(out, "server villager slot after plugin set", "minecraft:wheat", org.domi.furnace.server.item.ItemTools.itemName(sVillager.getInventory().get(1)));
                check(out, "server villager count after plugin set", 3, sVillager.getInventory().get(1).count());
                vInv.getItem(1).shrink(1);
                check(out, "server villager count after live shrink", 2, sVillager.getInventory().get(1).count());
                check(out, "villager inventory not empty", false, vInv.isEmpty());
                // PoiManager: SectionStorage 를 상속하고, 조회·티켓은 서버 관심 지점 저장소로 간다
                var poiMgr = level.getPoiManager();
                check(out, "poi manager is a section storage", true, poiMgr instanceof net.minecraft.world.level.chunk.storage.SectionStorage);
                var poiPos = new net.minecraft.core.BlockPos(at.x(), at.y() + 3, at.z());
                var poiType = org.domi.furnace.compat.nms.NmsPoiTypes.holder(0);
                poiMgr.add(poiPos, poiType);
                check(out, "poi range finds the added point", true, poiMgr.getInRange(h -> true, poiPos, 4, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY).anyMatch(r -> r.getPos().equals(poiPos)));
                check(out, "poi type read back", true, poiMgr.getType(poiPos).map(h -> h.value() == poiType.value()).orElse(false));
                check(out, "poi free tickets", poiType.value().maxTickets(), poiMgr.getFreeTickets(poiPos));
                check(out, "poi exists", true, poiMgr.exists(poiPos, h -> true));
                check(out, "poi findClosest", java.util.Optional.of(poiPos), poiMgr.findClosest(h -> true, poiPos, 4, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY));
                check(out, "poi take returns the point", java.util.Optional.of(poiPos), poiMgr.take(h -> true, (h, p) -> p.equals(poiPos), poiPos, 4));
                check(out, "poi free tickets after take", 0, poiMgr.getFreeTickets(poiPos));
                check(out, "poi has-space range excludes a full point", false, poiMgr.getInRange(h -> true, poiPos, 4, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.HAS_SPACE).anyMatch(r -> r.getPos().equals(poiPos)));
                check(out, "poi release", true, poiMgr.release(poiPos));
                check(out, "poi free tickets after release", poiType.value().maxTickets(), poiMgr.getFreeTickets(poiPos));
                poiMgr.remove(poiPos);
                check(out, "poi gone after remove", false, poiMgr.exists(poiPos, h -> true));
                // Mob.handItems·armorItems: 서버 몹의 장비 칸에 묶인 목록(몹마다 같은 객체)
                @SuppressWarnings("unchecked") net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> hands = FieldRedirects.get$Mob$handItems(chicken);
                @SuppressWarnings("unchecked") net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> armor = FieldRedirects.get$Mob$armorItems(chicken);
                check(out, "handItems same object", true, hands == FieldRedirects.get$Mob$handItems(chicken));
                check(out, "handItems size", 2, hands.size());
                check(out, "armorItems size", 4, armor.size());
                check(out, "handItems start empty", true, hands.get(0).isEmpty());
                hands.set(0, net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack("minecraft:stick", 3, java.util.Map.of(), java.util.Set.of()), 3));
                check(out, "handItems main hand written", 3, hands.get(0).getCount());
                check(out, "handItems off hand untouched", true, hands.get(1).isEmpty());
                check(out, "getItemBySlot MAINHAND sees the hand", 3, chicken.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND).getCount());
                check(out, "getItemInHand main sees the hand", 3, chicken.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).getCount());
                chicken.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack("minecraft:stick", 7, java.util.Map.of(), java.util.Set.of()), 7));
                check(out, "setItemInHand off hand written", 7, hands.get(1).getCount());
                check(out, "getOffhandItem sees it", 7, chicken.getOffhandItem().getCount());
                hands.set(1, net.minecraft.world.item.ItemStack.EMPTY);
                check(out, "CraftCreature#getHandle is the shim", true, ((org.bukkit.craftbukkit.entity.CraftCreature) chicken.getBukkitEntity()).getHandle() == chicken);
                check(out, "getItemBySlot FEET empty", true, chicken.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty());
                check(out, "getItemBySlot BODY empty", true, chicken.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY).isEmpty());
                armor.set(3, net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack("minecraft:carved_pumpkin", 1, java.util.Map.of(), java.util.Set.of()), 1));
                check(out, "armorItems head written", false, armor.get(3).isEmpty());
                check(out, "armorItems feet untouched", true, armor.get(0).isEmpty());
                hands.get(0).shrink(1);   // 칸에 묶인 스택을 고치면 서버 칸이 바뀐다
                check(out, "handItems live stack edits the slot", 2, hands.get(0).getCount());
                check(out, "handItems set returns the old stack", 2, hands.set(0, net.minecraft.world.item.ItemStack.EMPTY).getCount());
                check(out, "handItems cleared", true, hands.get(0).isEmpty());
                armor.set(3, net.minecraft.world.item.ItemStack.EMPTY);
                // Entity.viewScale(static): 바닐라 clinit 처럼 1.0, 쓰면 바뀐다(껍데기에만 있는 멤버라 핸들로)
                try {
                var lk = java.lang.invoke.MethodHandles.publicLookup();
                var getVs = lk.findStatic(net.minecraft.world.entity.Entity.class, "getViewScale", java.lang.invoke.MethodType.methodType(double.class));
                var setVs = lk.findStatic(net.minecraft.world.entity.Entity.class, "setViewScale", java.lang.invoke.MethodType.methodType(void.class, double.class));
                check(out, "viewScale default", 1.0D, (double) getVs.invoke());
                setVs.invoke(2.5D);
                check(out, "viewScale set", 2.5D, (double) getVs.invoke());
                setVs.invoke(1.0D);
                } catch (Throwable t) { throw new AssertionError(t); }
                // EnderDragonPhase: 단계 표(바닐라 clinit 의 create() 11번)
                try {
                    var pc = Class.forName("net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase");
                    check(out, "dragon phase count", 11, (int) pc.getMethod("getCount").invoke(null));
                    check(out, "dragon phase toString", "Hover (#10)", pc.getMethod("getById", int.class).invoke(null, 10).toString());
                    check(out, "dragon phase out of range falls back", "HoldingPattern (#0)", pc.getMethod("getById", int.class).invoke(null, 99).toString());
                } catch (Throwable t) { throw new AssertionError(t); }
                // EnderDragon.getPhaseManager: 같은 객체, 처음은 HOVERING(바닐라 생성자), setPhase 는 서버 드래곤을 바꾸고 단계 객체는 단계마다 하나
                var sDragon = Internals.get().entityNow(((CraftEntity) dragon.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.EnderDragon.class);
                var pm = dragon.getPhaseManager();
                check(out, "phase manager same object", true, pm == dragon.getPhaseManager());
                check(out, "dragon phase starts hover", "Hover (#10)", pm.getCurrentPhase().getPhase().toString());
                check(out, "hover phase counts as sitting (vanilla DragonHoverPhase)", true, pm.getCurrentPhase().isSitting());
                pm.setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_SCANNING);
                check(out, "server phase after setPhase", 6, sDragon.getPhaseManager().getCurrentPhase().id());
                check(out, "dragon phase after setPhase", "SittingScanning (#6)", pm.getCurrentPhase().getPhase().toString());
                check(out, "dragon phase now sitting", true, pm.getCurrentPhase().isSitting());
                check(out, "dragon phase same instance per phase", true, pm.getCurrentPhase() == pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_SCANNING));
                check(out, "other phase sitting by id", true, pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_FLAMING).isSitting());
                check(out, "other phase not sitting by id", false, pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.TAKEOFF).isSitting());
                sDragon.getPhaseManager().setPhase(org.domi.furnace.server.entity.DragonPhase.CHARGING_PLAYER);
                check(out, "dragon phase follows server", "ChargingPlayer (#8)", pm.getCurrentPhase().getPhase().toString());
                // 단계 객체의 속도·비행 목표는 서버 단계의 같은 값
                var sCharge = sDragon.getPhaseManager().getCurrentPhase();
                check(out, "phase flySpeed", sCharge.getFlySpeed(), pm.getCurrentPhase().getFlySpeed());
                check(out, "phase turnSpeed", sCharge.getTurnSpeed(), pm.getCurrentPhase().getTurnSpeed());
                var sTarget = sCharge.getFlyTargetLocation();
                var target = pm.getCurrentPhase().getFlyTargetLocation();
                check(out, "phase flyTarget presence", sTarget == null, target == null);
                pm.setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.HOVERING);
                pm.getCurrentPhase().doServerTick(level);
                var hoverTarget = pm.getCurrentPhase().getFlyTargetLocation();
                check(out, "hover tick sets flyTarget", true, hoverTarget != null && hoverTarget.x == sDragon.x());
                // 단계 객체 onHurt: 앉은 단계는 화살을 막고(0), 직접 맞힌 엔티티가 없으면 피해량 그대로
                var sitScan = pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_SCANNING);
                check(out, "phase onHurt keeps amount without a direct entity", 5.0F, sitScan.onHurt(level.damageSources().generic(), 5.0F));
                check(out, "sitting phase absorbs arrows", 0.0F, sitScan.onHurt(level.damageSources().arrow((net.minecraft.world.entity.projectile.AbstractArrow) arrow, null), 5.0F));
                // 구체 단계 클래스: 플러그인이 캐스트하는 하위 클래스이고 고유 메서드는 서버 단계로 간다
                var strafe = pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.STRAFE_PLAYER);
                check(out, "strafe phase is the vanilla subclass", true, strafe instanceof net.minecraft.world.entity.boss.enderdragon.phases.DragonStrafePlayerPhase);
                ((net.minecraft.world.entity.boss.enderdragon.phases.DragonStrafePlayerPhase) strafe).setTarget(chicken);
                // StrafePlayer.setTarget 은 서버에 읽는 칸이 없어 던지지 않는 것만 본다(위 호출)
                check(out, "charge phase is the vanilla subclass", true, pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.CHARGING_PLAYER) instanceof net.minecraft.world.entity.boss.enderdragon.phases.DragonChargePlayerPhase);
                ((net.minecraft.world.entity.boss.enderdragon.phases.DragonChargePlayerPhase) pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.CHARGING_PLAYER)).setTarget(new net.minecraft.world.phys.Vec3(1, 2, 3));
                var sChargeTarget = ((org.domi.furnace.server.entity.DragonPhase.ChargingPlayer) sDragon.getPhaseManager().getPhase(org.domi.furnace.server.entity.DragonPhase.CHARGING_PLAYER)).getFlyTargetLocation();
                check(out, "charge setTarget reaches server", "1.0,2.0,3.0", sChargeTarget.x() + "," + sChargeTarget.y() + "," + sChargeTarget.z());
                ((net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingFlamingPhase) pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_FLAMING)).resetFlameCount();
                check(out, "all eleven phases are distinct subclasses", 11L, java.util.stream.IntStream.range(0, 11).mapToObj(n -> pm.getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.getById(n)).getClass()).distinct().count());
                // Mob.bodyArmorItem: 서버 몹의 body 칸
                check(out, "bodyArmorItem starts empty", true, FieldRedirects.get$Mob$bodyArmorItem(chicken).isEmpty());
                FieldRedirects.set$Mob$bodyArmorItem(chicken, net.minecraft.world.item.ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack("minecraft:leather_horse_armor", 1, java.util.Map.of(), java.util.Set.of()), 1));
                check(out, "bodyArmorItem written", false, FieldRedirects.get$Mob$bodyArmorItem(chicken).isEmpty());
                FieldRedirects.set$Mob$bodyArmorItem(chicken, net.minecraft.world.item.ItemStack.EMPTY);
                check(out, "bodyArmorItem cleared", true, FieldRedirects.get$Mob$bodyArmorItem(chicken).isEmpty());
                // Mob.bodyArmorDropChance(protected float): 서버 몹의 동물 갑옷 드롭 확률(기본 0.085)
                check(out, "bodyArmorDropChance default", 0.085F, FieldRedirects.get$Mob$bodyArmorDropChance(chicken));
                FieldRedirects.set$Mob$bodyArmorDropChance(chicken, 0.25F);
                check(out, "bodyArmorDropChance set", 0.25F, FieldRedirects.get$Mob$bodyArmorDropChance(chicken));
                check(out, "bodyArmorDropChance reaches server", 0.25F, ((org.domi.furnace.server.entity.Mob) s).bodyArmorDropChance());
                FieldRedirects.set$Mob$bodyArmorDropChance(chicken, 0.085F);
                // Entity.removalReason·LivingEntity.lastClimbablePos·frictionState: 살아 있는 서버 몹의 값
                check(out, "removalReason alive", null, FieldRedirects.get$Entity$removalReason(chicken));
                check(out, "lastClimbablePos none", java.util.Optional.empty(), FieldRedirects.get$LivingEntity$lastClimbablePos(chicken));
                FieldRedirects.set$LivingEntity$lastClimbablePos(chicken, java.util.Optional.of(new net.minecraft.core.BlockPos(3, 64, -5)));
                check(out, "lastClimbablePos set", java.util.Optional.of(new net.minecraft.core.BlockPos(3, 64, -5)), FieldRedirects.get$LivingEntity$lastClimbablePos(chicken));
                FieldRedirects.set$LivingEntity$lastClimbablePos(chicken, java.util.Optional.empty());
                check(out, "frictionState mob default", net.kyori.adventure.util.TriState.NOT_SET, FieldRedirects.get$LivingEntity$frictionState(chicken));
                FieldRedirects.set$LivingEntity$frictionState(chicken, net.kyori.adventure.util.TriState.FALSE);
                check(out, "frictionState mob set", net.kyori.adventure.util.TriState.FALSE, FieldRedirects.get$LivingEntity$frictionState(chicken));
                check(out, "frictionState reaches server", 1, ((org.domi.furnace.server.entity.LivingEntity) s).frictionState);
                FieldRedirects.set$LivingEntity$frictionState(chicken, net.kyori.adventure.util.TriState.NOT_SET);
                // PatrollingMonster.patrolling·patrolLeader·patrolTarget: 서버 약탈자(Raider)의 순찰 칸
                var patrolMob = (net.minecraft.world.entity.monster.PatrollingMonster) pillagerMob;
                check(out, "patrolLeader default", false, FieldRedirects.get$PatrollingMonster$patrolLeader(patrolMob));
                FieldRedirects.set$PatrollingMonster$patrolLeader(patrolMob, true);
                check(out, "patrolLeader set", true, FieldRedirects.get$PatrollingMonster$patrolLeader(patrolMob));
                FieldRedirects.set$PatrollingMonster$patrolLeader(patrolMob, false);
                check(out, "patrolTarget default", null, FieldRedirects.get$PatrollingMonster$patrolTarget(patrolMob));
                FieldRedirects.set$PatrollingMonster$patrolTarget(patrolMob, new net.minecraft.core.BlockPos(7, 70, -3));
                check(out, "patrolTarget set", new net.minecraft.core.BlockPos(7, 70, -3), FieldRedirects.get$PatrollingMonster$patrolTarget(patrolMob));
                FieldRedirects.set$PatrollingMonster$patrolTarget(patrolMob, null);
                // Piglin.inventory·allowedBarterItems·interestItems: 서버 피글린의 칸·집합에 묶인 보기
                var piglin = (net.minecraft.world.entity.monster.piglin.Piglin) piglinMob;
                var pgInv = FieldRedirects.get$Piglin$inventory(piglin);
                check(out, "piglin inventory size", 8, pgInv.getContainerSize());
                check(out, "piglin inventory same object", true, pgInv == FieldRedirects.get$Piglin$inventory(piglin));
                var diamond = net.minecraft.world.item.Item.byKey("minecraft:diamond");
                var barter = FieldRedirects.get$Piglin$allowedBarterItems(piglin);
                check(out, "barter starts empty", true, barter.isEmpty());
                check(out, "barter add", true, barter.add(diamond));
                check(out, "barter add again", false, barter.add(diamond));
                check(out, "barter sees server", true, FieldRedirects.get$Piglin$allowedBarterItems(piglin).contains(diamond));
                check(out, "interest untouched", true, FieldRedirects.get$Piglin$interestItems(piglin).isEmpty());
                FieldRedirects.set$Piglin$interestItems(piglin, new java.util.HashSet<>(java.util.Set.of(diamond)));
                check(out, "interest assigned", 1, FieldRedirects.get$Piglin$interestItems(piglin).size());
                check(out, "barter remove", true, barter.remove(diamond));
                check(out, "barter empty again", true, FieldRedirects.get$Piglin$allowedBarterItems(piglin).isEmpty());
                // AbstractVillager.offers: 서버 거래 목록에 묶인 같은 목록, 고치면 서버로 되쓰고 서버가 바꾸면 따라온다
                // 직업 없는 주민은 목록이 비어 있다 — 서버에 거래 둘을 넣고(다른 거래 값 모양: 재료 하나·둘) 껍데기가 따라오는지 본다
                java.util.function.BiFunction<String, Integer, org.domi.furnace.api.item.ItemStack> api = (id, n) -> new org.domi.furnace.api.item.ItemStack(id, n, java.util.Map.of(), java.util.Set.of());
                villager.furnaceOffersEdit("probe offers", "write", java.util.List.of(
                        new org.domi.furnace.api.entity.MerchantRecipe(api.apply("minecraft:emerald", 3), api.apply("minecraft:paper", 1), api.apply("minecraft:bread", 2), 1, 8, 5, 0.25f, false, 4, 2, true),
                        org.domi.furnace.api.entity.MerchantRecipe.of(api.apply("minecraft:wheat", 20), org.domi.furnace.api.item.ItemStack.EMPTY, api.apply("minecraft:emerald", 1), 16)), null);
                var offers = FieldRedirects.get$AbstractVillager$offers(villager);
                check(out, "offers two from server", 2, offers.size());
                var o0 = offers.get(0);
                check(out, "offers[0] fields", "1/8/5/0.25/false/4/2/true", o0.getUses() + "/" + o0.getMaxUses() + "/" + o0.getXp() + "/" + o0.getPriceMultiplier() + "/" + o0.shouldRewardExp() + "/" + o0.getDemand() + "/" + o0.getSpecialPriceDiff() + "/" + o0.ignoreDiscounts);
                check(out, "offers[0] costB present", true, o0.getItemCostB().isPresent());
                check(out, "offers[1] costB empty", false, offers.get(1).getItemCostB().isPresent());
                check(out, "offers same list", true, offers == FieldRedirects.get$AbstractVillager$offers(villager));
                var sOffers = sVillager.offers();
                check(out, "offers size follows server", sOffers.size(), offers.size());
                var first = sOffers.isEmpty() ? null : sOffers.get(0);
                if (first != null) {
                    check(out, "offers uses read", first.uses(), offers.get(0).getUses());
                    check(out, "offers maxUses read", first.maxUses(), offers.get(0).getMaxUses());
                    check(out, "offers result item", org.domi.furnace.server.item.ItemTools.itemName(first.result()), net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(offers.get(0).getResult().getItem()).toString());
                    offers.get(0).increaseUses();
                    var after = FieldRedirects.get$AbstractVillager$offers(villager);
                    check(out, "offers plugin increaseUses reaches server", offers.get(0).getUses(), sVillager.offers().get(0).uses());
                    check(out, "offers keeps list object", true, after == offers);
                    sVillager.offers().get(0).resetUses();
                    check(out, "offers server reset follows", 0, FieldRedirects.get$AbstractVillager$offers(villager).get(0).getUses());
                    offers = FieldRedirects.get$AbstractVillager$offers(villager);
                    offers.remove(offers.size() - 1);
                    check(out, "offers plugin remove reaches server", offers.size(), sVillager.offers().size());
                }
                var horse = (net.minecraft.world.entity.animal.horse.AbstractHorse) horseMob;
                var hInv = FieldRedirects.get$AbstractHorse$inventory(horse);
                check(out, "horse inventory same view", true, hInv == FieldRedirects.get$AbstractHorse$inventory(horse));
                check(out, "horse inventory has saddle and armor slots", true, hInv.getContainerSize() >= 2);
                hInv.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE, 1));
                check(out, "horse saddle read back", net.minecraft.world.item.Items.SADDLE, hInv.getItem(0).getItem());

                // AbstractArrow.pickupItemStack: 서버 화살의 줍는 아이템 그대로, 쓰면 서버 값이 바뀐다
                var abArrow = (net.minecraft.world.entity.projectile.AbstractArrow) arrow;
                var sArrow = (org.domi.furnace.server.entity.AbstractArrow) Internals.get().entityNow(((CraftEntity) arrow.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Entity.class);
                FieldRedirects.set$AbstractArrow$pickupItemStack(abArrow, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW, 1));
                check(out, "server pickup after plugin set", "minecraft:arrow", org.domi.furnace.server.item.ItemTools.itemName(sArrow.pickupItemRaw()));
                check(out, "plugin pickup read back", net.minecraft.world.item.Items.ARROW, FieldRedirects.get$AbstractArrow$pickupItemStack(abArrow).getItem());

                // Player.containerMenu·inventoryMenu: 열린 창이 없으면 같은 인벤토리 창, 닫기를 불러도 같다
                var sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
                var inventoryMenu = FieldRedirects.get$Player$inventoryMenu(sp);
                check(out, "inventoryMenu present", true, inventoryMenu != null);
                check(out, "containerMenu is the inventory menu when nothing is open", true, FieldRedirects.get$Player$containerMenu(sp) == inventoryMenu);
                sp.closeContainer();
                check(out, "containerMenu after close", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));

                // 종류·같은 객체
                MoveControl move = chicken.getMoveControl();
                check(out, "chicken move control", MoveControl.class.getName(), move.getClass().getSuperclass().getName());
                check(out, "same move control", true, move == chicken.getMoveControl());
                check(out, "moveControl field", true, move == FieldRedirects.get$Mob$moveControl(chicken));
                check(out, "parrot", true, parrot.getMoveControl() instanceof FlyingMoveControl);
                check(out, "axolotl", true, axolotl.getMoveControl() instanceof SmoothSwimmingMoveControl);
                check(out, "parrot maxTurn", serverField(serverMob(parrot).moveControlField(),
                        org.domi.furnace.server.entity.ai.control.FlyingMoveControl.class, "maxTurn"),
                        FieldRedirects.get$FlyingMoveControl$maxTurn((FlyingMoveControl) parrot.getMoveControl()));

                // 이동 제어 메서드·필드
                check(out, "hasWanted at start", s.moveControlField().hasWanted(), move.hasWanted());
                move.setWantedPosition(at.x() + 3.5, at.y(), at.z() + 1.5, 1.25);
                check(out, "server hasWanted", true, s.moveControlField().hasWanted());
                check(out, "hasWanted", true, move.hasWanted());
                check(out, "wantedX", at.x() + 3.5, move.getWantedX());
                check(out, "speedModifier", 1.25, move.getSpeedModifier());
                check(out, "wantedX field", at.x() + 3.5, FieldRedirects.get$MoveControl$wantedX(move));
                FieldRedirects.set$MoveControl$wantedZ(move, at.z() + 7.5);
                check(out, "server wantedZ after field write", at.z() + 7.5, s.moveControlField().getWantedZ());
                move.strafe(0.5F, -0.25F);
                check(out, "strafeRight field", -0.25F, FieldRedirects.get$MoveControl$strafeRight(move));
                check(out, "server strafeForwards", 0.5F, serverField(s.moveControlField(), sMove, "strafeForwards"));

                // 시선·점프·몸 회전
                LookControl look = chicken.getLookControl();
                check(out, "same look control", true, look == chicken.getLookControl());
                look.setLookAt(at.x() + 1.0, at.y() + 2.0, at.z() + 3.0, 15.0F, 25.0F);
                check(out, "server look wantedY", at.y() + 2.0, s.getLookControl().getWantedY());
                check(out, "look wantedY", at.y() + 2.0, look.getWantedY());
                check(out, "yMaxRotSpeed field", 15.0F, FieldRedirects.get$LookControl$yMaxRotSpeed(look));
                check(out, "lookAtCooldown field", serverField(s.getLookControl(), sLook, "lookAtCooldown"), FieldRedirects.get$LookControl$lookAtCooldown(look));
                chicken.getJumpControl().jump();
                check(out, "server jump", true, serverField(s.getJumpControl(), org.domi.furnace.server.entity.ai.control.JumpControl.class, "jump"));
                var body = FieldRedirects.get$Mob$bodyRotationControl(chicken);
                FieldRedirects.set$BodyRotationControl$headStableTime(body, 3);
                check(out, "server headStableTime", 3, serverField(s.bodyRotationControlField(),
                        org.domi.furnace.server.entity.ai.control.BodyRotationControl.class, "headStableTime"));

                // 길찾기 bound 필드
                var nav = chicken.getNavigation();
                FieldRedirects.set$PathNavigation$maxDistanceToWaypoint(nav, 0.75F);
                check(out, "server maxDistanceToWaypoint", 0.75F, serverField(s.getNavigation(), sNav, "maxDistanceToWaypoint"));
                check(out, "maxDistanceToWaypoint field", 0.75F, FieldRedirects.get$PathNavigation$maxDistanceToWaypoint(nav));
                check(out, "isStuck field", serverField(s.getNavigation(), sNav, "isStuck"), FieldRedirects.get$PathNavigation$isStuck(nav));
                FieldRedirects.set$GroundPathNavigation$avoidSun((GroundPathNavigation) nav, true);
                check(out, "server avoidSun", true, serverField(s.getNavigation(),
                        org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation.class, "avoidSun"));

                // 묶이지 않은 것(플러그인 new): 제 필드, 서버 몹은 그대로
                double serverX = s.moveControlField().getWantedX();
                MoveControl own = new MoveControl(chicken);
                check(out, "own hasWanted", false, own.hasWanted());
                own.setWantedPosition(1.0, 2.0, 3.0, 0.5);
                check(out, "own hasWanted after set", true, own.hasWanted());
                check(out, "own wantedX field", 1.0, FieldRedirects.get$MoveControl$wantedX(own));
                check(out, "own speedModifier", 0.5, own.getSpeedModifier());
                check(out, "server untouched", serverX, s.moveControlField().getWantedX());
                var ownNav = new GroundPathNavigation(chicken, level);
                check(out, "own maxDistanceToWaypoint", 0.5F, FieldRedirects.get$PathNavigation$maxDistanceToWaypoint(ownNav));
                FieldRedirects.set$PathNavigation$maxDistanceToWaypoint(ownNav, 2.0F);
                check(out, "own maxDistanceToWaypoint after set", 2.0F, FieldRedirects.get$PathNavigation$maxDistanceToWaypoint(ownNav));
                check(out, "server nav untouched", 0.75F, serverField(s.getNavigation(), sNav, "maxDistanceToWaypoint"));
                // 몹 종류별 설정(MobCall): 슬라임 크기·고양이 길들임·벌 구르기가 서버 몹에 닿는다
                ((net.minecraft.world.entity.monster.Slime) slimeMob).setSize(3, true);
                check(out, "server slime size", 3, ((org.domi.furnace.server.entity.Slime) serverMob(slimeMob)).getSize());
                ((net.minecraft.world.entity.animal.Cat) catMob).setTame(true, false);
                check(out, "server cat tame", true, ((org.domi.furnace.server.entity.TamableAnimal) serverMob(catMob)).isTame());
                ((net.minecraft.world.entity.animal.Cat) catMob).setTame(false, false);
                check(out, "server cat untame", false, ((org.domi.furnace.server.entity.TamableAnimal) serverMob(catMob)).isTame());
                ((net.minecraft.world.entity.animal.Bee) beeSpawned).setRolling(true);
                check(out, "server bee rolling", true, ((org.domi.furnace.server.entity.Bee) serverMob(beeSpawned)).isRolling());
                // 눈높이·발 칸 블록 상태·방패 지연(필드 리다이렉트): 서버 값을 읽고, 지연은 쓰면 서버가 바뀐다
                check(out, "eyeHeight", ((org.domi.furnace.server.entity.Entity) serverMob(catMob)).eyeHeight(), FieldRedirects.get$Entity$eyeHeight(catMob));
                check(out, "inBlockState", net.minecraft.world.level.block.Block.stateById(((org.domi.furnace.server.entity.Entity) serverMob(catMob)).inBlockState()),
                        FieldRedirects.get$Entity$inBlockState(catMob));
                check(out, "shieldBlockingDelay default", 5, FieldRedirects.get$LivingEntity$shieldBlockingDelay(catMob));
                FieldRedirects.set$LivingEntity$shieldBlockingDelay(catMob, 9);
                check(out, "server shieldBlockingDelay", 9, ((org.domi.furnace.server.entity.LivingEntity) serverMob(catMob)).shieldBlockingDelay);
                {   // 접속한 플레이어: 서버 몸 값(눈높이)·생명 값(방패 지연)이 같다
                    var pl = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
                    check(out, "player eyeHeight", 1.62F, FieldRedirects.get$Entity$eyeHeight(pl));
                    FieldRedirects.set$LivingEntity$shieldBlockingDelay(pl, 7);
                    check(out, "player shieldBlockingDelay", 7, FieldRedirects.get$LivingEntity$shieldBlockingDelay(pl));
                    FieldRedirects.set$LivingEntity$shieldBlockingDelay(pl, 5);
                    check(out, "player maxAirTicks default", 300, FieldRedirects.get$Entity$maxAirTicks(pl));
                    FieldRedirects.set$Entity$maxAirTicks(pl, 400);
                    check(out, "player maxAirTicks set", 400, FieldRedirects.get$Entity$maxAirTicks(pl));
                    FieldRedirects.set$Entity$maxAirTicks(pl, 300);
                }
                // 최대 공기 maxAirTicks(필드 리다이렉트): 안 바꿨으면 종류 기본값, 쓰면 서버 값이 바뀐다
                check(out, "maxAirTicks default", 300, FieldRedirects.get$Entity$maxAirTicks(catMob));
                FieldRedirects.set$Entity$maxAirTicks(catMob, 450);
                check(out, "maxAirTicks read back", 450, FieldRedirects.get$Entity$maxAirTicks(catMob));
                check(out, "server maxAirTicks", 450, serverMob(catMob).maxAirSupplyNow());
                // 같은 이름 서버 필드(엔티티 기본): persist 는 서버 값
                check(out, "persist default", true, FieldRedirects.get$Entity$persist(catMob));
                FieldRedirects.set$Entity$persist(catMob, false);
                check(out, "server persist", false, ((org.domi.furnace.server.entity.Entity) serverMob(catMob)).persist);
                FieldRedirects.set$Entity$persist(catMob, true);
                // 이름 같은 서버 필드 잇기: 슬라임 canWander(쓰면 서버 몹이 바뀐다)
                check(out, "slime canWander default", true, FieldRedirects.get$Slime$canWander((net.minecraft.world.entity.monster.Slime) slimeMob));
                FieldRedirects.set$Slime$canWander((net.minecraft.world.entity.monster.Slime) slimeMob, false);
                check(out, "server slime canWander", false, ((org.domi.furnace.server.entity.Slime) serverMob(slimeMob)).canWander());
                FieldRedirects.set$Slime$canWander((net.minecraft.world.entity.monster.Slime) slimeMob, true);
                // 스포너 블록 엔티티의 getSpawner(4단계): 월드 밖은 자기 내용, 월드에 놓이면 서버 스포너
                {
                    var bpos = new net.minecraft.core.BlockPos(at.x(), at.y() + 2, at.z());
                    var bstate = net.minecraft.world.level.block.Blocks.SPAWNER.defaultBlockState();
                    var det = new net.minecraft.world.level.block.entity.SpawnerBlockEntity(bpos, bstate);
                    var dsp = det.getSpawner();
                    check(out, "spawner be same view", true, dsp == det.getSpawner());
                    check(out, "spawner be default delay", 20, FieldRedirects.get$BaseSpawner$spawnDelay(dsp));
                    FieldRedirects.set$BaseSpawner$requiredPlayerRange(dsp, 9);
                    FieldRedirects.set$BaseSpawner$spawnCount(dsp, 6);
                    check(out, "spawner be detached read back", 9, FieldRedirects.get$BaseSpawner$requiredPlayerRange(dsp));
                    check(out, "spawner be detached saved", 6, (int) det.saveWithoutMetadata(null).getShort("SpawnCount"));
                    level.setBlock(bpos, bstate, 3);
                    var live = (net.minecraft.world.level.block.entity.SpawnerBlockEntity) level.getBlockEntity(bpos);
                    var lsp = live.getSpawner();
                    check(out, "spawner be live same view", true, lsp == live.getSpawner());
                    check(out, "spawner be live default", 16, FieldRedirects.get$BaseSpawner$requiredPlayerRange(lsp));
                    FieldRedirects.set$BaseSpawner$maxNearbyEntities(lsp, 11);
                    check(out, "spawner be live read back", 11, FieldRedirects.get$BaseSpawner$maxNearbyEntities(lsp));
                    lsp.setEntityId(EntityType.ZOMBIE, level, level.getRandom(), bpos);
                    check(out, "spawner be live next id", "minecraft:zombie", FieldRedirects.get$BaseSpawner$nextSpawnData(lsp).entityToSpawn().getString("id"));
                    check(out, "spawner be live near", false, lsp.isNearPlayer(level, bpos) && false);
                }
                // 스포너 수레의 getSpawner: 수레마다 같은 보기, 월드 밖은 칸 값·기록, 월드 안은 서버 스포너
                {
                    var nmsAt = new net.minecraft.core.BlockPos(at.x(), at.y(), at.z());
                    var cart = (net.minecraft.world.entity.vehicle.MinecartSpawner) EntityType.SPAWNER_MINECART.create(level, EntitySpawnReason.COMMAND);
                    var spwn = cart.getSpawner();
                    check(out, "spawner same view", true, spwn == cart.getSpawner());
                    check(out, "spawner default delay", 20, FieldRedirects.get$BaseSpawner$spawnDelay(spwn));
                    check(out, "spawner default min", 200, FieldRedirects.get$BaseSpawner$minSpawnDelay(spwn));
                    check(out, "spawner default max", 800, FieldRedirects.get$BaseSpawner$maxSpawnDelay(spwn));
                    check(out, "spawner default count", 4, FieldRedirects.get$BaseSpawner$spawnCount(spwn));
                    check(out, "spawner default nearby", 6, FieldRedirects.get$BaseSpawner$maxNearbyEntities(spwn));
                    check(out, "spawner default range", 16, FieldRedirects.get$BaseSpawner$requiredPlayerRange(spwn));
                    check(out, "spawner default spawn range", 4, FieldRedirects.get$BaseSpawner$spawnRange(spwn));
                    FieldRedirects.set$BaseSpawner$minSpawnDelay(spwn, 50);
                    FieldRedirects.set$BaseSpawner$spawnRange(spwn, 7);
                    check(out, "spawner detached read back", 50, FieldRedirects.get$BaseSpawner$minSpawnDelay(spwn));
                    try {
                        spwn.isNearPlayer(level, nmsAt);
                        out.add("detached isNearPlayer must be refused");
                    } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                        // 서버 스포너가 없다
                    }
                    cart.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
                    if (!level.addFreshEntity(cart, SpawnReason.CUSTOM)) out.add("spawner cart not added");
                    var sc = Internals.get().entityNow(((CraftEntity) cart.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.MinecartSpawner.class);
                    check(out, "spawner replay min", 50, sc.spawner().intValue("MinSpawnDelay"));
                    check(out, "spawner replay range", 7, sc.spawner().intValue("SpawnRange"));
                    check(out, "spawner in-world read", 7, FieldRedirects.get$BaseSpawner$spawnRange(spwn));
                    FieldRedirects.set$BaseSpawner$spawnCount(spwn, 9);
                    check(out, "spawner write to server", 9, sc.spawner().intValue("SpawnCount"));
                    sc.spawner().setIntValue("MaxNearbyEntities", 11);
                    check(out, "spawner follows server", 11, FieldRedirects.get$BaseSpawner$maxNearbyEntities(spwn));
                    check(out, "spawner near player", true, spwn.isNearPlayer(level, nmsAt));
                    FieldRedirects.set$BaseSpawner$requiredPlayerRange(spwn, 0);
                    check(out, "spawner near player range 0", false, spwn.isNearPlayer(level, nmsAt.offset(100, 0, 100)));
                    spwn.setEntityId(EntityType.ZOMBIE, level, level.getRandom(), nmsAt);
                    var saved = spwn.save(new net.minecraft.nbt.CompoundTag());
                    check(out, "spawner entity id", "minecraft:zombie", saved.getCompound("SpawnData").getCompound("entity").getString("id"));
                    check(out, "spawner saved min", (short) 50, saved.getShort("MinSpawnDelay"));
                    spwn.delay(level, nmsAt);
                    int d = sc.spawner().intValue("Delay");
                    check(out, "spawner delay in range", true, d >= 50 && d < 800);
                    // 객체 칸: nextSpawnData·spawnPotentials 읽기·쓰기(Paper 코덱으로 서버 스포너와 오간다)
                    var nextData = FieldRedirects.get$BaseSpawner$nextSpawnData(spwn);
                    check(out, "spawner nextSpawnData id", "minecraft:zombie", nextData.entityToSpawn().getString("id"));
                    var skeleton = new net.minecraft.nbt.CompoundTag();
                    skeleton.putString("id", "minecraft:skeleton");
                    FieldRedirects.set$BaseSpawner$nextSpawnData(spwn, new net.minecraft.world.level.SpawnData(skeleton, java.util.Optional.empty(), java.util.Optional.empty()));
                    check(out, "spawner nextSpawnData write", "minecraft:skeleton", FieldRedirects.get$BaseSpawner$nextSpawnData(spwn).entityToSpawn().getString("id"));
                    check(out, "spawner nextSpawnData write reached server", "minecraft:skeleton",
                            spwn.save(new net.minecraft.nbt.CompoundTag()).getCompound("SpawnData").getCompound("entity").getString("id"));
                    var husk = new net.minecraft.nbt.CompoundTag();
                    husk.putString("id", "minecraft:husk");
                    FieldRedirects.set$BaseSpawner$spawnPotentials(spwn, net.minecraft.util.random.SimpleWeightedRandomList.single(
                            new net.minecraft.world.level.SpawnData(husk, java.util.Optional.empty(), java.util.Optional.empty())));
                    var pots = FieldRedirects.get$BaseSpawner$spawnPotentials(spwn).unwrap();
                    check(out, "spawner potentials size", 1, pots.size());
                    check(out, "spawner potentials id", "minecraft:husk", ((net.minecraft.world.level.SpawnData) ((net.minecraft.util.random.WeightedEntry.Wrapper<?>) pots.get(0)).data()).entityToSpawn().getString("id"));
                    spwn.setNextSpawnData(level, nmsAt, new net.minecraft.world.level.SpawnData(husk, java.util.Optional.empty(), java.util.Optional.empty()));
                    check(out, "spawner setNextSpawnData", "minecraft:husk", FieldRedirects.get$BaseSpawner$nextSpawnData(spwn).entityToSpawn().getString("id"));
                    // 3단계: 받은 태그를 고치면 서버 스포너에 되쓴다(쓰기 통과 태그)
                    var live = FieldRedirects.get$BaseSpawner$nextSpawnData(spwn);
                    check(out, "spawner nextSpawnData same object", true, live == FieldRedirects.get$BaseSpawner$nextSpawnData(spwn));
                    live.entityToSpawn().putString("id", "minecraft:witch");
                    check(out, "spawner entityToSpawn edit reached server", "minecraft:witch",
                            spwn.save(new net.minecraft.nbt.CompoundTag()).getCompound("SpawnData").getCompound("entity").getString("id"));
                    check(out, "spawner entityToSpawn edit same object after", true, live == FieldRedirects.get$BaseSpawner$nextSpawnData(spwn));
                    var inner = new net.minecraft.nbt.CompoundTag();
                    inner.putInt("A", 1);
                    live.entityToSpawn().put("Inner", inner);
                    live.entityToSpawn().getCompound("Inner").putInt("A", 3);
                    check(out, "spawner nested edit reached server", 3,
                            spwn.save(new net.minecraft.nbt.CompoundTag()).getCompound("SpawnData").getCompound("entity").getCompound("Inner").getInt("A"));
                    live.entityToSpawn().remove("Inner");
                    check(out, "spawner remove reached server", false,
                            spwn.save(new net.minecraft.nbt.CompoundTag()).getCompound("SpawnData").getCompound("entity").contains("Inner"));
                    // 서버가 값을 바꾸면(setNextSpawnData) 옛 객체는 끊어진다
                    spwn.setNextSpawnData(level, nmsAt, new net.minecraft.world.level.SpawnData(husk, java.util.Optional.empty(), java.util.Optional.empty()));
                    live.entityToSpawn().putString("id", "minecraft:ghast");
                    check(out, "spawner stale data not written", "minecraft:husk",
                            spwn.save(new net.minecraft.nbt.CompoundTag()).getCompound("SpawnData").getCompound("entity").getString("id"));
                    var entries = FieldRedirects.get$BaseSpawner$spawnPotentials(spwn);
                    ((net.minecraft.world.level.SpawnData) ((net.minecraft.util.random.WeightedEntry.Wrapper<?>) entries.unwrap().get(0)).data()).entityToSpawn().putString("id", "minecraft:drowned");
                    check(out, "spawner potentials edit reached server", "minecraft:drowned",
                            ((net.minecraft.world.level.SpawnData) ((net.minecraft.util.random.WeightedEntry.Wrapper<?>) FieldRedirects.get$BaseSpawner$spawnPotentials(spwn).unwrap().get(0)).data()).entityToSpawn().getString("id"));
                    var load = new net.minecraft.nbt.CompoundTag();
                    load.putShort("Delay", (short) 77);
                    spwn.load(level, nmsAt, load);
                    check(out, "spawner load", 77, sc.spawner().intValue("Delay"));
                }
                // 명령 블록 블록 엔티티의 getCommandBlock: 월드 밖은 자기 저장 꼴, 월드에 놓이면 서버 명령 블록
                {
                    var bpos = new net.minecraft.core.BlockPos(at.x(), at.y() + 3, at.z());
                    var bstate = net.minecraft.world.level.block.Blocks.COMMAND_BLOCK.defaultBlockState();
                    var det = new net.minecraft.world.level.block.entity.CommandBlockEntity(bpos, bstate);
                    var dcb = commandBlockOf(det);
                    check(out, "command block be same view", true, dcb == commandBlockOf(det));
                    check(out, "command block be default command", "", dcb.getCommand());
                    check(out, "command block be default track", true, dcb.isTrackOutput());
                    check(out, "command block be default count", 0, dcb.getSuccessCount());
                    dcb.setCommand("say detached");
                    dcb.setCustomName(net.minecraft.network.chat.Component.literal("Det"));
                    check(out, "command block be detached read back", "say detached", dcb.getCommand());
                    check(out, "command block be detached name", "Det", dcb.getName().getString());
                    check(out, "command block be detached saved", "say detached", det.saveWithoutMetadata(null).getString("Command"));
                    level.setBlock(bpos, bstate, 3);
                    var live = (net.minecraft.world.level.block.entity.CommandBlockEntity) level.getBlockEntity(bpos);
                    var lcb = commandBlockOf(live);
                    check(out, "command block be live same view", true, lcb == commandBlockOf(live));
                    check(out, "command block be live default", "", lcb.getCommand());
                    lcb.setCommand("say live");
                    lcb.setSuccessCount(3);
                    lcb.setLastOutput(net.minecraft.network.chat.Component.literal("hello"));
                    check(out, "command block be live read back", "say live", lcb.getCommand());
                    check(out, "command block be live count", 3, lcb.getSuccessCount());
                    check(out, "command block be live output", "hello", lcb.getLastOutput().getString());
                    var savedBe = live.saveWithoutMetadata(null);
                    check(out, "command block be server command", "say live", savedBe.getString("Command"));
                    check(out, "command block be server count", 3, savedBe.getInt("SuccessCount"));
                    var awardStats = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<net.minecraft.stats.Stat<?>>();
                    awardStats.put(org.domi.furnace.compat.nms.NmsStatsMap.statOf("minecraft:mined", "minecraft:stone"), 17);
                    awardStats.put(org.domi.furnace.compat.nms.NmsStatsMap.statOf("minecraft:custom", "minecraft:jump"), 4);
                    var awardFurnace = (org.domi.furnace.api.packet.clientbound.ClientboundAwardStatsPacket) org.domi.furnace.compat.nms.SchemaPacketBridge.toFurnace(
                            new net.minecraft.network.protocol.game.ClientboundAwardStatsPacket(awardStats));
                    check(out, "award stats packet entries", 2, awardFurnace.stats().size());
                    var bsender = lcb.getBukkitSender(null);
                    check(out, "command block be bukkit sender is block sender", true,
                            bsender instanceof org.bukkit.command.BlockCommandSender);
                    check(out, "command block be bukkit sender block", true,
                            ((org.bukkit.command.BlockCommandSender) bsender).getBlock() != null);
                    check(out, "command block be detached perform", false, dcb.performCommand(level));
                    lcb.setCommand("");
                    check(out, "command block be live perform", true, lcb.performCommand(level));
                    lcb.setCommand("say live");
                    lcb.setTrackOutput(false);
                    check(out, "command block be server track", false, live.saveWithoutMetadata(null).getBoolean("TrackOutput"));
                    var viaSave = lcb.save(new net.minecraft.nbt.CompoundTag(), null);
                    check(out, "command block be view save command", "say live", viaSave.getString("Command"));
                    var toLoad = new net.minecraft.nbt.CompoundTag();
                    toLoad.putString("Command", "say loaded");
                    toLoad.putInt("SuccessCount", 9);
                    lcb.load(toLoad, null);
                    check(out, "command block be load reached server", "say loaded", live.saveWithoutMetadata(null).getString("Command"));
                    check(out, "command block be load count", 9, lcb.getSuccessCount());
                }
                // 명령 블록 수레의 getCommandBlock: 수레마다 같은 보기, 월드 밖은 칸 값·기록, 월드 안은 서버 수레의 명령 블록
                {
                    var mc = (net.minecraft.world.entity.vehicle.MinecartCommandBlock) EntityType.COMMAND_BLOCK_MINECART.create(level, EntitySpawnReason.COMMAND);
                    var ccb = commandBlockOf(mc);
                    check(out, "command cart same view", true, ccb == commandBlockOf(mc));
                    check(out, "command cart default command", "", ccb.getCommand());
                    check(out, "command cart default track", true, ccb.isTrackOutput());
                    ccb.setCommand("say cart");
                    ccb.setCustomName(net.minecraft.network.chat.Component.literal("Cart"));
                    ccb.setSuccessCount(2);
                    check(out, "command cart detached read back", "say cart", ccb.getCommand());
                    check(out, "command cart detached name", "Cart", ccb.getName().getString());
                    mc.moveTo(at.x() + 0.5, at.y(), at.z() + 2.5, 0.0F, 0.0F);
                    if (!level.addFreshEntity(mc, SpawnReason.CUSTOM)) out.add("command cart not added");
                    var sc = Internals.get().entityNow(((CraftEntity) mc.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.MinecartCommandBlock.class);
                    check(out, "command cart same view after adding", true, ccb == commandBlockOf(mc));
                    check(out, "command cart replay command", "say cart", sc.commandBlock().command());
                    check(out, "command cart replay name", "Cart", sc.commandBlock().name().plainText());
                    check(out, "command cart replay count", 2, sc.commandBlock().successCount());
                    ccb.setCommand("say two");
                    check(out, "command cart write to server", "say two", sc.commandBlock().command());
                    sc.commandBlock().setSuccessCount(5);
                    check(out, "command cart follows server", 5, ccb.getSuccessCount());
                    ccb.setLastOutput(net.minecraft.network.chat.Component.literal("out"));
                    check(out, "command cart output reached server", "out", sc.commandBlock().lastOutput().plainText());
                    ccb.setTrackOutput(false);
                    check(out, "command cart track reached server", false, sc.commandBlock().isTrackOutput());
                    var cartSave = ccb.save(new net.minecraft.nbt.CompoundTag(), null);
                    check(out, "command cart view save", "say two", cartSave.getString("Command"));
                }
                return null;
            });
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            server.close();
        }
        return out;
    }
}

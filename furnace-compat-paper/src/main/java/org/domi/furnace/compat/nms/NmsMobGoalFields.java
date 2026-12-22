package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Witch;

/**
 * 필드 리다이렉트 대상: 몹이 필드로 쥐는 제 안쪽 목표와 {@code Phantom.attackPhase}(2026-12-22, 설계 docs/compat/mob-own-goals-2026-12-22.md).
 * 형이 공개가 아닌 필드는 여기서 {@code Object} 로 주고받는다(생성기 색인 {@code object-value} — 읽는 쪽이 필드의 형으로 좁힌다). 목표는 서버가 그 몹에
 * 쥐여 준 목표의 보기이고, 다른 클래스의 목표를 넣으면 서버가 거절한다.
 */
public final class NmsMobGoalFields {

    private NmsMobGoalFields() {}

    private static Object goal(Mob self, String key) { return NmsEntityFields.namedGoal(self, key, Goal.class); }

    private static void set(Mob self, String key, Object value) { NmsEntityFields.setNamedGoal(self, key, (Goal) value); }

    // ---- 벌

    public static Object beePollinateGoal(Bee self) { return goal(self, "Bee#beePollinateGoal"); }

    public static void beePollinateGoal(Bee self, Object v) { set(self, "Bee#beePollinateGoal", v); }

    public static Bee.BeeGoToHiveGoal beeGoToHiveGoal(Bee self) { return NmsEntityFields.namedGoal(self, "Bee#goToHiveGoal", Bee.BeeGoToHiveGoal.class); }

    public static void beeGoToHiveGoal(Bee self, Bee.BeeGoToHiveGoal v) { set(self, "Bee#goToHiveGoal", v); }

    public static Bee.BeeGoToKnownFlowerGoal beeGoToKnownFlowerGoal(Bee self) {
        return NmsEntityFields.namedGoal(self, "Bee#goToKnownFlowerGoal", Bee.BeeGoToKnownFlowerGoal.class);
    }

    public static void beeGoToKnownFlowerGoal(Bee self, Bee.BeeGoToKnownFlowerGoal v) { set(self, "Bee#goToKnownFlowerGoal", v); }

    // ---- 판다·오실롯·고양이·좀벌레

    public static Object pandaLookAtPlayerGoal(Panda self) { return goal(self, "Panda#lookAtPlayerGoal"); }

    public static void pandaLookAtPlayerGoal(Panda self, Object v) { set(self, "Panda#lookAtPlayerGoal", v); }

    public static Object ocelotTemptGoal(Ocelot self) { return goal(self, "Ocelot#temptGoal"); }

    public static void ocelotTemptGoal(Ocelot self, Object v) { set(self, "Ocelot#temptGoal", v); }

    public static Object ocelotAvoidPlayersGoal(Ocelot self) { return goal(self, "Ocelot#ocelotAvoidPlayersGoal"); }

    public static void ocelotAvoidPlayersGoal(Ocelot self, Object v) { set(self, "Ocelot#ocelotAvoidPlayersGoal", v); }

    public static Object catAvoidPlayersGoal(Cat self) { return goal(self, "Cat#avoidPlayersGoal"); }

    public static void catAvoidPlayersGoal(Cat self, Object v) { set(self, "Cat#avoidPlayersGoal", v); }

    public static Object silverfishFriendsGoal(Silverfish self) { return goal(self, "Silverfish#friendsGoal"); }

    public static void silverfishFriendsGoal(Silverfish self, Object v) { set(self, "Silverfish#friendsGoal", v); }

    // ---- 가디언·마녀

    public static Guardian.GuardianAttackGoal guardianAttackGoal(Guardian self) {
        return NmsEntityFields.namedGoal(self, "Guardian#guardianAttackGoal", Guardian.GuardianAttackGoal.class);
    }

    public static void guardianAttackGoal(Guardian self, Guardian.GuardianAttackGoal v) { set(self, "Guardian#guardianAttackGoal", v); }

    @SuppressWarnings("rawtypes")
    public static net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal witchHealRaidersGoal(Witch self) {
        return NmsEntityFields.namedGoal(self, "Witch#healRaidersGoal", net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal.class);
    }

    @SuppressWarnings("rawtypes")
    public static void witchHealRaidersGoal(Witch self, net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal v) { set(self, "Witch#healRaidersGoal", v); }

    @SuppressWarnings("rawtypes")
    public static net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal witchAttackPlayersGoal(Witch self) {
        return NmsEntityFields.namedGoal(self, "Witch#attackPlayersGoal", net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal.class);
    }

    @SuppressWarnings("rawtypes")
    public static void witchAttackPlayersGoal(Witch self, net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal v) { set(self, "Witch#attackPlayersGoal", v); }

    // ---- 팬텀

    private static final class Phase {
        @SuppressWarnings({"unchecked", "rawtypes"})
        static final Class<Enum> TYPE = (Class) phaseType();

        private static Class<?> phaseType() {
            try {
                return Class.forName("net.minecraft.world.entity.monster.Phantom$AttackPhase", true, Phantom.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** {@code attackPhase}: 서버 팬텀의 공격 단계(CIRCLE·SWOOP — 이름으로 오간다). */
    @SuppressWarnings("unchecked")
    public static Object phantomAttackPhase(Phantom self) { return NmsEntityFields.namedEnum(self, "Phantom#attackPhase", Phase.TYPE); }

    public static void phantomAttackPhase(Phantom self, Object v) { NmsEntityFields.setNamedEnum(self, "Phantom#attackPhase", (Enum<?>) v); }

    // ---- 환술사

    /** {@code Illusioner.clientSideIllusionOffsets} 의 처음 값(생성자가 채우는 2×4 의 원점). */
    public static net.minecraft.world.phys.Vec3[][] illusionOffsets() {
        net.minecraft.world.phys.Vec3[][] v = new net.minecraft.world.phys.Vec3[2][4];
        for (net.minecraft.world.phys.Vec3[] row : v) java.util.Arrays.fill(row, net.minecraft.world.phys.Vec3.ZERO);
        return v;
    }
}

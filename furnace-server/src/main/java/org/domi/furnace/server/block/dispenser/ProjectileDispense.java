// 바닐라 AbstractProjectileDispenseBehavior(와 폭죽·화염구의 따로 만든 동작): 발사구(가운데 + 0.7 방향)에서 투사체를 만들어
// shoot(방향 + 위 0.1, 힘 1.1, 흩어짐 6.0)으로 쏜다. 소리는 동작의 이벤트(기본 1002).
package org.domi.furnace.server.block.dispenser;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.entity.AbstractArrow;
import org.domi.furnace.server.entity.Arrow;
import org.domi.furnace.server.entity.FireworkRocketEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Projectile;
import org.domi.furnace.server.entity.SmallFireball;
import org.domi.furnace.server.entity.Snowball;
import org.domi.furnace.server.entity.SpectralArrow;
import org.domi.furnace.server.entity.ThrowableProjectile;
import org.domi.furnace.server.entity.ThrownEgg;
import org.domi.furnace.server.entity.ThrownExperienceBottle;
import org.domi.furnace.server.entity.ThrownPotion;

@VanillaPort("net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior")
final class ProjectileDispense extends DefaultDispenseItemBehavior {

    /** getProjectile(level, position, stack). */
    interface Factory { Projectile create(ChunkLevel level, double x, double y, double z, ItemStack stack, int dir); }

    /** 투사체를 만드는 자리. */
    interface Position { double[] at(BlockSource s); }

    private static final Position DEFAULT_POS = s -> s.dispensePosition(0.7, 0.0, 0.0, 0.0);

    /** shoot 의 y 방향에 더하는 값(바닐라는 float 더하기). */
    private static final float LIFT = 0.1F;

    private final Factory factory;
    private final Position position;
    private final float uncertainty, power, lift;
    private final int event;
    private final boolean shoots;

    ProjectileDispense(Factory f) { this(f, 6.0F, 1.1F); }

    ProjectileDispense(Factory f, float uncertainty, float power) { this(f, DEFAULT_POS, uncertainty, power, LIFT, 1002, true); }

    private ProjectileDispense(Factory f, Position position, float uncertainty, float power, float lift, int event, boolean shoots) {
        this.factory = f;
        this.position = position;
        this.uncertainty = uncertainty;
        this.power = power;
        this.lift = lift;
        this.event = event;
        this.shoots = shoots;
    }

    @Override
    protected ItemStack execute(BlockSource s, ItemStack stack) {
        if (!(s.level() instanceof ChunkLevel cl)) return stack;
        int dir = s.facing();
        double[] p = position.at(s);
        var ev = DispenseEvents.fire(s, stack, this, Dir.DX[dir], shotY(dir), Dir.DZ[dir], true);   // Paper: 투사체를 만들기 전에 이벤트
        if (ev.ret() != null) return ev.ret();
        Projectile proj = factory.create(cl, p[0], p[1], p[2], ev.item(), dir);
        if (shoots) proj.shoot(ev.vx(), ev.vy(), ev.vz(), power, uncertainty);   // shoot(…, power, uncertainty)
        proj.setDispenserSource(s.pos());   // Paper: 쏜 쪽 = 발사기 블록
        cl.addFreshEntity(proj);
        return stack.withCount(stack.count() - 1);
    }

    private float shotY(int dir) { return Dir.DY[dir] + lift; }

    @Override
    protected void playSound(BlockSource s) { s.level().levelEvent(null, event, s.pos(), 0); }

    /** 발사기에서 쏠 때와 같은 자리·속도로 만든 투사체(월드에는 아직 안 넣음). 플러그인의 launchProjectile 이 쓴다. */
    Projectile aimed(BlockSource s, ChunkLevel level, ItemStack stack) {
        int dir = s.facing();
        double[] p = position.at(s);
        Projectile proj = factory.create(level, p[0], p[1], p[2], stack, dir);
        if (shoots) proj.shoot(Dir.DX[dir], shotY(dir), Dir.DZ[dir], power, uncertainty);
        proj.setDispenserSource(s.pos());
        return proj;
    }

    // ------------------------------------------------------------------ 아이템별 asProjectile

    /** ArrowItem/TippedArrowItem: 줍기 허용 화살(줍는 아이템은 1개, 물부리 화살이면 효과). */
    static Projectile arrow(ChunkLevel level, double x, double y, double z, ItemStack stack, int dir) {
        Arrow a = new Arrow(level, level.nextEntityId(), x, y, z);
        if (org.domi.furnace.server.item.ItemTools.itemName(stack).equals("minecraft:tipped_arrow")) a.setPotionFromItem(stack);
        a.initFromItem(null, stack.withCount(1), null);
        a.pickup = AbstractArrow.Pickup.ALLOWED;
        return a;
    }

    static Projectile spectralArrow(ChunkLevel level, double x, double y, double z, ItemStack stack, int dir) {
        SpectralArrow a = new SpectralArrow(level, level.nextEntityId());
        a.setPos(x, y, z);
        a.initFromItem(null, stack.withCount(1), null);
        a.pickup = AbstractArrow.Pickup.ALLOWED;
        return a;
    }

    private static Projectile throwable(ThrowableProjectile t, double x, double y, double z, ItemStack stack) {
        t.setPos(x, y, z);
        t.setItem(stack);
        return t;
    }

    static Projectile egg(ChunkLevel l, double x, double y, double z, ItemStack s, int d) { return throwable(new ThrownEgg(l, l.nextEntityId()), x, y, z, s); }

    static Projectile snowball(ChunkLevel l, double x, double y, double z, ItemStack s, int d) { return throwable(new Snowball(l, l.nextEntityId()), x, y, z, s); }

    static Projectile experienceBottle(ChunkLevel l, double x, double y, double z, ItemStack s, int d) {
        return throwable(new ThrownExperienceBottle(l, l.nextEntityId()), x, y, z, s);
    }

    static Projectile potion(ChunkLevel l, double x, double y, double z, ItemStack s, int d) { return throwable(new ThrownPotion(l, l.nextEntityId()), x, y, z, s); }

    /** 폭죽: 비스듬히 쏜 로켓. 위치는 가운데 + 방향 × (0.50001 − 너비/2), y 는 높이/2 를 더 뺀다. 힘 0.5·흩어짐 1.0·이벤트 1004. */
    static final ProjectileDispense FIREWORK = new ProjectileDispense((l, x, y, z, s, d) -> {
        FireworkRocketEntity r = new FireworkRocketEntity(l, l.nextEntityId(), x, y, z, s);
        r.setShotAtAngle(true);
        return r;
    }, src -> {
        int d = src.facing();
        double h = 0.5000099999997474 - 0.25 / 2.0;
        return new double[] {src.centerX() + Dir.DX[d] * h, src.centerY() + Dir.DY[d] * h - 0.25 / 2.0, src.centerZ() + Dir.DZ[d] * h};
    }, 1.0F, 0.5F, 0.0F, 1004, true);

    /** 화염 구슬: 만드는 자리는 발사구에서 방향 × 0.3F 더 앞. */
    private static final Position FIRE_CHARGE_POS = src -> {
        int d = src.facing();
        double[] p = src.dispensePosition(0.7, 0.0, 0.0, 0.0);
        return new double[] {p[0] + Dir.DX[d] * 0.3F, p[1] + Dir.DY[d] * 0.3F, p[2] + Dir.DZ[d] * 0.3F};
    };

    /** 화염 구슬: 레벨 난수 triangle 3번으로 흩은 방향(정규화)의 작은 화염구. shoot 하지 않는다. 이벤트 1018. */
    static final ProjectileDispense FIRE_CHARGE = new ProjectileDispense((l, x, y, z, s, d) -> {
        var r = l.random();
        double mx = r.triangle(Dir.DX[d], 0.11485000000000001), my = r.triangle(Dir.DY[d], 0.11485000000000001), mz = r.triangle(Dir.DZ[d], 0.11485000000000001);
        double len = Math.sqrt(mx * mx + my * my + mz * mz);   // 1.20.1 AbstractHurtingProjectile: 길이가 0 이 아니면 나눈다
        if (len == 0.0) {
            mx = my = mz = 0.0;
        } else {
            mx /= len;
            my /= len;
            mz /= len;
        }
        SmallFireball f = new SmallFireball(l, l.nextEntityId());
        f.launch(x, y, z, mx, my, mz);
        f.setItem(s);
        return f;
    }, FIRE_CHARGE_POS, 6.6666665F, 1.0F, 0.0F, 1018, false);
}

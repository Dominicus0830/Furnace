package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.domi.furnace.api.internal.ChunkInternals.DragonFightCall;
import org.domi.furnace.api.world.DragonFightAccess;
import org.domi.furnace.compat.paper.DragonFightBossBar;

/**
 * 필드 {@code ServerLevel.dragonFight}·{@code EnderDragon.dragonFight}(2026-12-22, docs/compat/dragon-wither-2026-12-22.md): 레벨마다 Paper {@code EndDragonFight}
 * 객체 하나를 만들어 서버 전투에 묶는다. 값 필드는 {@code => bound}(서버 전투의 같은 이름 값), 상태를 바꾸는 메서드는 {@code -> @bound}(서버 전투의 같은
 * 메서드), 읽기만 하는 나머지는 Paper 몸통이다. 전투를 가진 region(엔드 (0,0) 청크 주인) 스레드에서만 — 아니면 ThreadOwnershipException.
 *
 * <p>플러그인이 {@code new EndDragonFight(…)} 로 만든 전투는 묶이지 않아 Paper 몸통과 자기 필드로 돈다. 그것을 레벨이나 드래곤에 다는 것은 막는다
 * (서버 틱이 도는 전투와 둘이 되어 값이 갈라진다).
 */
public final class NmsDragonFight implements NmsBoundView {

    private final ServerLevel level;

    private NmsDragonFight(ServerLevel level) { this.level = level; }

    // ------------------------------------------------------------------ 필드 리다이렉트 대상

    /** {@code ServerLevel.dragonFight}: 전투가 없는(또는 엔드 한가운데가 아직 돌지 않은) 레벨이면 null. */
    public static EndDragonFight of(ServerLevel level) { return level.getWorld().furnaceHandle().hasDragonFight() ? level.furnaceDragonFight(NmsDragonFight::make) : null; }

    public static void of(ServerLevel level, EndDragonFight value) {
        if (value != of(level)) throw new UnsupportedNmsCall("ServerLevel#setDragonFight", "the dragon fight of a level is run by the server and cannot be replaced");
    }

    /** {@code EnderDragon.dragonFight}: 드래곤이 전투를 알게 된 뒤에만(바닐라처럼 전투의 드래곤이 처음 도는 틱에 잇는다). 월드 밖 드래곤은 null. */
    public static EndDragonFight ofDragon(EnderDragon self) {
        if (self.furnaceNotInWorld()) return null;
        return (Boolean) self.furnaceDragonPhaseEdit("EnderDragon#getDragonFight", "hasFight", 0) ? of((ServerLevel) self.level()) : null;
    }

    public static void ofDragon(EnderDragon self, EndDragonFight value) {
        if (value != null && value != of((ServerLevel) self.level())) {
            throw new UnsupportedNmsCall("EnderDragon#setDragonFight", "only the dragon fight of the dragon's own level can be set");
        }
        self.furnaceDragonPhaseEdit("EnderDragon#setDragonFight", "setFight", value == null ? 0 : 1);
    }

    /** 묶인 전투의 차원 이름. */
    public static String dimension(EndDragonFight f) {
        if (NmsBoundCalls.view(f) instanceof NmsDragonFight v) return v.level.getWorld().furnaceHandle().dimension();
        throw new UnsupportedNmsCall("CraftDragonBattle", "this dragon fight was made by a plugin and does not run on the server");
    }

    private static EndDragonFight make(ServerLevel level) {
        EndDragonFight f = new EndDragonFight(level, level.getSeed(), EndDragonFight.Data.DEFAULT, BlockPos.ZERO);
        NmsDragonFight view = new NmsDragonFight(level);
        // 관문 번호 목록은 객체를 나눠 쓴다: 서버 전투가 이 목록으로 옮겨 온다(플러그인이 목록을 고치면 곧 서버 값)
        Object gateways = finalField(f, "gateways", null);
        view.on("gateways", a -> {
            NmsChunks.bridge().dragonFightFieldNow(a, "gateways", gateways);
            return null;
        });
        finalField(f, "dragonEvent", NmsLiveBossEvent.of(new DragonFightBossBar(new org.bukkit.craftbukkit.boss.CraftDragonBattle(level.getWorld().furnaceHandle().dimension()))));
        NmsBoundCalls.bind(f, view);
        return f;
    }

    /** Paper 생성자가 채운 final 칸을 읽고, value 가 있으면 바꾼다. */
    private static Object finalField(EndDragonFight o, String name, Object value) {
        try {
            var field = EndDragonFight.class.getDeclaredField(name);
            field.setAccessible(true);
            Object was = field.get(o);
            if (value != null) field.set(o, value);
            return was;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ 묶인 보기

    @Override
    public boolean furnaceBound() { return true; }

    private Object on(String what, Function<DragonFightAccess, Object> op) {
        Object[] out = new Object[1];
        boolean ran;
        try {
            ran = level.getWorld().furnaceHandle().editDragonFightNow(a -> out[0] = op.apply(a));
        } catch (IllegalArgumentException refused) {
            throw new UnsupportedNmsCall("EndDragonFight#" + what, refused.getMessage());
        }
        if (!ran) throw new UnsupportedNmsCall("EndDragonFight#" + what, "this level has no dragon fight any more");
        return out[0];
    }

    private static String field(String key) { return key.substring(key.indexOf('#') + 1); }

    @Override
    @SuppressWarnings("unchecked")
    public Object furnaceBoundField(String key) {
        String name = field(key);
        Object v = on(name, a -> NmsChunks.bridge().dragonFightFieldNow(a, name));
        if (v == null) return null;
        return switch (name) {
            case "respawnStage" -> DragonRespawnAnimation.valueOf((String) v);
            case "portalLocation" -> {
                var p = (org.domi.furnace.api.world.BlockPos) v;
                yield new BlockPos(p.x(), p.y(), p.z());
            }
            case "respawnCrystals" -> crystals((List<UUID>) v);
            default -> v;
        };
    }

    /** 바꿀 수 없는 목록 — 목록을 고치는 플러그인은 필드에 새 목록을 넣어야 한다(고친 것이 조용히 버려지지 않게). */
    private List<EndCrystal> crystals(List<UUID> ids) {
        List<EndCrystal> out = new ArrayList<>(ids.size());
        for (UUID id : ids) if (level.getEntity(id) instanceof EndCrystal c) out.add(c);
        return java.util.Collections.unmodifiableList(out);
    }

    private static List<UUID> ids(List<EndCrystal> crystals) {
        List<UUID> out = new ArrayList<>(crystals.size());
        for (EndCrystal c : crystals) out.add(c.getUUID());
        return out;
    }

    private static org.domi.furnace.api.world.BlockPos api(BlockPos p) { return new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()); }

    @Override
    @SuppressWarnings("unchecked")
    public void furnaceSetBoundField(String key, Object value) {
        String name = field(key);
        Object v = switch (value) {
            case DragonRespawnAnimation stage -> stage.name();
            case BlockPos p -> api(p);
            case List<?> list -> ids((List<EndCrystal>) list);
            case null, default -> value;
        };
        on(name, a -> {
            NmsChunks.bridge().dragonFightFieldNow(a, name, v);
            return null;
        });
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object furnaceBoundCall(String key, Object[] args) {
        String name = field(key);
        DragonFightCall call = switch (name) {
            case "setRespawnStage" -> new DragonFightCall(name, null, null, null, ((DragonRespawnAnimation) args[0]).name(), false, null);
            case "spawnExitPortal" -> new DragonFightCall(name, null, null, null, null, (Boolean) args[0], null);
            case "spawnNewGateway" -> new DragonFightCall(name, null, null, args.length == 0 ? null : api((BlockPos) args[0]), null, false, null);
            case "updateDragon", "setDragonKilled" -> new DragonFightCall(name, ((Entity) args[0]).getUUID());
            case "respawnDragon" -> new DragonFightCall(name, null, ids((List<EndCrystal>) args[0]), null, null, false, null);
            case "onCrystalDestroyed" -> new DragonFightCall(name, ((Entity) args[0]).getUUID(), null, null, null, false, NmsEntityOverrides.hurtOf((DamageSource) args[1], 0.0F));
            default -> new DragonFightCall(name);
        };
        Object r = on(name, a -> NmsChunks.bridge().dragonFightCallNow(a, call));
        return name.equals("createNewDragon") && r != null ? level.getEntity((UUID) r) : r;
    }
}

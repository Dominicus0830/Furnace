package org.domi.furnace.compat.nms;

/** 엔티티 사슬 연결 명세(src/shimspec/entity.spec)의 위임 대상(T-232). 몸통은 핵심 층(서버 다리)에 있고 여기는 한 줄 잇기만 한다. */
public final class NmsEntityOps {

    private NmsEntityOps() {}

    /** 바닐라 {@code clearContent}(상자 배·상자/깔때기 수레): 전리품 표를 푼 뒤 칸을 비운다(서버 {@code ContainerEntity}). */
    public static void clearContent(net.minecraft.world.entity.Entity self) { self.furnaceClearContent(); }

    /**
     * 아이템·낙하 블록·점화된 TNT 의 {@code changeDimension}: 바닐라 재정의가 {@code super} 뒤에 하는 일(합치기·복제 틱·usedPortal)은 닿은 region 에서 서버 엔티티가
     * 한다 — 부른 자리에서는 이미 떠난 엔티티라 건드릴 수 없다.
     */
    public static net.minecraft.world.entity.Entity changeDimension(net.minecraft.world.entity.Entity self, net.minecraft.server.level.ServerLevel destination) {
        return self.furnaceChangeDimension(destination);
    }

    /** 차원 이동의 목적지: 정해졌으면 info, 비동기로 떠나는 중이면 leaving. 둘 다 아니면 갈 곳이 없다. */
    public record Exit(net.minecraft.world.level.portal.PortalInfo info, boolean leaving) {}

    /** 지금 스레드의 {@link #exit} 동안 난 포털 이벤트의 결과(칸 하나). 그 밖은 null. */
    private static final ThreadLocal<org.bukkit.craftbukkit.event.CraftPortalEvent[]> ASKED = new ThreadLocal<>();

    /** 호환 모듈 전용: 포털 이벤트가 끝날 때마다 그 결과 객체가 부른다. */
    public static void asked(org.bukkit.craftbukkit.event.CraftPortalEvent event) {
        var seen = ASKED.get();
        if (seen != null) seen[0] = event;
    }

    /**
     * {@link #entryPoint} 로 닿을 자리를 정한다. region 스레드는 안 올라온 청크를 그 자리에서 올릴 수 없으므로, 지옥문이 그런 청크에 있거나 거기에 만들어야 하면
     * 이벤트가 정한 값 그대로 서버의 비동기 지옥문 길(보통 지옥문으로 들어갈 때와 같은 길)에 맡긴다.
     */
    public static Exit exit(net.minecraft.world.entity.Entity self, net.minecraft.server.level.ServerLevel destination, String cause) {
        var before = ASKED.get();
        var seen = new org.bukkit.craftbukkit.event.CraftPortalEvent[1];
        ASKED.set(seen);
        try {
            return new Exit(NmsPoiChunks.during(() -> entryPoint(self, destination)), false);
        } catch (NmsChunks.NotLoaded away) {
            var e = seen[0];
            if (e == null) throw away;
            var to = e.getTo();
            var entry = NmsPortalFields.entrance(self);
            if (entry == null) entry = self.blockPosition();
            return new Exit(null, self.furnaceNetherTravel(new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.NetherTravel(
                    ((org.bukkit.craftbukkit.CraftWorld) to.getWorld()).furnaceHandle().dimension(), to.getX(), to.getY(), to.getZ(), e.getSearchRadius(),
                    e.getCanCreatePortal(), e.getCreationRadius(), entry.getX(), entry.getY(), entry.getZ(), cause)));
        } finally {
            if (before == null) ASKED.remove();
            else ASKED.set(before);
        }
    }

    /** 그 레벨에서 닿을 자리: Paper 몸통 {@code findDimensionEntryPoint}(종류별 재정의까지). 없거나 이벤트가 막으면 null. */
    public static net.minecraft.world.level.portal.PortalInfo entryPoint(net.minecraft.world.entity.Entity self, net.minecraft.server.level.ServerLevel destination) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            try {
                var m = c.getDeclaredMethod("findDimensionEntryPoint", net.minecraft.server.level.ServerLevel.class);
                m.setAccessible(true);
                return (net.minecraft.world.level.portal.PortalInfo) m.invoke(self, destination);   // 가상 호출이라 맨 아래 재정의가 불린다
            } catch (NoSuchMethodException up) {
                // 상위 클래스에서 찾는다
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;
                if (e.getCause() instanceof Error r) throw r;
                throw new IllegalStateException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new UnsupportedNmsCall("Entity#changeDimension", "this build has no Paper bodies for the shell classes");
    }

    /** 벡스의 {@code restoreFrom}: 엔티티 몫 뒤에 Paper 처럼 주인(저장되지 않는 값)을 옮긴다. */
    public static void restoreVex(net.minecraft.world.entity.monster.Vex self, net.minecraft.world.entity.Entity original) {
        self.furnaceRestoreBase(original);
        if (!(original instanceof net.minecraft.world.entity.monster.Vex vex)) return;
        try {
            // getOwner·setOwner 는 전체 껍데기에만 있다
            var lookup = java.lang.invoke.MethodHandles.publicLookup();
            Class<net.minecraft.world.entity.Mob> mob = net.minecraft.world.entity.Mob.class;
            Class<net.minecraft.world.entity.monster.Vex> type = net.minecraft.world.entity.monster.Vex.class;
            Object owner = lookup.findVirtual(type, "getOwner", java.lang.invoke.MethodType.methodType(mob)).invoke(vex);
            lookup.findVirtual(type, "setOwner", java.lang.invoke.MethodType.methodType(void.class, mob)).invoke(self, (net.minecraft.world.entity.Mob) owner);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new UnsupportedNmsCall("Vex#restoreFrom", "this build has no Paper bodies for the shell classes");
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}

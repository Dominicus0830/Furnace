package net.minecraft.server.level;

import org.bukkit.craftbukkit.entity.CraftPlayer;

/**
 * 접속한 플레이어 shim(Mojang 이름, H6 최소 표면): {@code ((CraftPlayer) p).getHandle()}.
 * 패킷 연결은 {@code connection.send(packet)}(H7c) — 이 모듈의 clientbound 패킷 shim 만 보낼 수 있다.
 * 옛 이름 {@code playerConnection.sendPacket}(Spigot 1.16 이하)은 없다 — 그 호출 위치에서 UnsupportedNmsCall 이 난다.
 *
 * <p>T-212 다 묶음: 플러그인이 상속해 바닐라 생성자로 "월드에 없는 플레이어"를 만들 수 있다(FAWE 가짜 플레이어 — {@link NmsInheritable}).
 */
@org.domi.furnace.compat.nms.NmsInheritable
class ServerPlayer {

    /** 바닐라 생성자로 만든, 월드·접속자 목록에 없는 플레이어인가. */
    private volatile boolean furnaceDetached;
    /** 플러그인이 만들어 placeNewPlayer 로 접속시킨 플레이어인가. */
    private volatile boolean furnacePluginMade;
    /** 호환 모듈 전용: 월드에 없는 플레이어의 {@code latency} 칸. */
    public volatile int furnaceLatency;

    /** 바닐라처럼 공개 필드(Paper 도 같다): 게임 모드·블록 부수기(NMS shim 3번 묶음). */
    public final ServerPlayerGameMode gameMode;

    /** Paper: 이 플레이어 둘레의 몹 수(종류마다)와, 자리를 못 찾아 쉬는 수. {@link ServerChunkCache#getLastSpawnState()} 를 셀 때 채운다. */
    public final int[] mobCounts = new int[net.minecraft.world.entity.MobCategory.values().length];
    public final int[] mobBackoffCounts = new int[net.minecraft.world.entity.MobCategory.values().length];
    /** Paper: 이번 틱의 자연 스폰 반경 이벤트. 듣는 플러그인이 없으면 부르지 않으므로 null 이다(반경은 월드 설정 값). */
    public com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent playerNaturallySpawnedEvent;

    /** 호환 모듈 전용(CraftPlayer 가 만든다). */
    public ServerPlayer(CraftPlayer bukkit) {
        super(org.domi.furnace.compat.nms.ShimCtor.carrying(bukkit));
        this.furnaceDetached = false;
        this.gameMode = new ServerPlayerGameMode(this);
        if (org.domi.furnace.compat.paper.Compat.isEntering(bukkit.furnaceHandle())) {
            org.domi.furnace.compat.nms.ServerChannels.loginProfile(bukkit.furnaceHandle(), getGameProfile());
        } else {
            furnaceEntered();
        }
    }

    /** 호환 모듈 전용: 플레이 단계의 연결을 단다. 로그인 단계의 플레이어는 Paper 처럼 {@link #connection} 이 null 이고 월드에 들어갈 때 불린다. */
    public void furnaceEntered() {
        if (connection != null) return;
        connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(this);
    }

    /**
     * 바닐라 생성자(T-212 다 묶음). Paper 처럼 서버에 플레이어를 만들되 월드·접속자 목록에는 넣지 않는다: 그 월드의 공용 스폰 자리·각도에 서고,
     * {@code getBukkitEntity()} 는 이 객체를 {@code getHandle()} 로 주는 {@link CraftPlayer}({@code isOnline()} 거짓)이며, {@link #connection} 은
     * null 이다(바닐라도 목록에 넣을 때 정한다). 이 플레이어로 낸 이벤트의 플레이어 칸도 같은 CraftPlayer 다.
     * <p>Paper 와 다른 점: 통계·발전 과제를 들지 않고 그 UUID 의 파일을 읽거나 쓰지 않는다(결정 S3). clientInformation(언어·주 손 등)은 바닐라처럼 넣는다.
     */
    public ServerPlayer(net.minecraft.server.MinecraftServer server, ServerLevel level, com.mojang.authlib.GameProfile profile) {
        super(org.domi.furnace.compat.nms.ShimCtor.carrying(detachedCraftPlayer(level, profile)));
        this.furnaceDetached = true;
        this.gameMode = new ServerPlayerGameMode(this);
        getBukkitEntity().adoptHandle(this);   // 플러그인 하위 클래스가 재정의했으면 제 CraftPlayer 를 여기서 만든다(Paper 생성자도 부른다)
        furnaceRefreshMenus();   // 바닐라처럼 inventoryMenu·containerMenu 가 처음부터 있다(제 칸의 인벤토리 창)
    }

    /**
     * 호환 모듈 전용 — Paper {@code PlayerList#placeNewPlayer}: 플러그인이 만든(월드 밖) 플레이어를 접속자로 만든다. 이 객체와 그 CraftPlayer 가 그대로 접속자의 손잡이다.
     * 틱 스레드(전역·region)에서 부르면 돌아올 때 접속 이벤트와 접속자 목록까지 끝나 있고 월드 편입은 곧 뒤따른다. 다른 스레드는 전역 스레드가 끝낼 때까지 기다린다.
     * 넘긴 {@code Connection} 객체는 {@code send} 를 재정의했을 때만 서버 패킷을 받는다({@code PluginConnectionTap}).
     */
    public synchronized void furnacePlace(net.minecraft.network.Connection given) {
        if (!furnaceDetached) throw new IllegalStateException("only a player made with the ServerPlayer constructor can be placed: " + getBukkitEntity().getName());
        org.domi.furnace.compat.nms.NmsEntityOverrides.warnPlacedPlayer(getClass());
        CraftPlayer cp = getBukkitEntity();
        boolean hadSave = cp.hasPlayedBefore();
        var old = furnaceForgetContainers();
        menuToken = null;
        furnaceDetached = false;
        furnacePluginMade = true;
        // Paper placeNewPlayer 는 늘 새 처리기를 단다(플러그인이 미리 단 것은 갈아 끼운다)
        connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(this);
        org.domi.furnace.compat.CompatInternals.get().lifecycle().drive(cp.furnaceHandle(), furnaceBody(),
                org.domi.furnace.compat.nms.NmsEntityOverrides.playerHooks(this));
        var placed = org.domi.furnace.compat.CompatInternals.get().lifecycle().place(cp.furnaceHandle());
        if (placed.isCompletedExceptionally()) placed.join();   // Paper 처럼 부른 쪽으로 던진다
        var tap = org.domi.furnace.compat.nms.PluginConnectionTap.of(given, this);
        // 보통은 여기서 이미 끝났다 — 그 자리에서 해 오류가 부른 쪽에 보이게 한다. 앞 사람을 내보내야 했던 때처럼 늦게 끝나면 뒤에서 한다.
        if (placed.isDone()) {
            furnaceAfterPlaced(old, hadSave, tap);
        } else {
            placed.thenRun(() -> furnaceAfterPlaced(old, hadSave, tap)).exceptionally(e -> {
                org.slf4j.LoggerFactory.getLogger("furnace.compat").warn("placeNewPlayer {} failed", cp.getName(), e);
                return null;
            });
        }
    }

    /** region 틱마다 도는 몸통: 이 객체의 {@code tick()}(하위 클래스의 재정의). 만든 플러그인이 꺼졌으면 내보낸다 — 닫힌 클래스 로더를 부르지 않게(Paper 에는 없는 안전장치). */
    private Runnable furnaceBody() {
        org.bukkit.plugin.Plugin owner = null;
        if (getClass() != ServerPlayer.class) {
            try {
                owner = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(getClass());
            } catch (IllegalArgumentException | IllegalStateException notAPluginClass) {
                // 플러그인 로더 밖의 하위 클래스(시험 등) — 끌 플러그인이 없다
            }
        }
        org.bukkit.plugin.Plugin made = owner;
        return () -> {
            if (made != null && !made.isEnabled()) getBukkitEntity().kickPlayer("Plugin disabled");
            else tick();
        };
    }

    /** 접속이 끝난 뒤: 저장이 없던 플레이어는 접속 전에 플러그인이 넣어 둔 물건을 서버 인벤토리에 옮긴다(Paper 는 같은 인벤토리 객체다). */
    private void furnaceAfterPlaced(net.minecraft.world.entity.player.Inventory old, boolean hadSave, org.domi.furnace.compat.nms.PluginConnectionTap tap) {
        if (tap != null) {
            var net = org.domi.furnace.compat.CompatInternals.get().connection(getBukkitEntity().furnaceHandle());
            if (net != null) net.tap(tap);
        }
        if (old != null && !hadSave) {
            var live = getInventory();
            for (int i = 0; i < old.getContainerSize(); i++) {
                var stack = old.getItem(i);
                if (!stack.isEmpty()) live.setItem(i, stack);
            }
        }
    }

    /**
     * 바닐라·Paper {@code updateOptionsNoEvents}: 클라이언트 설정(언어·시야·채팅·스킨 부위·주 손·필터·목록 공개)을 서버 플레이어에 적용한다.
     * 서버가 상태를 가지므로 서버 쪽 한 호출로 넘기고 기다린다. 서버에 붙지 않은 플레이어는 들 상태가 없어 할 일이 없다.
     */
    public void updateOptions(net.minecraft.network.protocol.game.ServerboundClientInformationPacket info) {
        if (furnaceDetached) return;
        furnaceApply(info);
    }

    private void furnaceApply(net.minecraft.network.protocol.game.ServerboundClientInformationPacket info) {
        getBukkitEntity().furnaceHandle().applyClientInformation(info.language(), info.viewDistance(), info.chatVisibility().ordinal(),
                info.chatColors(), info.modelCustomisation(), info.mainHand() == net.minecraft.world.entity.HumanoidArm.LEFT ? 0 : 1,
                info.textFilteringEnabled(), info.allowsListing());
    }

    /** Paper: 인벤토리 창에 리스너·동기기를 잇는다. Furnace 는 접속 때 서버가 이미 잇는다 — 여기서는 NMS 쪽 창이 있게만 한다. */
    public void initInventoryMenu() { furnaceRefreshMenus(); }

    private static CraftPlayer detachedCraftPlayer(ServerLevel level, com.mojang.authlib.GameProfile profile) {
        java.util.Objects.requireNonNull(level, "level");
        java.util.Objects.requireNonNull(profile, "profile");
        var h = org.domi.furnace.compat.nms.NmsChunks.bridge().detachedPlayer(level.getWorld().furnaceHandle(), profile.getId(), profile.getName(),
                org.domi.furnace.compat.nms.Profiles.properties(profile));
        return org.domi.furnace.compat.paper.Compat.detachedPlayer(h);
    }

    @Override
    protected net.minecraft.world.entity.player.Inventory furnaceCreateInventory() {
        return furnaceDetached ? super.furnaceCreateInventory()
                : net.minecraft.world.entity.player.Inventory.furnaceLive(this, getBukkitEntity().furnaceHandle());
    }

    @Override
    protected net.minecraft.world.inventory.PlayerEnderChestContainer furnaceCreateEnderChest() {
        return furnaceDetached ? super.furnaceCreateEnderChest()
                : new org.domi.furnace.compat.nms.NmsPlayerEnderChest(this, () -> getBukkitEntity().furnaceHandle());
    }

    /** 맞춘 마지막 서버 창(같은 객체면 다시 만들지 않는다). */
    private Object menuToken;

    /**
     * 호환 모듈 전용 — {@code containerMenu}·{@code inventoryMenu} 필드를 서버의 창에 맞춘다({@code CraftPlayer#getHandle()} 이 부른다). 서버 창이 같으면 아무것도
     * 안 하고(잠금 없는 한 번 읽기), 바뀌었으면 새 보기를 만든다. 서버에 창 보기 다리가 없으면(시험용 서버) 건드리지 않는다.
     */
    public synchronized void furnaceRefreshMenus() {
        if (furnaceDetached) {
            if (furnaceInventoryMenuRaw() == null) {
                furnaceSetInventoryMenuRaw(new net.minecraft.world.inventory.InventoryMenu(getInventory(), true, this));
                furnaceSetContainerMenuRaw(furnaceInventoryMenuRaw());
            }
            return;
        }
        var handle = getBukkitEntity().furnaceHandle();
        Object token;
        try {
            token = org.domi.furnace.compat.nms.NmsChunks.bridge().menuTokenNow(handle);
        } catch (UnsupportedOperationException noBridge) {
            return;
        }
        if (furnaceInventoryMenuRaw() == null) furnaceSetInventoryMenuRaw(net.minecraft.world.inventory.InventoryMenu.furnaceLive(getInventory(), this, handle));
        if (token == null) {   // 서버가 아직 창을 만들지 않았다
            if (furnaceContainerMenuRaw() == null) furnaceSetContainerMenuRaw(furnaceInventoryMenuRaw());
            return;
        }
        if (token == menuToken && furnaceContainerMenuRaw() != null) return;
        var paired = org.domi.furnace.compat.nms.NmsPluginMenus.pairedFor(token);
        if (paired != null) {   // 플러그인이 NMS 로 만든 창(AnvilGUI 꼴)이 열린 창이다 — 그 플러그인 객체 그대로(바닐라처럼 넣은 객체를 읽는다)
            menuToken = token;
            furnaceSetContainerMenuRaw(paired);
            return;
        }
        org.domi.furnace.api.internal.ChunkInternals.MenuLook look;
        try {
            look = org.domi.furnace.compat.nms.NmsChunks.bridge().menuLookNow(handle, -1);
        } catch (IllegalArgumentException | IllegalStateException gone) {
            return;   // 그새 접속이 끊겼다 — 마지막 보기를 둔다
        }
        menuToken = token;
        furnaceSetContainerMenuRaw(look.type() == null ? furnaceInventoryMenuRaw()
                : org.domi.furnace.compat.nms.NmsMenus.view(org.domi.furnace.compat.nms.NmsMenus.open(handle, look.containerId()), getInventory(), look));
    }

    /** Paper: 되살아날 때처럼 체력·허기·효과·불·전투 기록·경험치를 처음으로(PlayerList#respawn 이 부르는 조각). 다른 region 의 스레드에서 부르면 그 플레이어의 다음 차례에 한다. */
    public void reset() {
        org.domi.furnace.compat.CompatInternals.get().lifecycle().reset(getBukkitEntity().furnaceHandle());
    }

    /** 바닐라 {@code ServerPlayer#changeDimension(레벨)}: 원인 없이 부르면 UNKNOWN. */
    @Override
    public net.minecraft.world.entity.Entity changeDimension(ServerLevel destination) {
        return changeDimension(destination, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.UNKNOWN);
    }

    /**
     * Paper {@code ServerPlayer#changeDimension(레벨, 원인)}: 닿을 자리를 Paper 몸통({@code findDimensionEntryPoint})으로 정하고 PlayerTeleportEvent 를 낸 뒤 옮긴다
     * (Bukkit {@code teleport} 와 같은 서버 길). 자는 중이면 옮기지 않고 이 객체, 지워졌거나 자리가 없거나 취소됐으면 null. 태운 승객은 먼저 내린다.
     * Paper 와의 차이: 엔드에서 오버월드로 부르면 엔딩 화면 없이 바로 오버월드에 선다.
     */
    public net.minecraft.world.entity.Entity changeDimension(ServerLevel destination, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#changeDimension");
        if (getBukkitEntity().isSleeping()) return this;
        if (isRemoved()) return null;
        var exit = org.domi.furnace.compat.nms.NmsEntityOps.exit(this, destination, cause.name());
        if (exit.leaving()) return this;
        var t = exit.info();
        if (t == null) return null;
        var to = new org.bukkit.Location((t.world != null ? t.world : destination).getWorld(), t.pos.x, t.pos.y, t.pos.z, t.yRot, t.xRot);
        boolean here = to.getWorld().equals(getBukkitEntity().getWorld());
        if (!here && !getBukkitEntity().getPassengers().isEmpty()) ejectPassengers();
        var arrived = getBukkitEntity().furnaceHandle().teleport(org.domi.furnace.compat.paper.Compat.location(to), cause.name(),
                here ? org.domi.furnace.api.entity.Entity.TP_RETAIN_PASSENGERS : 0);
        if (arrived.isDone() && !arrived.isCompletedExceptionally() && !arrived.join()) return null;
        return this;
    }

    /**
     * Paper {@code ServerPlayer#closeContainer(Reason)}: 닫기 이벤트(그 까닭) → 클라이언트에 닫으라 알림 → {@link #doCloseContainer}. 서버가 메뉴 잠금 안에서 한 번에
     * 하고(블록 매인 창은 그 칸 region 에서, 다른 region 의 틱 스레드면 그 region 에 넘기고 기다리지 않는다) 필드를 서버 창에 다시 맞춘다. 이벤트는 서버가 스스로
     * 닫을 때와 같은 길(Furnace 처리기·Bukkit 처리기 모두)이다. 월드에 없는 플레이어는 필드만 되돌린다(Paper 는 이벤트 뒤 connection 이 없어 던진다).
     */
    public void closeContainer() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#closeContainer");
        furnaceCloseMenu(org.bukkit.event.inventory.InventoryCloseEvent.Reason.UNKNOWN, true, true);
    }

    public void closeContainer(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#closeContainer");
        furnaceCloseMenu(reason, true, true);
    }

    /** Paper: 닫기 이벤트 → 알림 → 창의 removed·동기 상태 넘기기 없이 인벤토리 창으로(청크가 내려간 창 — 커서에 든 것은 돌려주지 않는다). */
    public void closeUnloadedInventory(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#closeUnloadedInventory");
        furnaceCloseMenu(reason, true, false);
    }

    /**
     * Paper {@code setRespawnPosition(dim, pos, angle, forced, sendMessage, cause)}: 알림 계산 → PlayerSpawnChangeEvent → PlayerSetSpawnEvent → 알림 → 값 쓰기를
     * 서버 플레이어({@code PlayerVitals})가 같은 순서로 한다. 처리기가 취소하면 false. 필드(respawn*)는 서버 값을 비추므로 따로 쓰지 않는다.
     */
    public boolean setRespawnPosition(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, net.minecraft.core.BlockPos pos,
                                      float angle, boolean forced, boolean sendMessage, com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause cause) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#setRespawnPosition");
        return getBukkitEntity().furnaceHandle().setRespawnPosition(dimension.location().toString(),
                pos == null ? null : new int[] {pos.getX(), pos.getY(), pos.getZ()}, angle, forced, sendMessage,
                org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.valueOf(cause.name()));
    }

    /**
     * Paper {@code setCamera(entity)}: 관전 시점을 그 엔티티로(null·자기 자신이면 자기 시점). Start/StopSpectatingEntityEvent(취소하면 그대로)·대상 자리로 보정
     * 텔레포트(SPECTATE)·카메라 패킷은 서버 {@code Region.setCamera} 가 Paper 순서로 한다. 이 플레이어를 가진 region 스레드에서 부르면 Paper 처럼 그 자리에서 바로
     * 반영된다. 다른 스레드에서 부르면 서버가 그 region 에 넘겨 처리한다(끝은 그 뒤). 월드 밖 플레이어는 관전할 수 없어 아무것도 하지 않는다.
     */
    public void setCamera(net.minecraft.world.entity.Entity entity) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#setCamera");
        if (furnaceDetached) return;
        getBukkitEntity().furnaceHandle().setSpectatorTarget(entity == null || entity == this ? null : entity.getBukkitEntity().furnaceHandle());
    }

    /** Paper: 이벤트 없이 창의 removed(커서·격자 돌려주기) → 동기 상태를 인벤토리 창에 넘기고 인벤토리 창으로. 클라이언트에는 알리지 않는다. */
    public void doCloseContainer() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#doCloseContainer");
        furnaceCloseMenu(null, false, true);
    }

    /** 호환 모듈 전용 — 닫기 조각(이벤트 까닭 null 이면 이벤트 없음)을 서버에 맡기고 필드를 맞춘다. 패킷 처리자 닫기({@code handleContainerClose})도 쓴다. */
    public void furnaceCloseMenu(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason, boolean packet, boolean removed) {
        furnaceCloseMenu(reason, packet, removed, false);
    }

    public void furnaceCloseMenu(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason, boolean packet, boolean removed, boolean skipIfImmobile) {
        if (furnaceDetached) {
            furnaceSetContainerMenuRaw(furnaceInventoryMenuRaw());
            return;
        }
        org.domi.furnace.compat.nms.NmsChunks.bridge().closeMenuNow(getBukkitEntity().furnaceHandle(), reason == null ? null : reason.name(), true, packet, removed,
                skipIfImmobile);
        furnaceRefreshMenus();
    }

    /**
     * 호환 모듈 전용 — {@code containerMenu = value}(필드 리다이렉트 쓰기, Paper 는 필드 대입뿐 — 닫기·이벤트·패킷 없음): 플러그인이 NMS 로 만든 창(짝)이면
     * 서버 열린 창을 그 짝으로(이때 블록 매임을 정한다), 인벤토리 창이면 서버 인벤토리 창으로, 지금 열린 서버 창의 보기면 그대로, 닫힌 서버 창의 보기면
     * UnsupportedNmsCall. 서버 창이 없는 플러그인 창은 이 필드에만 둔다(서버는 모른다 — docs/roadmap/plugin-menus-2026-12-19.md 6장).
     */
    public synchronized void furnaceAssignContainerMenu(net.minecraft.world.inventory.AbstractContainerMenu value) {
        if (furnaceDetached || value == null) {
            furnaceSetContainerMenuRaw(value);
            return;
        }
        var handle = getBukkitEntity().furnaceHandle();
        var port = org.domi.furnace.compat.nms.NmsPluginMenus.port();
        try {
            if (value == furnaceInventoryMenuRaw()) {
                port.attachInventoryMenu(handle);
                furnaceRefreshMenus();
                return;
            }
            var owner = value.furnacePortPlayer();
            if (owner == null) {
                // 플러그인이 AbstractContainerMenu 를 직접 상속해 만든 창: 서버 창으로 붙인다(설계 6장 — Paper 는 이 필드로 매 틱 동기·유효성 판정을 돈다)
                org.domi.furnace.compat.nms.NmsPluginMenus.drive(this, value);
                owner = handle;
            }
            if (owner != handle) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#containerMenu", "the window belongs to another player");
            }
            port.attach(handle, value.furnacePortContainerId());
        } catch (org.domi.furnace.api.internal.port.PortRefused gone) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#containerMenu", gone.getMessage());
        }
        furnaceRefreshMenus();
    }

    /**
     * Paper {@code initMenu}: 그 창에 이 플레이어 연결의 슬롯 리스너·동기화기를 붙인다(첫 {@code container_set_content} — 서버가 창을 열 때와 같은 순서).
     * 서버 창이 없는 플러그인 창(AbstractContainerMenu 직접 상속)은 먼저 서버 창으로 붙인다(설계 6장).
     */
    public void initMenu(net.minecraft.world.inventory.AbstractContainerMenu menu) {
        java.util.Objects.requireNonNull(menu, "menu");
        if (furnaceDetached) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#initMenu", "a player outside the world has no connection to send the window to");
        }
        var handle = getBukkitEntity().furnaceHandle();
        var owner = menu.furnacePortPlayer();
        if (owner == null) owner = org.domi.furnace.compat.nms.NmsPluginMenus.drive(this, menu).owner();
        if (owner != handle) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#initMenu", "the window belongs to another player");
        try {
            org.domi.furnace.compat.nms.NmsPluginMenus.port().initMenu(handle, menu.furnacePortContainerId());
        } catch (org.domi.furnace.api.internal.port.PortRefused gone) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#initMenu", gone.getMessage());
        }
    }

    /** 호환 모듈 전용 — Paper {@code CraftEventFactory.handleInventoryCloseEvent}: 지금 창의 닫기 이벤트만 낸다(창은 그대로). */
    public void furnaceCloseEventOnly(org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().closeMenuNow(getBukkitEntity().furnaceHandle(), reason.name(), false, false, false, false);
    }

    /** 바닐라 {@code containerCounter}: 월드에 없는 플레이어는 값만 든다(바닐라 생성자의 처음 값 0). */
    private int furnaceDetachedCounter;

    /**
     * 바닐라 {@code nextContainerCounter}: 번호표(1..100 순환)를 하나 올려 돌려준다. 접속한 플레이어는 서버가 창을 열 때 쓰는 그 번호표라
     * 플러그인이 받은 번호가 서버가 여는 창과 겹치지 않는다. 월드에 없는 플레이어는 제 값만 올린다.
     */
    public int nextContainerCounter() {
        if (furnaceDetached) return furnaceDetachedCounter = furnaceDetachedCounter % 100 + 1;
        return org.domi.furnace.compat.nms.NmsChunks.bridge().nextContainerCounterNow(getBukkitEntity().furnaceHandle());
    }

    /**
     * 바닐라 {@code disconnect}(접속 끊김 정리): 탄 것을 모두 내리고 → 플레이어를 탄 것이면 내리고 → 자고 있으면 깨운다({@code stopSleepInBed(true, false)}).
     * 서버 접속 자체는 끊지 않는다(바닐라도 정리만 한다).
     */
    public void disconnect() {
        ejectPassengers();
        if (isPassenger() && getVehicle() instanceof ServerPlayer) stopRiding();
        stopSleepInBed(true, false);
    }

    /**
     * Paper {@code stopSleepInBed(wakeImmediately, updateLevelList)}: 자고 있지 않으면 아무것도 안 한다. 자고 있으면 침대 떠나기 이벤트·퍼덕임(깨우기 동작)·
     * 깨우기는 서버가 한 번에 하고(updateLevelList 면 그 차원의 자는 사람 수를 다시 센다), 월드에 없는 플레이어는 잘 수 없어 할 일이 없다.
     */
    public void stopSleepInBed(boolean wakeImmediately, boolean updateLevelList) {
        if (furnaceDetached || !getBukkitEntity().isSleeping()) return;
        getBukkitEntity().wakeup(updateLevelList);
    }

    /** 호환 모듈 전용 — 바닐라 생성자로 만든, 월드에 없는 플레이어인가. */
    public boolean furnaceDetached() { return furnaceDetached; }

    @Override
    public boolean furnaceOutsideWorld() { return furnaceDetached; }

    /** 호환 모듈 전용: {@link #furnacePluginMade}. */
    public boolean furnacePluginMade() { return furnacePluginMade; }

    // ------------------------------------------------------------------ 저장 꼴 읽기·쓰기(월드 밖 플레이어 — docs/compat/offline-players-2026-12-22.md)

    /** 바닐라·Paper: 상위 뒤에 {@code getBukkitEntity().readExtraData(tag)}(플러그인이 재정의한다). */
    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        getBukkitEntity().readExtraData(tag);
    }

    /** 바닐라·Paper: 상위 뒤에 {@code getBukkitEntity().setExtraData(tag)}(플러그인이 재정의한다). */
    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        getBukkitEntity().setExtraData(tag);
    }

    // ------------------------------------------------------------------ 틱 메서드: 월드 밖 가짜 플레이어는 Paper 처럼 부를 수 있다(NPC 플러그인)

    private void furnaceTickDetached(String method) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().tickDetachedPlayer(getBukkitEntity().furnaceHandle(), method);
    }

    /*
     * 틱 계열: 월드 밖 플레이어는 제 카운터만, 접속한 플레이어는 Paper 처럼 덤 틱 한 번(서버 틱과 따로 더 돈다).
     * doTick·aiStep 은 안쪽 단계를 객체 메서드로 불러 플러그인 하위 클래스의 재정의가 Paper 처럼 불린다.
     */
    @Override
    public void tick() {
        if (furnaceDetached) furnaceTickDetached("tick");
        else furnacePlayerTick("tick");
    }

    @Override
    public void baseTick() {
        if (furnaceDetached) furnaceTickDetached("baseTick");
        else furnacePlayerTick("baseTick");
    }

    /** 바닐라 Player#rideTick → Entity#rideTick: 웅크리면 내리고, 아니면 속도를 0 으로 놓고 tick(). 탄 자리는 서버가 맞춘다. */
    @Override
    public void rideTick() {
        if (furnaceDetached) {
            tick();
        } else if (isPassenger() && getBukkitEntity().isSneaking()) {
            stopRiding();
        } else {
            setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            tick();
        }
    }

    @Override
    public void aiStep() {
        if (furnaceDetached) {
            furnaceTickDetached("aiStep");
            return;
        }
        furnacePlayerTick("aiStep");
        furnaceTravel(net.minecraft.world.phys.Vec3.ZERO);   // 걷는 접속자의 서버 쪽 입력(xxa·zza)은 Paper 에서도 0 이다
    }

    /** Paper {@code ServerPlayer#doTick} → {@code Player#tick}: baseTick·aiStep 을 객체 메서드로 부르고 나머지(허기·통계·쿨다운·자세)를 돈다. */
    public void doTick() {
        if (furnaceDetached) {
            furnaceTickDetached("doTick");
            return;
        }
        baseTick();
        aiStep();
        furnacePlayerTick("doTick");
    }

    /** travel 은 Paper 몸통 복사라 여기서 컴파일할 때는 안 보인다. 가상 호출이라 하위 클래스의 재정의가 불린다. */
    private void furnaceTravel(net.minecraft.world.phys.Vec3 input) {
        try {
            java.lang.invoke.MethodHandles.lookup().findVirtual(net.minecraft.world.entity.LivingEntity.class, "travel",
                    java.lang.invoke.MethodType.methodType(void.class, net.minecraft.world.phys.Vec3.class)).invoke(this, input);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private void furnacePlayerTick(String method) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#" + method);
        furnaceEditOf("ServerPlayer#" + method, new org.domi.furnace.api.internal.ChunkInternals.EntityEdit.PlayerTick(method));
    }

    /** 상위(LivingEntity·Entity)의 인자 없는 메서드: 접속한 플레이어는 서버 region 이 같은 일을 한다(jumpFromGround·moveCloak·tickEndPortal·retireScheduler). */
    @Override
    protected void furnaceVirtualCall(String method) {
        if (furnaceDetached) super.furnaceVirtualCall(method);
        else furnacePlayerTick(method);
    }

    private void outsideOnly(String what) {
        if (!furnaceDetached) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall(what, "the server manages the world and the saved data of a connected player");
    }

    /** 바닐라 {@code loadGameTypes}: 저장된 게임 모드(force-gamemode 면 서버 기본값). null 이면 기본값. */
    public void loadGameTypes(net.minecraft.nbt.CompoundTag tag) {
        outsideOnly("ServerPlayer#loadGameTypes");
        org.domi.furnace.compat.nms.NmsPlayerFiles.port().loadGameTypes(getBukkitEntity().furnaceHandle(),
                tag == null ? new org.domi.furnace.api.nbt.NbtCompound() : tag.furnace());
    }

    /** 바닐라 {@code setServerLevel}: 속한 월드만 바꾼다(자리는 그대로). */
    public void setServerLevel(ServerLevel level) { setLevel(java.util.Objects.requireNonNull(level, "level")); }

    /** Paper {@code setLevel}. null 이면 그대로 둔다(Paper 는 월드 없는 상태가 된다). */
    public void setLevel(net.minecraft.world.level.Level level) {
        outsideOnly("ServerPlayer#setLevel");
        if (level != null) org.domi.furnace.compat.nms.NmsPlayerFiles.port().setDimension(getBukkitEntity().furnaceHandle(), level.dimension().location().toString());
    }

    /** CraftBukkit {@code spawnIn}: 그 월드에 속하게 한다. 월드를 모르면(null) 첫 월드의 공용 스폰 자리(침대 자리 찾기는 하지 않는다). */
    public void spawnIn(net.minecraft.world.level.Level level) {
        outsideOnly("ServerPlayer#spawnIn");
        if (level == null) {
            var first = org.bukkit.Bukkit.getWorlds().get(0);
            var at = first.getSpawnLocation();
            level = ((org.bukkit.craftbukkit.CraftWorld) first).getHandle();
            setPosRaw(at.getBlockX() + 0.5, at.getBlockY() + 0.5, at.getBlockZ() + 0.5);
        }
        setLevel(level);
    }

    /**
     * 바닐라 {@code LivingEntity#getItemInHand}. 월드에 없는 플레이어는 든 객체 그대로, 접속한 플레이어는 손 칸의 살아 있는 보기({@code ItemStack.liveHand}
     * — 고치면 그 칸에 되쓴다).
     */
    @Override
    public net.minecraft.world.item.ItemStack getItemInHand(net.minecraft.world.InteractionHand hand) {
        if (!furnaceDetached) return net.minecraft.world.item.ItemStack.liveHand(getBukkitEntity().furnaceHandle(), hand == net.minecraft.world.InteractionHand.MAIN_HAND);
        var inv = getInventory();   // 월드에 없는 플레이어의 두 손은 제 인벤토리의 고른 칸·왼손 칸(바닐라와 같다) — 처음엔 빈 스택, 스택 객체를 그대로 든다
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND ? inv.getItem(inv.selected) : inv.getItem(net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND);
    }

    /**
     * 바닐라 {@code Player#getItemBySlot}: 고른 단축 칸·보조 손·갑옷 칸(BODY 는 플레이어에게 없어 빈 스택). 월드에 없는 플레이어는 든 객체 그대로.
     * 접속한 플레이어는 어느 스레드에서나 그 칸의 <b>살아 있는 보기</b>다({@link #getItemInHand} 와 같은 규칙 — 고치면 그 칸에 되쓰고, 그새 칸이 다른
     * 스택으로 바뀌었으면 칸에서 떨어진다). 바닐라처럼 손 칸은 {@code getItemInHand} 와 같은 칸을 본다.
     */
    @Override
    public net.minecraft.world.item.ItemStack getItemBySlot(net.minecraft.world.entity.EquipmentSlot slot) {
        // enum switch 는 합성 클래스 ServerPlayer$1 을 만들어 바닐라의 익명 클래스 이름과 겹친다(서명 관문) — 비교로 고른다
        java.util.Objects.requireNonNull(slot, "slot");
        boolean main = slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND, off = slot == net.minecraft.world.entity.EquipmentSlot.OFFHAND;
        if (furnaceDetached) {
            var inv = getInventory();
            return main ? inv.getItem(inv.selected) : off ? inv.getItem(net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND)
                    : slot == net.minecraft.world.entity.EquipmentSlot.HEAD ? inv.getItem(39) : slot == net.minecraft.world.entity.EquipmentSlot.CHEST ? inv.getItem(38)
                    : slot == net.minecraft.world.entity.EquipmentSlot.LEGS ? inv.getItem(37) : slot == net.minecraft.world.entity.EquipmentSlot.FEET ? inv.getItem(36)
                    : net.minecraft.world.item.ItemStack.EMPTY;
        }
        if (main || off) return getItemInHand(main ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND);
        int window = slot == net.minecraft.world.entity.EquipmentSlot.HEAD ? 5 : slot == net.minecraft.world.entity.EquipmentSlot.CHEST ? 6
                : slot == net.minecraft.world.entity.EquipmentSlot.LEGS ? 7 : slot == net.minecraft.world.entity.EquipmentSlot.FEET ? 8 : -1;   // 플레이어 창 번호
        if (window < 0) return net.minecraft.world.item.ItemStack.EMPTY;   // BODY: 플레이어에게 없다
        return net.minecraft.world.item.ItemStack.liveSlot(getBukkitEntity().furnaceHandle(), window);
    }

    /** 바닐라 {@code LivingEntity#setItemInHand}: 그 객체를 그 손에 둔다(복사하지 않는다). */
    @Override
    public void setItemInHand(net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
        java.util.Objects.requireNonNull(stack, "stack");
        if (!furnaceDetached) {   // 접속한 플레이어: 그 손 칸에 넘긴 객체를 그대로 두고 그 칸에 묶는다
            var player = getBukkitEntity().furnaceHandle();
            org.domi.furnace.api.internal.ChunkInternals.HandSlot hs;
            try {
                hs = org.domi.furnace.compat.nms.NmsChunks.bridge().handSlotNow(player, hand == net.minecraft.world.InteractionHand.MAIN_HAND);
            } catch (IllegalArgumentException e) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LivingEntity#setItemInHand", e.getMessage());
            }
            org.domi.furnace.compat.nms.NmsChunks.bridge().replaceSlotNow(player, hs.windowSlot(), hs.stack(), stack.furnaceValue());
            stack.furnaceBindLive((expect, next) -> org.domi.furnace.compat.nms.NmsChunks.bridge().replaceSlotNow(player, hs.windowSlot(), expect, next));
            return;
        }
        var inv = getInventory();
        inv.setItem(hand == net.minecraft.world.InteractionHand.MAIN_HAND ? inv.selected : net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND, stack);
    }

    // ------------------------------------------------------------------ 게임 모드·능력 (NMS shim 5c)

    /**
     * Paper setGameMode(모드): 게임 모드 바꾸기 이벤트를 거쳐 바꾸고, 같은 모드였거나 취소되면 거짓. 아무 스레드.
     * 월드에 없는 플레이어는 처음 모드(바닐라 DEFAULT_MODE, 서바이벌)를 값으로만 든다: 같은 모드면 거짓(Paper 와 같다), 다른 모드는 UnsupportedNmsCall —
     * Paper 는 이벤트를 내고 모드·능력을 바꾼 뒤 connection(null)에 모드 패킷을 보내다 NullPointerException 을 낸다.
     */
    public boolean setGameMode(net.minecraft.world.level.GameType gameMode) {
        return setGameMode(gameMode, org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.UNKNOWN, null) != null;
    }

    /** Paper setGameMode(모드, 까닭, 취소 문구): 바꿨으면 그 이벤트, 같은 모드였거나 취소되면 null. 아무 스레드. */
    public org.bukkit.event.player.PlayerGameModeChangeEvent setGameMode(net.minecraft.world.level.GameType gameMode,
            org.bukkit.event.player.PlayerGameModeChangeEvent.Cause cause, net.kyori.adventure.text.Component message) {
        var e = org.domi.furnace.compat.nms.NmsGameModes.change(this, gameMode, cause, message, true);
        return e == null || e.isCancelled() ? null : e;
    }

    private volatile net.minecraft.world.entity.player.Abilities furnaceAbilities;

    /**
     * 바닐라 getAbilities: 이 플레이어의 능력({@link net.minecraft.world.entity.player.Abilities} — 서버 값을 비춘 보기, 플레이어마다 같은 객체).
     * 월드에 없는 플레이어는 바닐라처럼 값만 드는 객체(처음엔 서바이벌 기본값 — 바닐라 생성자는 능력을 모드에 맞추지 않는다)다.
     */
    public net.minecraft.world.entity.player.Abilities getAbilities() {
        net.minecraft.world.entity.player.Abilities a = furnaceAbilities;
        if (a == null) {
            synchronized (this) {
                if (furnaceAbilities == null) furnaceAbilities = furnaceDetached ? new net.minecraft.world.entity.player.Abilities()
                        : net.minecraft.world.entity.player.Abilities.furnaceOf(getBukkitEntity().furnaceHandle());
                return furnaceAbilities;
            }
        }
        a.furnaceRefresh();
        return a;
    }

    /**
     * 바닐라 onUpdateAbilities: 고친 능력을 서버에 쓰고 그 플레이어에게 능력 패킷을 보낸다. 월드에 없는 플레이어는 UnsupportedNmsCall — 바닐라·Paper 는
     * connection(null)에 보내다 NullPointerException 을 낸다(능력 객체의 값은 그대로 남는다).
     */
    public void onUpdateAbilities() {
        if (furnaceDetached) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerPlayer#onUpdateAbilities", "a player that is not in a world has no connection to send"
                    + " its abilities to (vanilla and Paper throw NullPointerException)");
        }
        getAbilities().furnacePush(true);
    }

    /** 바닐라처럼 공개 필드(Paper 도 같다). 바닐라 생성자로 만든 플레이어와 로그인 단계의 플레이어는 null. */
    public net.minecraft.server.network.ServerGamePacketListenerImpl connection;

    /** 바닐라 {@code Player#causeFoodExhaustion}: 소모를 더한다(무적 능력이면 무시, 최대 40). 까닭 없이 부르면 UNKNOWN(Paper). */
    public void causeFoodExhaustion(float amount) {
        causeFoodExhaustion(amount, org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason.UNKNOWN);
    }

    /** Paper {@code Player#causeFoodExhaustion}: EntityExhaustionEvent 가 정한 양을 더한다. */
    public void causeFoodExhaustion(float amount, org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason reason) {
        if (furnaceDetached) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Player#causeFoodExhaustion", "a player that is not in a world has no food");
        org.domi.furnace.compat.nms.NmsChunks.bridge().causeFoodExhaustionNow(getBukkitEntity().furnaceHandle(), amount,
                org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.valueOf(reason.name()));
    }

    /** CraftBukkit/Paper {@code getTabListDisplayName}: 탭 목록 표시 이름(setPlayerListName 으로 정한 것). 정하지 않았으면 null. */
    public net.minecraft.network.chat.Component getTabListDisplayName() {
        org.domi.furnace.api.text.Text t = getBukkitEntity().furnaceHandle().listName();
        return t == null ? null : net.minecraft.network.chat.Component.fromFurnace(t);
    }

    /** 바닐라: overlay 거짓으로. */
    public void sendSystemMessage(net.minecraft.network.chat.Component message) { sendSystemMessage(message, false); }

    /** 바닐라: 채팅을 숨긴 클라이언트는 overlay 만 받는다(서버 플레이어의 같은 메서드로). */
    public void sendSystemMessage(net.minecraft.network.chat.Component message, boolean overlay) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().sendSystemMessage(getBukkitEntity().furnaceHandle(),
                net.minecraft.network.chat.Component.furnace(message), overlay);
    }

    @Override
    public CraftPlayer getBukkitEntity() { return (CraftPlayer) super.getBukkitEntity(); }

    /** 바닐라 ServerPlayer#isSpectator: 게임 모드가 관전. */
    @Override
    public boolean isSpectator() { return furnaceLook("ServerPlayer#isSpectator").spectator(); }

    /** 바닐라 hasDisconnected: 접속이 끊겼는가. 바닐라 생성자로 만든 플레이어는 거짓(끊긴 적이 없다 — Paper 와 같다). */
    public boolean hasDisconnected() { return !furnaceDetached && !getBukkitEntity().furnaceHandle().isOnline(); }

    /** 이 플레이어가 있는 월드. */
    public ServerLevel serverLevel() { return (ServerLevel) level(); }

    // isRemoved: 월드에 없는 플레이어는 지운 적이 없어 거짓 — Paper 에서 final 이라 Entity 조각이 가린다(T-232)

    /**
     * 바닐라 {@code Entity#absMoveTo(x, y, z, yRot, xRot)}: x·z 는 ±3000만으로 자르고, 방향은 yRot % 360, xRot 는 ±90 으로 자른 뒤 % 360.
     * 월드에 없는 플레이어에만 된다(접속한 플레이어는 Bukkit {@code teleport} 를 쓴다).
     */
    @Override
    public void absMoveTo(double x, double y, double z, float yRot, float xRot) {
        if (!furnaceDetached) {
            super.absMoveTo(x, y, z, yRot, xRot);
            return;
        }
        org.domi.furnace.compat.nms.NmsChunks.bridge().moveDetachedPlayer(getBukkitEntity().furnaceHandle(), Math.clamp(x, -3.0E7, 3.0E7), y,
                Math.clamp(z, -3.0E7, 3.0E7), yRot % 360.0F, Math.clamp(xRot, -90.0F, 90.0F) % 360.0F);
    }

    /** Paper getPlayerWeather: 그 플레이어만의 날씨(없으면 null). */
    public org.bukkit.WeatherType getPlayerWeather() { return org.domi.furnace.compat.nms.NmsPlayerState.weather(this); }

    /** Paper setPlayerWeather: 플러그인이 정한 것이면 기억하고, 그 플레이어에게 비·맑음을 알린다(서버 Player.setPlayerWeather). */
    public void setPlayerWeather(org.bukkit.WeatherType type, boolean plugin) {
        getBukkitEntity().furnaceHandle().setPlayerWeather(org.domi.furnace.api.entity.PlayerWeather.valueOf(type.name()), plugin);
    }

    /** Paper resetPlayerWeather: 플레이어 날씨를 없애고 월드 날씨로 돌린다. */
    public void resetPlayerWeather() { getBukkitEntity().furnaceHandle().resetPlayerWeather(); }

    /** Paper 필드 {@code lastSectionPos} 에 플러그인이 쓴 값과 그때의 자리. */
    private record LastSection(net.minecraft.core.SectionPos section, double x, double y, double z) {}

    private volatile LastSection furnaceLastSection;

    /**
     * Paper {@code getLastSectionPos}: 청크 지도가 마지막으로 등록한 구역. 지도는 움직일 때마다 지금 구역으로 고치므로, 월드의 플레이어는 지금 구역이고
     * 플러그인이 쓴 값은 다음에 움직일 때까지만 남는다. 월드에 없는 플레이어는 쓴 값(없으면 Paper 처음 값 0,0,0).
     */
    public net.minecraft.core.SectionPos getLastSectionPos() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "ServerPlayer#getLastSectionPos");
        LastSection set = furnaceLastSection;
        if (!furnaceInWorld()) return set != null ? set.section() : net.minecraft.core.SectionPos.of(0, 0, 0);
        double x = getX(), y = getY(), z = getZ();
        if (set != null && set.x() == x && set.y() == y && set.z() == z) return set.section();
        return net.minecraft.core.SectionPos.of((int) Math.floor(x) >> 4, (int) Math.floor(y) >> 4, (int) Math.floor(z) >> 4);
    }

    public void setLastSectionPos(net.minecraft.core.SectionPos section) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#setLastSectionPos");
        furnaceLastSection = new LastSection(section, getX(), getY(), getZ());
    }

    /**
     * Paper {@code ServerPlayer#restoreFrom(oldPlayer, alive)}: 되살릴 때 옛 플레이어 객체의 값을 옮긴다(순서는 Paper 몸통과 같다). Furnace 서버의 되살리기는
     * 이 메서드를 부르지 않는다 — 플러그인이 플레이어끼리(제가 만든 가짜 플레이어 포함) 값을 옮길 때 쓴다. Paper 는 옛 객체를 버리므로 객체(허기·경고 추적·
     * 엔더 상자)를 그대로 넘기지만 여기서는 값을 베낀다. 채팅 세션(서명 열쇠)은 접속의 것이라 옮기지 않고, 청크 보기 범위는 서버가 정한다.
     */
    public void restoreFrom(ServerPlayer old, boolean alive) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "ServerPlayer#restoreFrom");
        org.domi.furnace.compat.nms.NmsPlayerRestore.restore(this, old, alive);
    }

    private volatile com.destroystokyo.paper.util.misc.PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> furnaceSingleSet;

    /** Paper {@code cachedSingleHashSet} 필드(명세 {@code =>} 줄): 이 플레이어 하나만 든 묶음. */
    public com.destroystokyo.paper.util.misc.PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> furnaceSingleSet() {
        var set = furnaceSingleSet;
        if (set != null) return set;
        synchronized (this) {
            if (furnaceSingleSet == null) furnaceSingleSet = new com.destroystokyo.paper.util.misc.PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<>(this);
            return furnaceSingleSet;
        }
    }

    /** Paper: 이 플레이어에게 플러그인이 정한 틱·불러오기·보내기 거리(정하지 않은 것은 -1 — 월드 값을 쓴다). */
    public io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances getViewDistances() {
        int[] d = (int[]) org.domi.furnace.compat.nms.NmsEntityFields.named(this, "ServerPlayer#viewDistances");
        return new io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances(d[0], d[1], d[2]);
    }

    /** Paper: 거리 셋을 읽어 바꾼 값을 쓴다. 바뀐 것만 서버에 정한다. */
    private void updateViewDistance(java.util.function.Function<io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances,
            io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader.ViewDistances> update) {
        var now = getViewDistances();
        var next = update.apply(now);
        if (next.tickViewDistance() != now.tickViewDistance()) setTickViewDistance(next.tickViewDistance());
        if (next.loadViewDistance() != now.loadViewDistance()) setLoadViewDistance(next.loadViewDistance());
        if (next.sendViewDistance() != now.sendViewDistance()) setSendViewDistance(next.sendViewDistance());
    }

    /** Paper: 2~32. */
    public void setTickViewDistance(int distance) {
        if (distance < 2 || distance > 32) throw new IllegalArgumentException("Tick view distance must be a number between 2 and 32, got: " + distance);
        getBukkitEntity().furnaceHandle().setSimulationDistance(distance);
    }

    /** Paper: 2~33(보는 거리 + 1) 또는 -1(월드 값). */
    public void setLoadViewDistance(int distance) {
        if (distance != -1 && (distance < 2 || distance > 33)) throw new IllegalArgumentException("Load view distance must be a number between 2 and 33 or -1, got: " + distance);
        getBukkitEntity().furnaceHandle().setViewDistance(distance < 0 ? -1 : distance - 1);
    }

    /** Paper: 2~33 또는 -1(불러오기 거리와 클라이언트 설정을 따른다). */
    public void setSendViewDistance(int distance) {
        if (distance != -1 && (distance < 2 || distance > 33)) throw new IllegalArgumentException("Send view distance must be a number between 2 and 33 or -1, got: " + distance);
        getBukkitEntity().furnaceHandle().setSendViewDistance(distance);
    }
}

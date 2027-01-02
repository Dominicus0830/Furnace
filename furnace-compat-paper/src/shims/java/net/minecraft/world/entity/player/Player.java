package net.minecraft.world.entity.player;

import net.minecraft.world.entity.LivingEntity;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;

/**
 * 플레이어 shim(Mojang 이름, H6 최소 표면). 서버가 주는 객체는 늘 ServerPlayer 다. 플러그인은 바닐라 생성자로 어느 월드에도 없는 플레이어 객체를 만들 수
 * 있다(저장 파일을 비추는 InvSee++ 꼴 — docs/compat/offline-players-2026-12-22.md).
 */
@org.domi.furnace.compat.nms.NmsInheritable
class Player {

    public static final int CLIENT_LOADED_TIMEOUT_TIME = 60;

    /**
     * 바닐라·Paper 처럼 공개 GameProfile 필드(플러그인이 직접 만든 ServerPlayer(FancyNpcs 등)도 대입한다 — 서버 프로필이 바뀌기 전까지는 그 값이 남는다. ProtocolLib WrappedGameProfile.fromPlayer·WrappedServerPing 이 타입으로 찾는다). uuid·이름·속성(스킨)은
     * 지금 프로필 값이다 — setPlayerProfile 뒤에는 getGameProfile 이 다시 맞춘다(필드를 직접 읽는 쪽은 그 뒤에 새 값을 본다).
     * authlib 이 서버에 없으면 null(그때는 그것을 읽는 플러그인도 authlib 을 쓰지 않는다).
     */
    public volatile com.mojang.authlib.GameProfile gameProfile;
    /** gameProfile 을 만든 때의 Furnace 프로필(setPlayerProfile 로 바뀌면 다시 만든다). */
    private volatile org.domi.furnace.api.entity.ProfileData gameProfileOf;

    /** 생성기 전용 생성자(T-232). 재료는 이 플레이어의 Bukkit 객체다(ServerPlayer 가 싣는다). */
    protected Player(org.domi.furnace.compat.nms.ShimCtor tag) {
        super(tag);
        if (tag.payload() instanceof CraftHumanEntity h && h.furnaceHandle() instanceof org.domi.furnace.api.entity.Player p) {
            this.gameProfileOf = p.profile();
            this.gameProfile = org.domi.furnace.compat.nms.Profiles.of(p);
        }
    }

    /**
     * 바닐라 생성자: 어느 월드·접속자 목록에도 없는 플레이어 객체. 자리는 바닐라처럼 {@code pos} 의 가운데 한 칸 위, 방향은 yRot.
     * 칸(인벤토리·엔더 상자)은 이 객체가 들고, 그 UUID 의 접속자·저장 파일과 저절로 이어지지 않는다.
     */
    public Player(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, float yRot, com.mojang.authlib.GameProfile gameProfile) {
        this(org.domi.furnace.compat.nms.ShimCtor.carrying(furnaceOutside(level, gameProfile)));
        org.domi.furnace.compat.nms.NmsChunks.bridge().moveDetachedPlayer(furnacePlayer(), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, yRot, 0.0F);
        furnaceBukkitRaw().adoptHandle(this);
        furnaceInventoryMenu = new net.minecraft.world.inventory.InventoryMenu(getInventory(), true, this);
        furnaceContainerMenu = furnaceInventoryMenu;
    }

    private static CraftHumanEntity furnaceOutside(net.minecraft.world.level.Level level, com.mojang.authlib.GameProfile profile) {
        java.util.Objects.requireNonNull(profile, "gameProfile");
        return org.domi.furnace.compat.paper.Compat.detachedHuman(org.domi.furnace.compat.nms.NmsChunks.bridge().detachedPlayer(
                level.getWorld().furnaceHandle(), profile.getId(), profile.getName(), org.domi.furnace.compat.nms.Profiles.properties(profile)));
    }

    /** 바닐라 생성자로 만든 객체는 어느 월드에도 없다(접속한 플레이어는 ServerPlayer 가 덮는다). */
    @Override
    public boolean furnaceOutsideWorld() { return true; }

    /**
     * 바닐라처럼 공개 필드(필드 리다이렉트 — 읽을 때마다 서버 창에 맞춘다): 지금 열린 창(없으면 {@link #inventoryMenu}). 접속한 플레이어에서는 서버 창을 비춘 보기이고, {@code CraftPlayer#getHandle()} 이
     * 불릴 때마다 서버의 창과 맞춘다 — 그 사이에 열리고 닫힌 창은 다음 {@code getHandle()} 때 보인다. 플러그인이 직접 만든 창을 넣어도 서버는 모른다.
     */
    private volatile net.minecraft.world.inventory.AbstractContainerMenu furnaceContainerMenu;

    /** 호환 모듈 전용(필드 리다이렉트 {@code containerMenu} 의 저장 칸): 마지막으로 맞춘(또는 플러그인이 넣은) 열린 창. 읽기 전에 {@code ServerPlayer#furnaceRefreshMenus} 가 서버 창에 맞춘다. */
    public net.minecraft.world.inventory.AbstractContainerMenu furnaceContainerMenuRaw() { return furnaceContainerMenu; }

    public void furnaceSetContainerMenuRaw(net.minecraft.world.inventory.AbstractContainerMenu menu) { furnaceContainerMenu = menu; }

    /** 바닐라 공개 필드: 인벤토리 창(번호 0). 호환 모듈이 처음 맞출 때 채운다(바닐라는 final 이지만 생성 때 서버 창이 아직 없다). */
    private volatile net.minecraft.world.inventory.InventoryMenu furnaceInventoryMenu;

    /** 호환 모듈 전용(필드 리다이렉트 {@code inventoryMenu} 의 저장 칸). */
    public net.minecraft.world.inventory.InventoryMenu furnaceInventoryMenuRaw() { return furnaceInventoryMenu; }

    public void furnaceSetInventoryMenuRaw(net.minecraft.world.inventory.InventoryMenu menu) { furnaceInventoryMenu = menu; }

    private volatile Inventory furnaceInventory;

    /** 호환 모듈 전용: 월드 밖 플레이어가 접속자가 될 때(placeNewPlayer) 제 칸에 만든 인벤토리·엔더 상자·창 보기를 버려 서버 것을 비추게 한다. 돌려주는 값은 버린 인벤토리(없으면 null). */
    protected synchronized Inventory furnaceForgetContainers() {
        Inventory old = furnaceInventory;
        furnaceInventory = null;
        furnaceEnderChest = null;
        furnaceInventoryMenu = null;
        furnaceContainerMenu = null;
        return old;
    }

    /** 바닐라 getInventory: 접속한 플레이어는 서버 인벤토리를 비춘 {@link Inventory}, 월드에 없는 플레이어는 제 칸의 인벤토리. 플레이어마다 같은 객체. */
    public Inventory getInventory() {
        Inventory i = furnaceInventory;
        if (i == null) {
            synchronized (this) {
                if (furnaceInventory == null) furnaceInventory = furnaceCreateInventory();
                i = furnaceInventory;
            }
        }
        i.furnaceSync();   // selected 필드를 서버의 고른 칸에 맞춘다
        return i;
    }

    /** 호환 모듈 전용 — 이 플레이어의 인벤토리를 만든다(서버 하위 클래스가 고른다). */
    protected Inventory furnaceCreateInventory() { return Inventory.furnaceLocal(this); }

    private volatile net.minecraft.world.inventory.PlayerEnderChestContainer furnaceEnderChest;

    /** 바닐라 {@code drop(stack, includeThrower)} = {@code drop(stack, false, includeThrower)}. */
    public net.minecraft.world.entity.item.ItemEntity drop(net.minecraft.world.item.ItemStack stack, boolean includeThrower) { return drop(stack, false, includeThrower); }

    /** Paper {@code drop(stack, dropAround, includeThrower)} = 플러그인 이벤트를 부르는 {@code drop(…, true)}. */
    public net.minecraft.world.entity.item.ItemEntity drop(net.minecraft.world.item.ItemStack stack, boolean dropAround, boolean includeThrower) { return drop(stack, dropAround, includeThrower, true); }

    /**
     * 바닐라·Paper {@code drop(stack, dropAround, includeThrower, callEvent)}: 눈 높이에서 던져 월드에 넣은 아이템 엔티티(빈 스택·플러그인이 PlayerDropItemEvent 를
     * 취소하면 null — 서버가 든 칸으로 되돌린다). 서버의 {@code Region#playerDrop} 을 그대로 쓴다(난수 순서·통계·줍기 지연 40 포함). 그 자리의 주인 region 에서 돈다.
     * 월드에 없는 플레이어는 던질 월드가 없어 UnsupportedNmsCall.
     */
    public net.minecraft.world.entity.item.ItemEntity drop(net.minecraft.world.item.ItemStack stack, boolean dropAround, boolean includeThrower, boolean callEvent) {
        if (!(getBukkitEntity() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) || !cp.isOnline()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Player#drop", "a player that is not in a world has nowhere to throw the item");
        }
        if (stack.isEmpty()) return null;
        var self = cp.furnaceHandle();
        var world = ((org.bukkit.craftbukkit.CraftWorld) cp.getWorld()).furnaceHandle();
        var value = stack.furnaceValue();
        var loc = cp.getLocation();
        var b = org.domi.furnace.compat.nms.NmsChunks.bridge();
        var h = org.domi.furnace.compat.nms.NmsOwner.call(world, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), "Player#drop",
                () -> b.dropItemNow(world, self, value, dropAround, includeThrower, callEvent));
        if (h == null) return null;
        return (net.minecraft.world.entity.item.ItemEntity) ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(h)).getHandle();
    }

    /** 바닐라 getEnderChestInventory: 접속한 플레이어는 서버 엔더 상자에 묶인 칸, 월드에 없는 플레이어는 제 27칸. 플레이어마다 같은 객체. */
    public net.minecraft.world.inventory.PlayerEnderChestContainer getEnderChestInventory() {
        var c = furnaceEnderChest;
        if (c == null) {
            synchronized (this) {
                c = furnaceEnderChest;
                if (c == null) furnaceEnderChest = c = furnaceCreateEnderChest();
            }
        }
        return c;
    }

    /** 호환 모듈 전용 — 이 플레이어의 엔더 상자 칸을 만든다(서버 하위 클래스가 고른다). */
    protected net.minecraft.world.inventory.PlayerEnderChestContainer furnaceCreateEnderChest() {
        return new net.minecraft.world.inventory.PlayerEnderChestContainer(this);
    }

    @Override
    public CraftHumanEntity getBukkitEntity() { return (CraftHumanEntity) super.getBukkitEntity(); }

    /** 바닐라 Player#isSecondaryUseActive: 웅크리고 있는가(isShiftKeyDown — 서버에서는 Bukkit isSneaking 과 같은 값). */
    public boolean isSecondaryUseActive() {
        return getBukkitEntity() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp && cp.isSneaking();
    }

    /** 바닐라 {@code Player#isCreative}: 크리에이티브 모드인가(스펙테이터는 아니다). */
    public boolean isCreative() { return getBukkitEntity().getGameMode() == org.bukkit.GameMode.CREATIVE; }

    /** 바닐라 hasPermissions(단계): 권한 단계가 그 이상인가(op 단계). */
    public boolean hasPermissions(int level) {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Player#hasPermissions");
        return furnaceLook("Player#hasPermissions").permissionLevel() >= level;
    }

    /** 바닐라: 관리자 블록(명령 블록 등)을 쓸 수 있는가 — 즉시 짓기(크리에이티브)이고 권한 수준 2 이상. */
    public boolean canUseGameMasterBlocks() {
        boolean instabuild = this instanceof net.minecraft.server.level.ServerPlayer sp ? sp.getAbilities().instabuild : isCreative();
        return instabuild && hasPermissions(2);
    }

    /** 바닐라 {@code Player#getFoodData}: 이 플레이어의 허기·포화·소모(서버 값을 보는 보기). */
    public net.minecraft.world.food.FoodData getFoodData() { return new net.minecraft.world.food.FoodData(this); }

    /** 바닐라: 스코어보드에서 쓰는 이름 = 플레이어 이름. */
    public String getScoreboardName() { return getBukkitEntity().getName(); }

    /** 바닐라 Player#getName: 게임 프로필 이름 글자. */
    public net.minecraft.network.chat.Component getName() { return net.minecraft.network.chat.Component.literal(getGameProfile().getName()); }

    /** 바닐라 Player#isSwimming: 날거나 관전 중이 아닐 때만 공유 플래그 4. */
    @Override
    public boolean isSwimming() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Player#isSwimming");
        var l = furnaceLook("Player#isSwimming");
        return !l.flying() && !l.spectator() && (l.sharedFlags() & 1 << 4) != 0;
    }

    /** 바닐라 Entity#onGround: 서버 플레이어의 땅 닿음(마지막 이동 패킷·물리 결과). Entity 쪽은 이식 줄(kind=entity)이라 플레이어를 거절하므로 여기서 덮는다. */
    public boolean onGround() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "Player#onGround");
        return getBukkitEntity() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp && cp.furnaceHandle().onGround();
    }

    /** 바닐라: 플레이어 프로필(authlib 이 없으면 null). */
    public com.mojang.authlib.GameProfile getGameProfile() {
        if (furnaceBukkitRaw() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp && gameProfile != null) {
            var now = cp.furnaceHandle().profile();   // ServerPlayer.gameProfile 은 setPlayerProfile 이 바꾼다 — 바뀌었으면 필드도 새 값으로
            if (!now.equals(gameProfileOf)) {
                gameProfile = org.domi.furnace.compat.nms.Profiles.of(cp.furnaceHandle());
                gameProfileOf = now;
            }
        }
        return gameProfile;
    }

    // ------------------------------------------------------------------ 월드 밖 플레이어의 제 상태(플러그인 NPC — FancyNpcs, 저장 파일을 비추는 객체 — InvSee++)

    /** 월드 밖 플레이어의 칸: 처음 꺼낼 때 서버 플레이어의 처음 값으로 만들고 그 뒤로는 이 객체가 정답이다(바닐라 SynchedEntityData 그대로). */
    private volatile net.minecraft.network.syncher.SynchedEntityData furnaceOwnData;
    /** setYHeadRot 로 정한 머리 각도. 정하지 않았으면 null(서버 플레이어의 값). */
    private volatile Float furnaceOwnYHeadRot;

    @Override
    protected net.minecraft.network.syncher.SynchedEntityData furnaceOwnData() {
        if (!furnaceOutsideWorld()) return null;
        var d = furnaceOwnData;
        if (d != null) return d;
        var watched = org.domi.furnace.compat.nms.NmsChunks.bridge().watchEntityData(furnacePlayer());
        synchronized (this) {
            if (furnaceOwnData == null) furnaceOwnData = org.domi.furnace.compat.nms.NmsEntityData.own(this, "minecraft:player", watched.slots());
            return furnaceOwnData;
        }
    }

    /**
     * 바닐라 {@code attack}: 서버의 근접 공격이 한다(이벤트·쿨다운·휩쓸기·마법 부여까지 접속 플레이어가 때릴 때와 같은 길 — Bukkit {@code LivingEntity#attack} 과 같다).
     * 월드에 없는 플레이어는 때리는 쪽 상태가 서버에 없어 던진다.
     */
    public void attack(net.minecraft.world.entity.Entity target) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "Player#attack");
        if (furnaceOutsideWorld()) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Player#attack", "a player outside the world cannot attack");
        getBukkitEntity().attack(target.getBukkitEntity());
    }

    /**
     * 바닐라 필드 쓰기: 자리·방향은 서버의 월드 밖 플레이어에({@code getBukkitEntity().getLocation()} 도 같이 본다), 표시 값은 제 칸에 쓴다.
     * Paper 처럼 어느 스레드에서든 되고 아무에게도 보내지 않는다(보여 주려면 플러그인이 패킷을 만든다).
     */
    @Override
    protected boolean furnaceOwnEdit(org.domi.furnace.api.internal.ChunkInternals.EntityEdit op) {
        if (!furnaceOutsideWorld()) return false;
        switch (op) {
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPos p -> furnaceOwnMove(p.x(), p.y(), p.z(), getYRot(), getXRot());
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPosRaw p -> furnaceOwnMove(p.x(), p.y(), p.z(), getYRot(), getXRot());
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetRot r -> furnaceOwnMove(getX(), getY(), getZ(),
                    r.yRot() != null ? r.yRot() : getYRot(), r.xRot() != null ? r.xRot() : getXRot());
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportTo t -> furnaceOwnMove(t.x(), t.y(), t.z(), getYRot(), getXRot());
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.TeleportSameLevel t ->
                    furnaceOwnMove(t.x(), t.y(), t.z(), t.yRot(), Math.clamp(t.xRot(), -90.0F, 90.0F));
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetYHeadRot h -> furnaceOwnYHeadRot = h.yHeadRot();
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetFlag f -> {
                // 열거형 switch 는 쓰지 않는다: 컴파일러가 만드는 Player$1 이 바닐라의 익명 클래스 이름과 겹친다(서명 관문)
                var flag = f.flag();
                if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.ON_FIRE) furnaceOwnFlag(0, f.value());
                else if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.INVISIBLE) furnaceOwnFlag(5, f.value());
                else if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.GLOWING_TAG) furnaceOwnFlag(6, f.value());
                else if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.CUSTOM_NAME_VISIBLE) furnaceOwnSet(3, f.value());
                else if (flag == org.domi.furnace.api.internal.ChunkInternals.EntityFlag.SILENT) furnaceOwnSet(4, f.value());
                // ON_GROUND: 읽는 NMS 멤버가 없다
            }
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetCustomName n -> furnaceOwnSet(2,
                    java.util.Optional.ofNullable(n.name() == null ? null : net.minecraft.network.chat.Component.fromFurnace(n.name())));
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetPose p -> {
                var pose = net.minecraft.world.entity.Pose.values()[p.pose()];
                if (furnaceOwnData().furnaceItem(6).getValue() == pose) return true;
                // Paper Entity#setPose: 바뀔 때 EntityPoseChangeEvent 뒤에 칸을 쓴다
                org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.entity.EntityPoseChangeEvent(getBukkitEntity(),
                        org.bukkit.entity.Pose.values()[p.pose()]));
                furnaceOwnSet(6, pose);
            }
            case org.domi.furnace.api.internal.ChunkInternals.EntityEdit.SetTicksFrozen t -> furnaceOwnSet(7, t.ticks());
            default -> {
                return false;
            }
        }
        return true;
    }

    private void furnaceOwnMove(double x, double y, double z, float yRot, float xRot) {
        org.domi.furnace.compat.nms.NmsChunks.bridge().moveDetachedPlayer(furnacePlayer(), x, y, z, yRot, xRot);
    }

    @SuppressWarnings("unchecked")
    private void furnaceOwnSet(int slot, Object value) {
        var data = furnaceOwnData();
        data.set((net.minecraft.network.syncher.EntityDataAccessor<Object>) data.furnaceItem(slot).getAccessor(), value);
    }

    private void furnaceOwnFlag(int bit, boolean value) {
        byte flags = org.domi.furnace.compat.nms.NmsEntityData.sharedFlags(furnaceOwnData());
        furnaceOwnSet(0, (byte) (value ? flags | 1 << bit : flags & ~(1 << bit)));
    }

    @Override
    public float getYHeadRot() {
        Float own = furnaceOwnYHeadRot;
        return own != null ? own : super.getYHeadRot();
    }

    // ------------------------------------------------------------------ 저장 꼴 읽기·쓰기(월드 밖 플레이어 — docs/compat/offline-players-2026-12-22.md)

    private org.domi.furnace.api.entity.Player furnacePlayer() { return (org.domi.furnace.api.entity.Player) furnaceBukkitRaw().furnaceHandle(); }

    /** 파일에서 읽은 직후의 저장 꼴(읽은 적 없으면 null) — 저장할 때 달라진 키만 파일에 옮긴다. */
    private volatile net.minecraft.nbt.CompoundTag furnaceFileBase;

    public net.minecraft.nbt.CompoundTag furnaceFileBase() { return furnaceFileBase; }

    public void furnaceFileBase(net.minecraft.nbt.CompoundTag base) { furnaceFileBase = base; }

    /** 호환 모듈 전용 — 재정의를 거치지 않은 이 객체의 저장 꼴 전부(CraftBukkit·Paper 묶음까지). */
    public net.minecraft.nbt.CompoundTag furnaceSaveTag() {
        var out = furnaceOwnSaveTag();
        if (this instanceof net.minecraft.server.level.ServerPlayer) {
            var extra = net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.compat.nms.NmsPlayerFiles.port().extraData(furnacePlayer()));
            for (String k : extra.keySet()) out.put(k, extra.get(k));
        }
        return out;
    }

    private net.minecraft.nbt.CompoundTag furnaceOwnSaveTag() {
        var inv = getInventory();
        var chest = getEnderChestInventory();
        var items = new org.domi.furnace.api.item.ItemStack[inv.getContainerSize()];
        for (int i = 0; i < items.length; i++) items[i] = inv.getItem(i).furnaceValue();
        var ender = new org.domi.furnace.api.item.ItemStack[chest.getContainerSize()];
        for (int i = 0; i < ender.length; i++) ender[i] = chest.getItem(i).furnaceValue();
        return net.minecraft.nbt.CompoundTag.fromFurnace(org.domi.furnace.compat.nms.NmsPlayerFiles.port().save(furnacePlayer(),
                new org.domi.furnace.api.internal.port.PlayerFilePort.Items(items, ender, inv.getSelectedSlot())));
    }

    /** 바닐라 Entity.load: 자리·방향·불·태그 → {@link #readAdditionalSaveData}(가상). */
    @Override
    protected void furnaceOutsideLoad(net.minecraft.nbt.CompoundTag tag) {
        org.domi.furnace.compat.nms.NmsPlayerFiles.port().loadEntity(furnacePlayer(), tag.furnace());
        readAdditionalSaveData(org.domi.furnace.compat.nms.NmsValueIo.input(level().registryAccess(), tag));
    }

    /** 바닐라 Entity.saveWithoutId → {@link #addAdditionalSaveData}(가상). 서버는 엔티티 몫과 플레이어 몫을 한 번에 만들므로 모두 거기서 넣는다. */
    @Override
    protected net.minecraft.nbt.CompoundTag furnaceOutsideSave(net.minecraft.nbt.CompoundTag tag) {
        var own = org.domi.furnace.compat.nms.NmsValueIo.collect(level().registryAccess(), this::addAdditionalSaveData);
        for (String k : own.keySet()) tag.put(k, own.get(k));
        return tag;
    }

    /** 바닐라 {@code Player#readAdditionalSaveData}: 월드 밖 플레이어는 칸·체력·경험치 등을 태그에서 읽는다. 접속한 플레이어는 서버 플레이어가 읽는다. */
    public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        if (!furnaceOutsideWorld()) {
            furnaceReadAdditional(input);
            return;
        }
        var tag = org.domi.furnace.compat.nms.NmsValueIo.tag(input);
        var port = org.domi.furnace.compat.nms.NmsPlayerFiles.port();
        var root = tag.furnace();
        port.loadAdditional(furnacePlayer(), root);
        var items = port.readItems(root);
        var inv = getInventory();
        for (int i = 0; i < items.inventory().length; i++) inv.setItem(i, furnaceStack(items.inventory()[i]));
        inv.setSelectedSlot(items.selected());
        var chest = getEnderChestInventory();
        for (int i = 0; i < items.enderChest().length; i++) chest.setItem(i, furnaceStack(items.enderChest()[i]));
    }

    private static net.minecraft.world.item.ItemStack furnaceStack(org.domi.furnace.api.item.ItemStack s) {
        return s == null || s.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(s, s.amount());
    }

    /** 바닐라 {@code Player#addAdditionalSaveData}: 월드 밖 플레이어의 저장 꼴을 tag 에 넣는다. 접속한 플레이어는 서버 플레이어가 적는 키를 넣는다. */
    public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        if (!furnaceOutsideWorld()) {
            furnaceAddAdditional(output);
            return;
        }
        var own = furnaceOwnSaveTag();
        org.domi.furnace.compat.nms.NmsValueIo.write(output, own);
    }
}

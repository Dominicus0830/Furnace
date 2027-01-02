package org.bukkit.craftbukkit.entity;

import java.util.Set;
import org.bukkit.entity.HumanEntity;
import org.bukkit.permissions.PermissibleBase;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.Plugin;

/**
 * CraftBukkit 계층을 맞추는 칸(사람 모양 엔티티). Furnace 에서 사람 모양은 플레이어뿐이라 대부분 구현은 {@link CraftPlayer} 에 있다.
 * 권한은 CraftBukkit 처럼 {@code perm} 필드의 {@link PermissibleBase} 에 맡긴다 — 권한 플러그인(LuckPerms 등)이 리플렉션으로
 * 이 필드를 자기 PermissibleBase 하위 클래스로 바꾼다(필드 이름·종류를 바꾸지 말 것).
 */
public class CraftHumanEntity extends CraftLivingEntity implements HumanEntity {

    /** Paper CraftHumanEntity: 장비는 인벤토리. */
    @Override
    public org.bukkit.inventory.EntityEquipment getEquipment() { return (org.bukkit.inventory.EntityEquipment) getInventory(); }


    protected final PermissibleBase perm;

    /** 호환 모듈 전용. */
    public CraftHumanEntity(org.domi.furnace.api.entity.LivingEntity handle) {
        super(handle);
        this.perm = new PermissibleBase(this);
    }

    /**
     * Paper {@code CraftHumanEntity(server, entity)}: 플러그인이 만든 NMS 플레이어 객체({@code new Player(level, pos, yaw, profile)} 의 하위 클래스)의
     * Bukkit 쪽을 플러그인 하위 클래스로 만든다. 상태는 그 객체와 같은 것을 본다.
     */
    public CraftHumanEntity(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.player.Player entity) {
        super(server, entity);
        this.perm = new PermissibleBase(this);
    }

    /** Paper CraftHumanEntity.setHandle: NMS 플레이어를 바꾸면 인벤토리도 그 객체 것을 본다. */
    public void setHandle(net.minecraft.world.entity.player.Player entity) {
        furnaceShim(entity);
        nmsInventory = null;
        nmsEnderChest = null;
    }

    /** 이 객체의 NMS 플레이어가 어느 월드에도 없는, 플러그인이 만든 객체인가 — 칸·창이 서버가 아니라 그 객체에 있다. */
    protected final boolean furnaceOutsideWorld() {
        var e = peekHandle();
        return e != null && e.furnaceOutsideWorld();
    }

    // ---- 칸·창: 사람 모양 엔티티의 공통(접속한 플레이어는 CraftPlayer 가 서버 것으로 덮는다)

    private org.bukkit.craftbukkit.inventory.CraftInventoryPlayer nmsInventory;
    private org.bukkit.craftbukkit.inventory.CraftInventory nmsEnderChest;
    private org.bukkit.GameMode mode;

    @Override
    public org.bukkit.inventory.PlayerInventory getInventory() {
        var i = nmsInventory;
        if (i == null) nmsInventory = i = new org.bukkit.craftbukkit.inventory.CraftInventoryPlayer(getHandle().getInventory());
        return i;
    }

    @Override
    public org.bukkit.inventory.Inventory getEnderChest() {
        var e = nmsEnderChest;
        if (e == null) nmsEnderChest = e = new org.bukkit.craftbukkit.inventory.CraftInventory(
                new org.domi.furnace.compat.nms.NmsContainerInventory(getHandle().getEnderChestInventory()),
                org.bukkit.event.inventory.InventoryType.ENDER_CHEST, () -> this);
        return e;
    }

    @Override
    public org.bukkit.inventory.ItemStack getItemInHand() { return getInventory().getItemInHand(); }

    @Override
    public void setItemInHand(org.bukkit.inventory.ItemStack item) { getInventory().setItemInHand(item); }

    @Override
    public org.bukkit.inventory.InventoryView getOpenInventory() {
        return org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(getHandle()).getBukkitView();
    }

    /** Paper: 접속한 플레이어가 아니면 열 화면이 없어 null. */
    @Override
    public org.bukkit.inventory.InventoryView openInventory(org.bukkit.inventory.Inventory inventory) { return null; }

    @Override
    public void openInventory(org.bukkit.inventory.InventoryView view) {}

    @Override
    public org.bukkit.inventory.InventoryView openMerchant(org.bukkit.entity.Villager trader, boolean force) { return null; }

    @Override
    public org.bukkit.inventory.InventoryView openMerchant(org.bukkit.inventory.Merchant merchant, boolean force) { return null; }

    /** 바닐라 Player.closeContainer: 창을 인벤토리 창으로 되돌린다. */
    @Override
    public void closeInventory() {
        var e = getHandle();
        org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(e, org.domi.furnace.compat.nms.NmsEntityFields.inventoryMenu(e));
    }

    /** Paper 는 이 객체를 CraftPlayer 로 캐스트한다 — 접속한 플레이어만 표지판을 연다. */
    @Override
    public void openSign(org.bukkit.block.Sign sign, org.bukkit.block.sign.Side side) { ((CraftPlayer) this).openSign(sign, side); }

    @Override
    public org.bukkit.GameMode getGameMode() { return mode != null ? mode : org.bukkit.Bukkit.getDefaultGameMode(); }

    @Override
    public void setGameMode(org.bukkit.GameMode mode) {
        if (mode == null) throw new IllegalArgumentException("GameMode cannot be null");
        this.mode = mode;
    }

    @Override
    public int getExpToLevel() { return human().xpNeededForNextLevel(); }

    @Override
    public int getFoodLevel() { return human().foodLevel(); }

    @Override
    public void setFoodLevel(int value) { human().setFoodLevel(value); }

    @Override
    public String getName() { return human().name(); }

    /** 호환 모듈 전용 — 지금 끼워진 권한 계산 객체(권한 플러그인이 바꿨을 수 있다). */
    public PermissibleBase permissible() { return perm; }

    /** Paper CraftHumanEntity#getPotentialBedLocation: 리스폰 지점 칸 그대로(블록은 보지 않는다), 그 차원이 없으면 null. */
    @Override
    public org.bukkit.Location getPotentialBedLocation() {
        if (!(furnaceHandle() instanceof org.domi.furnace.api.entity.Player fp)) return null;
        var rp = fp.respawnPoint();
        if (rp == null) return null;
        org.bukkit.World w = org.domi.furnace.compat.paper.Compat.world(rp.dimension());
        return w == null ? null : new org.bukkit.Location(w, rp.x(), rp.y(), rp.z());
    }

    // ---- Paper CraftHumanEntity: 바닐라 Player 필드 그대로(허기·회복 주기·씨앗·잠·공격 충전·손·재사용 대기·죽은 곳)

    /** 호환 모듈 전용 — 이 플레이어의 서버 인벤토리. */
    public org.domi.furnace.api.inventory.Inventory furnaceInventory() { return human().inventory(); }

    private org.domi.furnace.api.entity.Player human() { return (org.domi.furnace.api.entity.Player) furnaceHandle(); }

    @Override
    public float getSaturation() { return human().saturation(); }

    @Override
    public void setSaturation(float value) { human().setSaturation(value); }

    @Override
    public float getExhaustion() { return human().exhaustion(); }

    @Override
    public void setExhaustion(float value) { human().setExhaustion(value); }

    @Override
    public int getSaturatedRegenRate() { return human().saturatedRegenRate(); }

    @Override
    public void setSaturatedRegenRate(int ticks) { human().setSaturatedRegenRate(ticks); }

    @Override
    public int getUnsaturatedRegenRate() { return human().unsaturatedRegenRate(); }

    @Override
    public void setUnsaturatedRegenRate(int ticks) { human().setUnsaturatedRegenRate(ticks); }

    @Override
    public int getStarvationRate() { return human().starvationRate(); }

    @Override
    public void setStarvationRate(int ticks) { human().setStarvationRate(ticks); }

    @Override
    public int getEnchantmentSeed() { return human().enchantmentSeed(); }

    @Override
    public void setEnchantmentSeed(int seed) { human().setEnchantmentSeed(seed); }

    @Override
    public int getSleepTicks() { return human().sleepTicks(); }

    /** 바닐라 isSleepingLongEnough: 자고 있고 100 틱 이상. */
    @Override
    public boolean isDeeplySleeping() { return human().sleepingPos().isPresent() && human().sleepTicks() >= 100; }

    @Override
    public org.bukkit.Location getBedLocation() {
        var bed = human().sleepingPos();
        if (bed.isEmpty()) throw new IllegalStateException("Not sleeping");
        return new org.bukkit.Location(getWorld(), bed.get().x(), bed.get().y(), bed.get().z());
    }

    @Override
    public float getAttackCooldown() { return human().attackStrengthScale(0.5F); }

    @Override
    public org.bukkit.inventory.MainHand getMainHand() {
        return human().leftHanded() ? org.bukkit.inventory.MainHand.LEFT : org.bukkit.inventory.MainHand.RIGHT;
    }

    @Override
    public boolean isBlocking() { return human().blocking(); }

    @Override
    public boolean hasCooldown(org.bukkit.Material material) { return getCooldown(material) > 0; }

    /** Paper: 남은 틱(끝 − 지금, 0 미만이면 0). */
    @Override
    public int getCooldown(org.bukkit.Material material) { return human().itemCooldown(cooldownItem(material)); }

    @Override
    public void setCooldown(org.bukkit.Material material, int ticks) {
        String key = cooldownItem(material);
        if (ticks < 0) throw new IllegalArgumentException("Cannot have negative cooldown");
        // Paper ServerItemCooldowns.addCooldown: PlayerItemCooldownEvent 를 먼저 부르고, 취소면 걸지 않으며 바뀐 틱으로 건다
        if (this instanceof org.bukkit.entity.Player player) {
            var event = new io.papermc.paper.event.player.PlayerItemCooldownEvent(player, material, material.getKey(), ticks);
            if (!event.callEvent()) return;
            ticks = event.getCooldown();
        }
        human().setItemCooldown(key, ticks);
    }

    @Override
    public boolean hasCooldown(org.bukkit.inventory.ItemStack item) {
        com.google.common.base.Preconditions.checkArgument(item != null, "Material cannot be null");
        return getCooldown(item) > 0;
    }

    @Override
    public int getCooldown(org.bukkit.inventory.ItemStack item) {
        com.google.common.base.Preconditions.checkArgument(item != null, "Material cannot be null");
        return human().groupCooldown(human().cooldownGroup(org.domi.furnace.compat.paper.CompatItems.toFurnace(item)));
    }

    @Override
    public void setCooldown(org.bukkit.inventory.ItemStack item, int ticks) {
        com.google.common.base.Preconditions.checkArgument(item != null, "Material cannot be null");
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "Cannot have negative cooldown");
        String group = human().cooldownGroup(org.domi.furnace.compat.paper.CompatItems.toFurnace(item));
        if (this instanceof org.bukkit.entity.Player player) {
            var event = new io.papermc.paper.event.player.PlayerItemCooldownEvent(player, item.getType(), org.bukkit.NamespacedKey.fromString(group), ticks);
            if (!event.callEvent()) return;
            ticks = event.getCooldown();
        }
        human().setGroupCooldown(group, ticks);
    }

    private static String cooldownItem(org.bukkit.Material material) {
        if (material == null) throw new IllegalArgumentException("Material cannot be null");
        if (!material.isItem()) throw new IllegalArgumentException("Material " + material + " is not an item");
        return material.getKey().toString();
    }

    @Override
    public org.bukkit.Location getLastDeathLocation() {
        return human().lastDeathLocation().map(org.domi.furnace.compat.paper.Compat::location).orElse(null);
    }

    @Override
    public void setLastDeathLocation(org.bukkit.Location location) {
        human().setLastDeathLocation(location == null ? null : org.domi.furnace.compat.paper.Compat.location(location));
    }

    @Override
    public net.minecraft.world.entity.player.Player getHandle() { return (net.minecraft.world.entity.player.Player) super.getHandle(); }

    @Override
    public boolean isPermissionSet(String name) { return perm.isPermissionSet(name); }

    @Override
    public boolean isPermissionSet(Permission perm) { return this.perm.isPermissionSet(perm); }

    @Override
    public boolean hasPermission(String name) { return perm.hasPermission(name); }

    @Override
    public boolean hasPermission(Permission perm) { return this.perm.hasPermission(perm); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, String name, boolean value) { return perm.addAttachment(plugin, name, value); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin) { return perm.addAttachment(plugin); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, String name, boolean value, int ticks) { return perm.addAttachment(plugin, name, value, ticks); }

    @Override
    public PermissionAttachment addAttachment(Plugin plugin, int ticks) { return perm.addAttachment(plugin, ticks); }

    @Override
    public void removeAttachment(PermissionAttachment attachment) { perm.removeAttachment(attachment); }

    @Override
    public void recalculatePermissions() { perm.recalculatePermissions(); }

    // ---- Paper CraftHumanEntity: 커서 아이템·블록 작업 창 열기

    /** Paper getItemOnCursor: 열린 창(없으면 인벤토리 창)의 커서. */
    @Override
    public org.bukkit.inventory.ItemStack getItemOnCursor() {
        return org.bukkit.craftbukkit.inventory.CraftItemStack.furnaceMirror(new org.domi.furnace.compat.paper.CursorSlot(human()));   // 거울: 고치면 커서가 바뀐다
    }

    /** Paper setItemOnCursor: 커서를 바꾸고 바로 클라이언트에 보낸다(CraftBukkit 은 넣은 사본을 쓴다). */
    @Override
    public void setItemOnCursor(org.bukkit.inventory.ItemStack item) {
        human().setCursorItem(org.domi.furnace.compat.paper.CompatItems.toFurnace(item));
    }

    /**
     * Paper MenuType#create(..).open() 용: 그 종류의 바닐라 창을 내 자리에서 force 로, 준 제목으로 연다(블록이 없어도 된다).
     * 열리지 않으면(InventoryOpenEvent 가 막음) null. 연결 스레드에서 이뤄지므로 끝날 때까지 최대 10초 기다린다.
     */
    public org.bukkit.inventory.InventoryView furnaceOpenMenu(org.domi.furnace.api.menu.BlockMenu kind, net.kyori.adventure.text.Component title) {
        return furnaceOpenMenu(kind, getLocation(), true, title);
    }

    /** location 칸의 작업 창을 연다. force 면 그 블록이 없거나 멀어도 열린 채로 둔다. */
    public org.bukkit.inventory.InventoryView furnaceOpenMenu(org.domi.furnace.api.menu.BlockMenu kind, org.bukkit.Location location, boolean force,
            net.kyori.adventure.text.Component title) {
        boolean opened;
        try {
            opened = human().openBlockMenu(kind, location.getBlockX(), location.getBlockY(), location.getBlockZ(), force,
                    title == null ? null : org.domi.furnace.compat.paper.AdventureBridge.text(title)).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("opening the " + kind + " window did not finish in time", e);
        }
        return opened ? getOpenInventory() : null;
    }

    @Override
    public org.bukkit.inventory.InventoryView openWorkbench(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.CRAFTING_TABLE, org.domi.furnace.api.menu.BlockMenu.CRAFTING_TABLE);
    }

    @Override
    public org.bukkit.inventory.InventoryView openEnchanting(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.ENCHANTING_TABLE, org.domi.furnace.api.menu.BlockMenu.ENCHANTING_TABLE);
    }

    @Override
    public org.bukkit.inventory.InventoryView openAnvil(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.ANVIL, org.domi.furnace.api.menu.BlockMenu.ANVIL);
    }

    @Override
    public org.bukkit.inventory.InventoryView openCartographyTable(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.CARTOGRAPHY_TABLE, org.domi.furnace.api.menu.BlockMenu.CARTOGRAPHY_TABLE);
    }

    @Override
    public org.bukkit.inventory.InventoryView openGrindstone(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.GRINDSTONE, org.domi.furnace.api.menu.BlockMenu.GRINDSTONE);
    }

    @Override
    public org.bukkit.inventory.InventoryView openLoom(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.LOOM, org.domi.furnace.api.menu.BlockMenu.LOOM);
    }

    @Override
    public org.bukkit.inventory.InventoryView openSmithingTable(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.SMITHING_TABLE, org.domi.furnace.api.menu.BlockMenu.SMITHING_TABLE);
    }

    @Override
    public org.bukkit.inventory.InventoryView openStonecutter(org.bukkit.Location location, boolean force) {
        return openBlockMenu(location, force, org.bukkit.Material.STONECUTTER, org.domi.furnace.api.menu.BlockMenu.STONECUTTER);
    }

    /**
     * Paper CraftHumanEntity.openInventory(location, force, material): location 이 null 이면 내 위치, force 가 아니면 그 칸의 블록이 정확히 material
     * 이 아닐 때 null(예: 금간 모루는 ANVIL 이 아니다). 열고 나면(InventoryOpenEvent 가 막으면 열리지 않고 지금 창 그대로) 지금 열린 창을 돌려준다.
     * Paper 는 같은 스레드에서 곧바로 열지만 Furnace 는 연결 스레드가 열기 때문에 끝날 때까지 최대 10초 기다린다.
     */
    private org.bukkit.inventory.InventoryView openBlockMenu(org.bukkit.Location location, boolean force, org.bukkit.Material material,
            org.domi.furnace.api.menu.BlockMenu kind) {
        if (location == null) location = getLocation();
        if (!force && location.getBlock().getType() != material) return null;
        // Paper openEnchanting: 그 자리에 이름 붙인 마법 부여대가 있으면 창 제목은 그 이름
        org.domi.furnace.api.text.Text title = null;
        if (kind == org.domi.furnace.api.menu.BlockMenu.ENCHANTING_TABLE && location.getBlock().getType() == material
                && location.getBlock().getState() instanceof org.bukkit.block.EnchantingTable table && table.customName() != null) {
            title = org.domi.furnace.compat.paper.AdventureBridge.text(table.customName());
        }
        try {
            human().openBlockMenu(kind, location.getBlockX(), location.getBlockY(), location.getBlockZ(), force, title).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("opening the " + kind + " window did not finish in time", e);
        }
        return getOpenInventory();
    }

    @Override
    public Set<PermissionAttachmentInfo> getEffectivePermissions() { return perm.getEffectivePermissions(); }

    @Override
    public org.bukkit.entity.FishHook getFishHook() {
        if (!(furnaceHandle() instanceof org.domi.furnace.api.entity.Player p)) return null;
        java.util.UUID id = p.fishHook();
        return id == null ? null : (org.bukkit.entity.FishHook) org.bukkit.Bukkit.getEntity(id);
    }

    /** 레시피 책은 플레이어만 있다. 아니면 null(Paper: 플레이어가 아닌 HumanEntity 는 0·거짓·빈 목록). */
    private org.domi.furnace.api.entity.Player recipePlayer() {
        return furnaceHandle() instanceof org.domi.furnace.api.entity.Player p ? p : null;
    }

    /** Paper 는 같은 스레드에서 곧바로 센다. Furnace 는 소유 스레드면 곧바로, 아니면 소유 스레드로 넘겨 결과를 기다린다(최대 10초). */
    private static int await(java.util.concurrent.CompletableFuture<Integer> f) {
        try {
            return f.isDone() ? f.join() : f.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (java.util.concurrent.CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("recipe update did not finish in time", e);
        }
    }

    private static java.util.List<String> recipeKeys(java.util.Collection<org.bukkit.NamespacedKey> keys) {
        java.util.List<String> out = new java.util.ArrayList<>(keys.size());
        for (org.bukkit.NamespacedKey k : keys) out.add(k.toString());
        return out;
    }

    private static <T> T awaitFuture(java.util.concurrent.CompletableFuture<T> f) {
        try {
            return f.isDone() ? f.join() : f.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("the update did not finish in time", e);
        }
    }

    @Override
    public boolean sleep(org.bukkit.Location location, boolean force) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(location.getWorld() != null, "Location needs to be in a world");
        com.google.common.base.Preconditions.checkArgument(location.getWorld().equals(getWorld()), "Cannot sleep across worlds");
        return awaitFuture(human().startSleepInBed(new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ()), force));
    }

    /** Paper getShoulderEntityLeft/Right: 어깨 NBT 로 월드 밖 엔티티를 만들어 돌려준다(비었거나 못 만들면 null). */
    private org.bukkit.entity.Entity shoulder(boolean left) {
        org.domi.furnace.api.nbt.NbtCompound nbt = human().shoulderEntity(left);
        if (nbt == null || nbt.isEmpty()) return null;
        var level = ((org.bukkit.craftbukkit.CraftWorld) getWorld()).getHandle();
        var made = net.minecraft.world.entity.EntityType.furnaceCreate(net.minecraft.nbt.CompoundTag.fromFurnace(nbt), level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        return made.isPresent() ? made.get().getBukkitEntity() : null;
    }

    /** Paper setShoulderEntityLeft/Right: 엔티티를 NBT 로 저장해 어깨에 두고 그 엔티티는 지운다(null 이면 비운다). */
    private void setShoulder(boolean left, org.bukkit.entity.Entity entity) {
        var tag = new net.minecraft.nbt.CompoundTag();
        if (entity != null) ((CraftEntity) entity).getHandle().furnaceSaveAsPassenger(tag);
        human().setShoulderEntity(left, tag.furnace());
        if (entity != null) entity.remove();
    }

    @Override
    public org.bukkit.entity.Entity getShoulderEntityLeft() { return shoulder(true); }

    @Override
    public org.bukkit.entity.Entity getShoulderEntityRight() { return shoulder(false); }

    @Override
    public void setShoulderEntityLeft(org.bukkit.entity.Entity entity) { setShoulder(true, entity); }

    @Override
    public void setShoulderEntityRight(org.bukkit.entity.Entity entity) { setShoulder(false, entity); }

    @Override
    public org.bukkit.entity.Entity releaseLeftShoulderEntity() { return release(true); }

    @Override
    public org.bukkit.entity.Entity releaseRightShoulderEntity() { return release(false); }

    private org.bukkit.entity.Entity release(boolean left) {
        if (human().shoulderEntity(left).isEmpty()) return null;
        var e = awaitFuture(human().releaseShoulderEntity(left));
        return e == null ? null : org.domi.furnace.compat.paper.Compat.entity(e);
    }

    @Override
    public boolean dropItem(boolean dropAll) {
        return awaitFuture(human().dropSelected(dropAll));
    }

    @Override
    public void wakeup(boolean setSpawnLocation) {
        com.google.common.base.Preconditions.checkState(isSleeping(), "Cannot wakeup if not sleeping");
        awaitFuture(human().wakeUp(setSpawnLocation));
    }

    @Override
    public boolean discoverRecipe(org.bukkit.NamespacedKey recipe) { return discoverRecipes(java.util.Arrays.asList(recipe)) != 0; }

    @Override
    public int discoverRecipes(java.util.Collection<org.bukkit.NamespacedKey> recipes) {
        var p = recipePlayer();
        return p == null ? 0 : await(p.discoverRecipes(recipeKeys(recipes)));
    }

    @Override
    public boolean undiscoverRecipe(org.bukkit.NamespacedKey recipe) { return undiscoverRecipes(java.util.Arrays.asList(recipe)) != 0; }

    @Override
    public int undiscoverRecipes(java.util.Collection<org.bukkit.NamespacedKey> recipes) {
        var p = recipePlayer();
        return p == null ? 0 : await(p.undiscoverRecipes(recipeKeys(recipes)));
    }

    @Override
    public boolean hasDiscoveredRecipe(org.bukkit.NamespacedKey recipe) {
        if (recipe == null) throw new IllegalArgumentException("recipe cannot be null");
        var p = recipePlayer();
        return p != null && p.hasDiscoveredRecipe(recipe.toString());
    }

    @Override
    public java.util.Set<org.bukkit.NamespacedKey> getDiscoveredRecipes() {
        java.util.Set<org.bukkit.NamespacedKey> out = new java.util.LinkedHashSet<>();
        var p = recipePlayer();
        if (p != null) for (String k : p.discoveredRecipes()) out.add(org.bukkit.NamespacedKey.fromString(k));
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override
    public boolean setWindowProperty(org.bukkit.inventory.InventoryView.Property prop, int value) { return false; }

    @Override
    @Deprecated
    public void setHurtDirection(float hurtDirection) { human().setHurtDirection(hurtDirection); }

    @Override
    public org.bukkit.entity.Firework fireworkBoost(org.bukkit.inventory.ItemStack fireworkItemStack) {
        com.google.common.base.Preconditions.checkArgument(fireworkItemStack != null, "fireworkItemStack must not be null");
        com.google.common.base.Preconditions.checkArgument(fireworkItemStack.getType() == org.bukkit.Material.FIREWORK_ROCKET, "fireworkItemStack must be of type %s", org.bukkit.Material.FIREWORK_ROCKET);
        return human().fireworkBoost(org.domi.furnace.compat.paper.CompatItems.toFurnace(fireworkItemStack))
                .map(e -> (org.bukkit.entity.Firework) org.domi.furnace.compat.paper.Compat.entity(e)).orElse(null);
    }

    @Override
    public void startRiptideAttack(int duration, float attackStrength, org.bukkit.inventory.ItemStack attackItem) {
        com.google.common.base.Preconditions.checkArgument(duration > 0, "Duration must be greater than 0");
        com.google.common.base.Preconditions.checkArgument(attackStrength >= 0, "Damage must not be negative");
        human().startSpinAttack(duration, attackStrength, org.domi.furnace.compat.paper.CompatItems.toFurnace(attackItem));
    }

    @Override
    public org.bukkit.entity.Item dropItem(int slot, int amount, boolean throwRandomly, java.util.function.Consumer<org.bukkit.entity.Item> entityOperation) {
        org.bukkit.inventory.PlayerInventory inventory = ((org.bukkit.entity.HumanEntity) this).getInventory();
        com.google.common.base.Preconditions.checkArgument(slot >= 0 && slot < inventory.getSize(), "Slot %s is not a valid inventory slot.", slot);
        return dropFromInventory(inventory.getItem(slot), left -> inventory.setItem(slot, left), amount, throwRandomly, entityOperation);
    }

    /** Paper internalDropItemFromInventory: 칸에서 amount 만큼 떼어 던진다(PlayerDropItemEvent 를 부른다). */
    private org.bukkit.entity.Item dropFromInventory(org.bukkit.inventory.ItemStack stack, java.util.function.Consumer<org.bukkit.inventory.ItemStack> write,
                                                     int amount, boolean throwRandomly, java.util.function.Consumer<org.bukkit.entity.Item> entityOperation) {
        if (stack == null || stack.isEmpty() || amount <= 0) return null;
        org.bukkit.inventory.ItemStack dropped = stack.clone();
        dropped.setAmount(Math.min(amount, stack.getAmount()));
        org.bukkit.inventory.ItemStack left = stack.clone();
        left.setAmount(stack.getAmount() - dropped.getAmount());
        write.accept(left);
        return throwItem(dropped, throwRandomly, true, entityOperation);
    }

    private org.bukkit.entity.Item throwItem(org.bukkit.inventory.ItemStack stack, boolean throwRandomly, boolean callEvent,
                                             java.util.function.Consumer<org.bukkit.entity.Item> entityOperation) {
        return (org.bukkit.entity.Item) org.domi.furnace.compat.paper.Compat.entity(awaitFuture(human().dropItem(
                org.domi.furnace.compat.paper.CompatItems.toFurnace(stack), throwRandomly, true, callEvent,
                entityOperation == null ? null : e -> entityOperation.accept((org.bukkit.entity.Item) org.domi.furnace.compat.paper.Compat.entity(e)))));
    }

    @Override
    public org.bukkit.entity.Item dropItem(org.bukkit.inventory.EquipmentSlot slot, int amount, boolean throwRandomly, java.util.function.Consumer<org.bukkit.entity.Item> entityOperation) {
        org.bukkit.inventory.PlayerInventory inventory = ((org.bukkit.entity.HumanEntity) this).getInventory();
        return dropFromInventory(inventory.getItem(slot), left -> inventory.setItem(slot, left), amount, throwRandomly, entityOperation);
    }

    @Override
    public org.bukkit.entity.Item dropItem(org.bukkit.inventory.ItemStack itemStack, boolean throwRandomly, java.util.function.Consumer<org.bukkit.entity.Item> entityOperation) {
        com.google.common.base.Preconditions.checkArgument(itemStack != null, "Cannot drop a null itemstack");
        if (itemStack.isEmpty()) return null;
        return throwItem(itemStack, throwRandomly, false, entityOperation);   // Paper 도 이 길은 PlayerDropItemEvent 를 부르지 않는다
    }

    /** Paper: 플레이어의 부활 지점을 확인 없이 그대로(없으면 null). */
    @Override
    public org.bukkit.Location getPotentialRespawnLocation() { return ((org.bukkit.entity.Player) this).getRespawnLocation(); }
}

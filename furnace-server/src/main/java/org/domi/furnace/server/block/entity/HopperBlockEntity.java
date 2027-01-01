// 바닐라 HopperBlockEntity(1.21.1): 5칸 용기. 틱마다 쿨다운을 줄이고, 0 이 되면 켜져 있을 때 먼저 바라보는 쪽 용기로 하나 내보내고(ejectItems)
// 위의 용기·아이템 엔티티에서 하나 빨아들인다(suckInItems). 무엇이든 옮겼으면 쿨다운 8, setChanged(비교기). 빈 깔때기로 넣으면 받는 깔때기에
// 쿨다운 8(같은 틱에 먼저 돈 깔때기에서 받으면 7). 위에 떨어진 아이템 엔티티는 entityInside 로도 빨아들인다.
// 용기 찾기(getContainerAt): 블록 엔티티 용기(상자는 겹상자로), 없으면 그 칸 가운데 1×1×1 안의 용기 엔티티 중 레벨 난수로 하나.
// 면별 규칙(WorldlyContainer): 화로·용광로·훈연기, 양조기, 셜커 상자. 쌓기는 아이템 최대 수량(용기 99 제한은 깔때기 setItem 의 limitSize).
// 퇴비통은 WorldlyContainerHolder(칸 상태별 임시 용기), 주크박스·조각된 책장은 칸 규칙이 있는 Container.
//   용기 엔티티의 전리품 표는 풀지 않는다(바닐라는 칸을 읽을 때 푼다).
package org.domi.furnace.server.block.entity;

import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.ContainerEntity;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.menu.Stacks;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.HopperBlockEntity")
public class HopperBlockEntity extends ContainerBlockEntity implements Hopper {
    /** 바닐라 쉬는 틱(furnace.yml hoppers.transfer-ticks 의 기본값). */
    public static final int MOVE_ITEM_SPEED = 8;
    public static final int HOPPER_CONTAINER_SIZE = 5;
    /** Hopper.SUCK_AABB = Block.box(0, 11, 0, 16, 32, 16). */
    public static final AABB SUCK_AABB = new AABB(0.0, 11.0 / 16.0, 0.0, 1.0, 2.0, 1.0);

    /** 다음 옮기기까지 남은 틱(바닐라 cooldownTime, 기본 -1). */
    public int cooldownTime = -1;
    /** 마지막으로 틱을 받은 게임 시간(저장 안 함). */
    public long tickedGameTime;

    public HopperBlockEntity(Pos pos, int state) { super("minecraft:hopper", pos, state, HOPPER_CONTAINER_SIZE); }

    @Override public boolean isValid(int state) { return B.is(state, "hopper"); }

    @Override public String defaultTitleKey() { return "container.hopper"; }


    @Override protected boolean randomizable() { return true; }

    @Override public boolean ticking() { return true; }

    @Override
    public void load(NbtCompound tag) {
        super.load(tag);
        cooldownTime = tag.contains("TransferCooldown") ? tag.getIntOr0("TransferCooldown") : -1;
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        super.saveAdditional(tag);
        tag.putInt("TransferCooldown", cooldownTime);
    }

    // ------------------------------------------------------------------ Hopper(깔때기·깔때기 수레 공통)

    @Override public double levelX() { return pos.x() + 0.5; }

    @Override public double levelY() { return pos.y() + 0.5; }

    @Override public double levelZ() { return pos.z() + 0.5; }

    @Override public boolean isGridAligned() { return true; }

    private BlockInv invView;

    /** 깔때기 자신을 Inv 로 본 것. BlockInv 는 (레벨, 블록 엔티티)만 가진 얇은 겉이라 레벨이 같으면 재사용한다(X1: 틱마다 새로 만들지 않는다). */
    @Override
    public Inv hopperInv(BlockLevel level) {
        BlockInv v = invView;
        if (v == null || v.level != level) invView = v = new BlockInv(level, this);
        return v;
    }

    private void setCooldown(int t) { cooldownTime = t; }

    private boolean isOnCooldown() { return cooldownTime > 0; }

    private boolean isOnCustomCooldown(int transfer) { return cooldownTime > transfer; }

    private static int transferTicks(BlockLevel level) { return level.game().i(GameKeys.HOPPER_TRANSFER); }

    private static int amount(BlockLevel level) { return level.game().i(GameKeys.HOPPER_AMOUNT); }

    // ------------------------------------------------------------------ 틱

    private static final org.domi.furnace.server.block.Prop FACING = B.prop("facing"), ENABLED = B.prop("enabled");
    private static final int HOPPER = B.id("hopper");

    /** facing 값 번호 → 방향(Dir) 표. 값 목록에서 한 번 만든다. */
    private static final int[] FACING_DIR;
    static {
        String[] vs = FACING.values(B.defaultState("hopper"));
        FACING_DIR = new int[vs.length];
        for (int i = 0; i < vs.length; i++) FACING_DIR[i] = Dir.byName(vs[i]);
    }

    private int facing(int state) { return FACING_DIR[FACING.get(state)]; }

    private static boolean enabled(int state) { return ENABLED.is(state); }

    /** pushItemsTick. */
    @Override
    public void tick(BlockLevel level) {
        cooldownTime--;
        tickedGameTime = level.gameTime();
        if (!isOnCooldown()) {
            setCooldown(0);
            Inv self = hopperInv(level);
            if (!tryMoveItems(level, self, null) && !isOnCooldown()) {
                int check = level.game().i(GameKeys.HOPPER_CHECK);   // Spigot hopper-check: 옮길 것이 없었으면 이만큼 쉰다(1 이면 매 틱)
                if (check > 1) setCooldown(check);
            }
        }
    }

    /** tryMoveItems: 쿨다운이 아니고 켜져 있으면 내보내기 → 빨아들이기. 옮겼으면 쿨다운 8 과 setChanged. */
    private boolean tryMoveItems(BlockLevel level, Inv self, ItemEntity suckThis) {
        int state = level.getBlockState(pos);
        if (!isOnCooldown() && B.is(state, HOPPER) && enabled(state)) {
            boolean moved = false;
            if (!self.isEmpty()) moved = ejectItems(level, state, self);
            if (!inventoryFull()) moved |= suckThis != null ? addItem(self, suckThis, levelX(), levelY(), levelZ()) : suckInItems(level, this);
            if (moved) {
                setCooldown(transferTicks(level));
                setChanged(level);
                return true;
            }
        }
        return false;
    }

    private boolean inventoryFull() {
        for (ItemStack s : items) if (s.isEmpty() || s.count() != ItemStackCodecs.maxStackSize(s)) return false;
        return true;
    }

    /** ejectItems: 바라보는 쪽 용기가 그 면에서 꽉 차지 않았으면 칸 순서대로 하나씩 넣어 본다. */
    private boolean ejectItems(BlockLevel level, int state, Inv self) {
        int facing = facing(state);
        Pos tp = pos.relative(facing);
        Inv target = level.gameEvents().hopperSearch(level.dimension(), pos, tp, false, getContainerAt(level, tp));   // 플러그인 HopperInventorySearchEvent
        if (target == null) return false;
        int dir = Dir.opposite(facing);
        if (isFullContainer(target, dir)) return false;
        int amount = amount(level);
        for (int i = 0; i < self.size(); i++) {
            ItemStack s = self.get(i);
            if (s.isEmpty()) continue;
            int count = s.count();
            ItemStack moving = moveEvent(level, self, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5,
                    target, tp.x() + 0.5, tp.y() + 0.5, tp.z() + 0.5, self.removeItem(i, amount), true);
            if (moving == null) {   // 취소: 되돌리고 쉰다(CraftBukkit 처럼 다른 칸은 보지 않는다)
                self.put(i, s.withCount(count));
                if (count == 1) self.setItem(i, s);
                setCooldown(transferTicks(level));
                return false;
            }
            ItemStack rest = addItem(self, target, moving, dir);
            if (rest.isEmpty()) {
                target.setChanged();
                level.gameEvents().inventoryMoved(level.dimension(), pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, tp.x() + 0.5, tp.y() + 0.5, tp.z() + 0.5, moving);
                return true;
            }
            int put = moving.count() - rest.count();   // 처리기가 늘린 스택이 일부만 들어갔으면 그만큼 뺀다(Spigot)
            self.put(i, s.withCount(Math.max(count - put, 0)));   // 바닐라: 같은 스택의 수를 되돌린다
            if (put > 0) {
                target.setChanged();
                level.gameEvents().inventoryMoved(level.dimension(), pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, tp.x() + 0.5, tp.y() + 0.5, tp.z() + 0.5, moving.withCount(put));
                return true;
            }
            if (count == 1) self.setItem(i, s);
        }
        return false;
    }

    /** 플러그인 InventoryMoveItemEvent. hoppers.move-event 를 끄면(Paper hopper.disable-move-event) 부르지 않는다. */
    private static ItemStack moveEvent(BlockLevel level, Inv from, double fx, double fy, double fz, Inv to, double tx, double ty, double tz, ItemStack moving, boolean push) {
        return level.game().bool(GameKeys.HOPPER_MOVE_EVENT) ? level.gameEvents().inventoryMove(level.dimension(), from, fx, fy, fz, to, tx, ty, tz, moving, push) : moving;
    }

    private static int[] getSlots(Inv c, int dir) {
        int[] f = c.slotsForFace(dir);
        if (f != null) return f;
        int n = c.size();
        return n < ALL_SLOTS.length ? ALL_SLOTS[n] : allSlots(n);
    }

    /** 면별 용기가 아닌 용기의 칸 번호 0..n-1(읽기만 한다) — 깔때기마다 틱마다 만들지 않게 큰 상자 크기까지 미리 둔다. */
    private static final int[][] ALL_SLOTS = new int[55][];
    static { for (int n = 0; n < ALL_SLOTS.length; n++) ALL_SLOTS[n] = allSlots(n); }

    private static int[] allSlots(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i;
        return a;
    }

    private static boolean isFullContainer(Inv c, int dir) {
        for (int i : getSlots(c, dir)) {
            ItemStack s = c.get(i);
            if (s.count() < ItemStackCodecs.maxStackSize(s)) return false;
        }
        return true;
    }

    /**
     * suckInItems(level, hopper): 위 칸 용기가 있으면 아래 면 칸 순서대로 하나 꺼내 보고, 없으면(격자 깔때기는 위 칸이 꽉 찬 충돌 블록이고
     * does_not_block_hoppers 가 아닐 때 막힘) 위의 아이템 엔티티를 넣어 본다.
     */
    public static boolean suckInItems(BlockLevel level, Hopper hopper) {
        Pos above = new Pos((int) Math.floor(hopper.levelX()), (int) Math.floor(hopper.levelY() + 1.0), (int) Math.floor(hopper.levelZ()));   // BlockPos.containing
        int state = level.getBlockState(above);
        Inv self = hopper.hopperInv(level);
        Inv source = level.gameEvents().hopperSearch(level.dimension(),
                new Pos((int) Math.floor(hopper.levelX()), (int) Math.floor(hopper.levelY()), (int) Math.floor(hopper.levelZ())), above, true,
                getContainerAt(level, above, state, hopper.levelX(), hopper.levelY() + 1.0, hopper.levelZ()));
        if (source != null) {
            for (int slot : getSlots(source, Dir.DOWN)) {
                if (tryTakeInItemFromSlot(level, hopper, self, source, above, slot, Dir.DOWN)) return true;   // 취소돼도 다음 칸을 본다(CraftBukkit)
            }
            return false;
        }
        boolean blocked = hopper.isGridAligned() && B.isCollisionShapeFullBlock(state) && !B.isTag(state, "minecraft:does_not_block_hoppers");
        if (!blocked) {
            for (ItemEntity ie : getItemsAtAndAbove(level, hopper)) {
                if (addItem(self, ie, hopper.levelX(), hopper.levelY(), hopper.levelZ())) return true;
            }
        }
        return false;
    }

    /** 플러그인 InventoryMoveItemEvent 가 취소하면 되돌리고 false(블록 깔때기는 쉰다). */
    private static boolean tryTakeInItemFromSlot(BlockLevel level, Hopper h, Inv hopper, Inv source, Pos sourcePos, int slot, int dir) {
        ItemStack s = source.get(slot);
        if (!s.isEmpty() && canTakeItemFromContainer(hopper, source, s, slot, dir)) {
            int count = s.count();
            ItemStack moving = moveEvent(level, source, sourcePos.x() + 0.5, sourcePos.y() + 0.5, sourcePos.z() + 0.5,
                    hopper, h.levelX(), h.levelY(), h.levelZ(), source.removeItem(slot, amount(level)), false);
            if (moving == null) {
                source.put(slot, s.withCount(count));
                if (count == 1) source.setItem(slot, s);
                if (h instanceof HopperBlockEntity hb) hb.setCooldown(transferTicks(level));
                return false;
            }
            ItemStack rest = addItem(source, hopper, moving, -1);
            if (rest.isEmpty()) {
                source.setChanged();
                level.gameEvents().inventoryMoved(level.dimension(), sourcePos.x() + 0.5, sourcePos.y() + 0.5, sourcePos.z() + 0.5,
                        h.levelX(), h.levelY(), h.levelZ(), moving);
                return true;
            }
            int put = moving.count() - rest.count();
            source.put(slot, s.withCount(Math.max(count - put, 0)));
            if (put > 0) {
                source.setChanged();
                level.gameEvents().inventoryMoved(level.dimension(), sourcePos.x() + 0.5, sourcePos.y() + 0.5, sourcePos.z() + 0.5,
                        h.levelX(), h.levelY(), h.levelZ(), moving.withCount(put));
                return true;
            }
            if (count == 1) source.setItem(slot, s);
        }
        return false;
    }

    /**
     * addItem(container, itemEntity): 아이템 엔티티의 스택을 넣고, 다 들어가면 엔티티를 지운다. Paper InventoryPickupItemEvent 를 맨 앞에서 부르고
     * 취소하면 false. (x, y, z) 는 용기를 찾은 자리(깔때기의 기준 좌표).
     */
    public static boolean addItem(Inv container, ItemEntity ie, double x, double y, double z) {
        if (!ie.level().gameEvents().inventoryPickupItem(ie.level().dimension(), container, x, y, z, ie)) return false;
        boolean all = false;
        ItemStack rest = addItem(null, container, ie.getItem(), -1);
        if (rest.isEmpty()) {
            all = true;
            ie.setItem(ItemStack.EMPTY);
            ie.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
        } else {
            ie.setItem(rest);
        }
        return all;
    }

    /** addItem(source, destination, stack, face): 면이 있고 면별 용기면 그 면 칸만, 아니면 모든 칸에 차례로. 남은 것을 돌려준다(dir -1 = null). */
    public static ItemStack addItem(Inv source, Inv dest, ItemStack stack, int dir) {
        int[] face = dir >= 0 ? dest.slotsForFace(dir) : null;
        if (face != null) {
            for (int i = 0; i < face.length && !stack.isEmpty(); i++) stack = tryMoveInItem(source, dest, stack, face[i], dir);
        } else {
            int n = dest.size();
            for (int i = 0; i < n && !stack.isEmpty(); i++) stack = tryMoveInItem(source, dest, stack, i, dir);
        }
        return stack;
    }

    private static boolean canPlaceItemInContainer(Inv c, ItemStack s, int slot, int dir) {
        if (!c.canPlaceItem(slot, s)) return false;
        return !(c.worldly() && !c.canPlaceItemThroughFace(slot, s, dir));
    }

    private static boolean canTakeItemFromContainer(Inv hopper, Inv source, ItemStack s, int slot, int dir) {
        if (!source.canTakeItem(hopper, slot, s)) return false;
        return !(source.worldly() && !source.canTakeItemThroughFace(slot, s, dir));
    }

    /** tryMoveInItem: 빈 칸이면 통째로, 같은 아이템이면 최대 수량까지 합친다. 빈 깔때기가 받으면 그 깔때기 쿨다운 8(앞서 돈 깔때기에서 받으면 7). */
    private static ItemStack tryMoveInItem(Inv source, Inv dest, ItemStack stack, int slot, int dir) {
        ItemStack cur = dest.get(slot);
        if (canPlaceItemInContainer(dest, stack, slot, dir)) {
            boolean moved = false;
            boolean wasEmpty = dest.isEmpty();
            if (cur.isEmpty()) {
                // Spigot SPIGOT-6693: 한 칸 한도를 넘는 스택은 한도만큼만 넣고 나머지는 남긴다. Paper 는 용기 한도(99)만 봐서 아이템 최대 개수를 넘는 몫이 setItem 에서 사라진다
                int put = Math.min(stack.count(), dest.maxStackSize(stack));
                int limit = dest.placeLimit(slot, stack);
                if (limit < 64) put = Math.min(put, limit);   // 조각된 책장·양조기 병·화로 연료 양동이: hoppers.transfer-amount 가 커도 바닐라처럼 한도만큼만
                dest.setItem(slot, stack.withCount(put));
                stack = stack.withCount(stack.count() - put);
                moved = true;
            } else if (canMergeItems(cur, stack)) {
                int room = ItemStackCodecs.maxStackSize(stack) - cur.count();
                int j = Math.min(stack.count(), room);
                if (j > 0) {   // 바닐라는 j ≤ 0 이어도 shrink/grow(0) — 바뀌지 않는다
                    stack = stack.withCount(stack.count() - j);
                    dest.put(slot, cur.withCount(cur.count() + j));
                }
                moved = j > 0;
            }
            if (moved) {
                int transfer;
                if (wasEmpty && dest.hopper() instanceof HopperBlockEntity h && !h.isOnCustomCooldown(transfer = transferTicks(dest.level()))) {
                    int k = 0;
                    if (source != null && source.hopper() instanceof HopperBlockEntity s && h.tickedGameTime >= s.tickedGameTime) k = 1;
                    h.setCooldown(transfer - k);
                }
                dest.setChanged();
            }
        }
        return stack;
    }

    private static boolean canMergeItems(ItemStack a, ItemStack b) {
        return a.count() <= ItemStackCodecs.maxStackSize(a) && Stacks.isSameItemSameComponents(a, b);
    }

    /** getItemsAtAndAbove: 빨아들이는 상자(기준 좌표 - 0.5 만큼 옮김) 안의 살아 있는 아이템 엔티티. */
    public static List<ItemEntity> getItemsAtAndAbove(BlockLevel level, Hopper hopper) {
        if (!(level instanceof ChunkLevel cl)) return List.of();
        AABB box = hopper.suckAabb().move(hopper.levelX() - 0.5, hopper.levelY() - 0.5, hopper.levelZ() - 0.5);
        return cl.getEntitiesOfClass(ItemEntity.class, box, Entity::isAlive);
    }

    /** entityInside: 아이템 엔티티가 빨아들이는 상자에 닿으면 넣어 본다(쿨다운·켜짐 조건은 tryMoveItems 그대로). */
    public void entityInside(BlockLevel level, Entity entity) {
        if (entity instanceof ItemEntity ie && !ie.getItem().isEmpty()
                && entity.boundingBox().move(-pos.x(), -pos.y(), -pos.z()).intersects(SUCK_AABB)) {
            Inv self = hopperInv(level);
            tryMoveItems(level, self, ie);
        }
    }

    // ------------------------------------------------------------------ 용기 찾기

    /** getContainerAt(level, pos): 그 칸의 블록 용기, 없으면 칸 가운데의 용기 엔티티. */
    public static Inv getContainerAt(BlockLevel level, Pos p) {
        return getContainerAt(level, p, level.getBlockState(p), p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
    }

    private static Inv getContainerAt(BlockLevel level, Pos p, int state, double x, double y, double z) {
        Inv c = getBlockContainer(level, p, state);
        if (c != null) return c;
        // Paper hopper.ignore-occluding-blocks: 꽉 찬 블록 속의 수레는 찾지 않는다
        if (level.game().bool(GameKeys.HOPPER_IGNORE_OCCLUDED) && B.behavior(state).isRedstoneConductor(state, level, p)) return null;
        return getEntityContainer(level, x, y, z);
    }

    private static Inv getBlockContainer(BlockLevel level, Pos p, int state) {
        if (B.isAir(state)) return null;
        if (BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.ComposterBlock) return ComposterInv.of(level, p, state);   // WorldlyContainerHolder
        Object be = level.getBlockEntity(p);
        if (!(be instanceof ContainerBlockEntity c) || be instanceof CampfireBlockEntity) return containerOf(level, be);   // 주크박스, 또는 null(모닥불은 Container 가 아니다)
        if (be instanceof org.domi.furnace.server.world.ChestBlockEntity
                && BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.ChestBlock cb) {
            // ChestBlock.getContainer(…, ignoreBlocked = true): 겹상자면 FIRST(오른쪽) 가 앞
            Pos np = cb.doubleChestPartner(level, p, state);
            if (np != null && level.getBlockEntity(np) instanceof ContainerBlockEntity other) {
                Inv self = new BlockInv(level, c), o = new BlockInv(level, other);
                return cb.isRightChest(state) ? new CompoundInv(self, o) : new CompoundInv(o, self);
            }
        }
        return new BlockInv(level, c);
    }

    /** getEntityContainer: 칸 가운데 1×1×1 에 걸친 살아 있는 용기 엔티티 중 레벨 난수로 하나. */
    private static Inv getEntityContainer(BlockLevel level, double x, double y, double z) {
        if (!(level instanceof ChunkLevel cl)) return null;
        // 클래스별 구역 목록으로 훑는다(ContainerEntity 만 — 순서는 전체 목록을 거른 것과 같다). 대부분의 칸은 그런 엔티티가 없다.
        List<Entity> list = cl.getEntitiesOfType(ContainerEntity.class, new AABB(x - 0.5, y - 0.5, z - 0.5, x + 0.5, y + 0.5, z + 0.5), Entity::isAlive);
        if (list.isEmpty()) return null;
        return new EntityInv((ContainerEntity) list.get(level.random().nextInt(list.size())));
    }

    // ------------------------------------------------------------------ 용기 보기(바닐라 Container / WorldlyContainer)

    /** 깔때기가 보는 용기. ItemStack 이 불변이라 바닐라의 "그 자리에서 수 바꾸기"는 put 으로. */
    public interface Inv {
        int size();

        ItemStack get(int i);

        /** 바닐라 setItem(부수 효과 포함). */
        void setItem(int i, ItemStack s);

        /** 칸의 스택 수만 바꾼다(부수 효과 없음). */
        void put(int i, ItemStack s);

        /** 바닐라 removeItem(i, n). */
        ItemStack removeItem(int i, int n);

        void setChanged();

        default boolean canPlaceItem(int slot, ItemStack s) { return true; }

        default boolean canTakeItem(Inv target, int slot, ItemStack s) { return true; }

        /** WorldlyContainer 인가. */
        default boolean worldly() { return false; }

        /** getSlotsForFace(dir) — 면별 용기가 아니면 null. */
        default int[] slotsForFace(int dir) { return null; }

        default boolean canPlaceItemThroughFace(int slot, ItemStack s, int dir) { return true; }

        default boolean canTakeItemThroughFace(int slot, ItemStack s, int dir) { return true; }

        /** Container.getMaxStackSize()(용기 쪽 한도, 기본 99). */
        default int maxStackSize() { return 99; }

        /** Container.getMaxStackSize(stack) = min(용기 한도, 아이템 최대 수량). */
        default int maxStackSize(ItemStack s) { return Math.min(maxStackSize(), ItemStackCodecs.maxStackSize(s)); }

        /** 빈 칸에 한 번에 넣을 수 있는 수. 바닐라 깔때기는 하나씩만 넣어 저절로 1 개가 되는 칸(양조기 병, 화로 연료 칸의 양동이)은 1 이다. */
        default int placeLimit(int slot, ItemStack s) { return maxStackSize(); }

        /** 깔때기 블록 엔티티 용기의 레벨({@link #hopper()} 가 null 이 아닐 때만 묻는다). */
        default BlockLevel level() { return null; }

        /** 블록 엔티티 용기면 그 블록 엔티티(없으면 null). */
        default Object blockEntity() { return null; }

        /** 이 용기가 깔때기 블록 엔티티면 그것(쿨다운 규칙용). */
        default Object hopper() { return null; }

        default boolean isEmpty() {
            for (int i = 0; i < size(); i++) if (!get(i).isEmpty()) return false;
            return true;
        }

        /** 플러그인 이벤트에 보일 용기 종류(블록 엔티티·엔티티 종류 키). */
        default String typeKey() { return "minecraft:container"; }
    }

    private static boolean isItem(ItemStack s, String name) { return name.equals(ItemTools.itemName(s)); }

    private static final int[] FURNACE_UP = {0}, FURNACE_DOWN = {2, 1}, FURNACE_SIDES = {1};
    private static final int[] BREWING_UP = {3}, BREWING_DOWN = {0, 1, 2, 3}, BREWING_SIDES = {0, 1, 2, 4};

    /** 블록 엔티티 용기. 쓰기는 그 블록의 region 스레드(깔때기 틱)에서만. */
    /** 바닐라 Container 로 본 용기 블록 엔티티(전리품 풀기·setItem 부수 효과 포함). 캠프파이어는 바닐라에서 Container 가 아니라 null. */
    public static Inv containerOf(BlockLevel level, Object be) {
        if (be instanceof JukeboxBlockEntity j) return new JukeboxInv(level, j);   // 주크박스도 바닐라 Container(칸 1)
        return be instanceof ContainerBlockEntity c && !(be instanceof CampfireBlockEntity) ? new BlockInv(level, c) : null;
    }

    static class BlockInv implements Inv {
        final BlockLevel level;
        final ContainerBlockEntity be;

        BlockInv(BlockLevel level, ContainerBlockEntity be) {
            this.level = level;
            this.be = be;
        }

        private void unpack() { if (be.lootTable != null) level.unpackContainerLoot(be); }

        @Override public int size() { return be.items.length; }

        @Override public String typeKey() { return be.type(); }

        @Override
        public ItemStack get(int i) {
            unpack();
            ItemStack s = be.items[i];
            return s == null ? ItemStack.EMPTY : s;
        }

        @Override
        public void setItem(int i, ItemStack s) {
            if (be instanceof ChiseledBookShelfBlockEntity b) {   // 책장 setItem: 상태 갱신, setChanged 없음
                b.setItem(i, s, level);
                return;
            }
            if (be instanceof CrafterBlockEntity c) c.beforeSetItem(i, level);
            unpack();
            ItemStack old = get(i);
            if (be instanceof HopperBlockEntity) {   // 깔때기 setItem: limitSize, setChanged 없음
                int max = Math.min(99, ItemStackCodecs.maxStackSize(s));
                be.items[i] = s.count() > max ? s.withCount(max) : s;
                return;
            }
            be.items[i] = s;
            be.onItemSet(i, old, s, level);
            setChanged();
        }

        @Override public void put(int i, ItemStack s) { be.items[i] = s; }

        @Override
        public ItemStack removeItem(int i, int n) {
            if (be instanceof ChiseledBookShelfBlockEntity b) return b.removeItem(i, n, level);
            unpack();
            ItemStack cur = get(i);
            if (cur.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, cur.count());
            be.items[i] = cur.withCount(cur.count() - k);
            if (!(be instanceof HopperBlockEntity)) setChanged();   // 깔때기 removeItem 은 setChanged 하지 않는다
            return cur.withCount(k);
        }

        @Override public void setChanged() { be.setChanged(level); }

        @Override public Object hopper() { return be instanceof HopperBlockEntity ? be : null; }

        @Override public int maxStackSize() { return be instanceof ChiseledBookShelfBlockEntity ? 1 : 99; }

        @Override
        public int placeLimit(int slot, ItemStack s) {
            if (be instanceof BrewingStandBlockEntity && slot < 3 || be instanceof FurnaceBlockEntity && slot == 1 && isItem(s, "minecraft:bucket")) return 1;
            return maxStackSize();
        }

        @Override public BlockLevel level() { return level; }

        @Override public Object blockEntity() { return be; }

        @Override
        public boolean worldly() {
            return be instanceof FurnaceBlockEntity || be instanceof BrewingStandBlockEntity || be instanceof ShulkerBoxBlockEntity
                    || be instanceof CustomContainerBlockEntity;
        }

        @Override
        public int[] slotsForFace(int dir) {
            if (be instanceof FurnaceBlockEntity) return dir == Dir.DOWN ? FURNACE_DOWN : dir == Dir.UP ? FURNACE_UP : FURNACE_SIDES;
            if (be instanceof BrewingStandBlockEntity) return dir == Dir.UP ? BREWING_UP : dir == Dir.DOWN ? BREWING_DOWN : BREWING_SIDES;
            if (be instanceof ShulkerBoxBlockEntity || be instanceof CustomContainerBlockEntity) {
                int[] a = new int[size()];
                for (int i = 0; i < a.length; i++) a[i] = i;
                return a;
            }
            return null;
        }

        @Override
        public boolean canTakeItem(Inv target, int slot, ItemStack s) {
            if (be instanceof ChiseledBookShelfBlockEntity) {
                // 받는 쪽에 빈 칸이 있거나, 같은 아이템이라 합쳐도 최대 수량을 넘지 않는 칸이 있다
                for (int i = 0; i < target.size(); i++) {
                    ItemStack t = target.get(i);
                    if (t.isEmpty() || Stacks.isSameItemSameComponents(s, t) && t.count() + s.count() <= ItemStackCodecs.maxStackSize(t)) return true;
                }
                return false;
            }
            return true;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack s) {
            if (be instanceof ChiseledBookShelfBlockEntity b) return b.canPlaceItem(slot, s);
            if (be instanceof CrafterBlockEntity c) return c.canPlaceItem(slot, s);
            if (be instanceof FurnaceBlockEntity) {
                // AbstractFurnaceBlockEntity.canPlaceItem: 결과 칸 불가, 연료 칸은 연료 또는 (연료 칸이 양동이가 아닐 때) 양동이
                if (slot == 2) return false;
                if (slot != 1) return true;
                ItemStack fuel = get(1);
                return org.domi.furnace.server.item.FuelRegistry.isFuel(s) || isItem(s, "minecraft:bucket") && !isItem(fuel, "minecraft:bucket");
            }
            if (be instanceof BrewingStandBlockEntity) {
                // BrewingStandBlockEntity.canPlaceItem: 3 재료, 4 연료(#brewing_fuel), 0~2 물약·유리병(빈 칸일 때)
                if (slot == 3) return org.domi.furnace.server.item.PotionBrewing.isIngredient(s);
                if (slot == 4) return org.domi.furnace.server.item.PotionBrewing.isFuel(s);
                return org.domi.furnace.server.item.PotionBrewing.isBottleSlotItem(s) && get(slot).isEmpty();
            }
            return true;
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack s, int dir) {
            if (be instanceof ShulkerBoxBlockEntity) return !ItemTools.itemName(s).endsWith("shulker_box");   // 셜커 상자 안에 셜커 상자 불가
            if (be instanceof CustomContainerBlockEntity c) return c.logic().canInsert(level, be.pos(), slot, s, dir);
            return canPlaceItem(slot, s);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack s, int dir) {
            if (be instanceof FurnaceBlockEntity) {
                return dir != Dir.DOWN || slot != 1 || isItem(s, "minecraft:water_bucket") || isItem(s, "minecraft:bucket");
            }
            if (be instanceof BrewingStandBlockEntity) return slot != 3 || isItem(s, "minecraft:glass_bottle");
            if (be instanceof CustomContainerBlockEntity c) return c.logic().canExtract(level, be.pos(), slot, s, dir);
            return true;
        }
    }

    /** 주크박스(ContainerSingleItem): 규칙은 모두 JukeboxBlockEntity 의 바닐라 Container 메서드에 있고 여기서는 넘겨주기만 한다. */
    static final class JukeboxInv implements Inv {
        private final BlockLevel level;
        private final JukeboxBlockEntity be;

        JukeboxInv(BlockLevel level, JukeboxBlockEntity be) {
            this.level = level;
            this.be = be;
        }

        @Override public int size() { return JukeboxBlockEntity.CONTAINER_SIZE; }

        @Override public String typeKey() { return "minecraft:jukebox"; }

        @Override public ItemStack get(int i) { return be.getItem(i); }

        @Override public void setItem(int i, ItemStack s) { be.setItem(i, s, level); }

        @Override public void put(int i, ItemStack s) { if (i == 0) be.putRaw(s); }

        @Override public ItemStack removeItem(int i, int n) { return be.removeItem(i, n, level); }

        @Override public void setChanged() { be.setChanged(level); }

        @Override public int maxStackSize() { return be.maxStackSize(); }

        @Override public Object blockEntity() { return be; }

        @Override public boolean canPlaceItem(int slot, ItemStack s) { return be.canPlaceItem(slot, s); }

        @Override public boolean canTakeItem(Inv target, int slot, ItemStack s) { return JukeboxBlockEntity.canTakeItem(target::get, target.size()); }
    }

    /**
     * ComposterBlock.getContainer: 8 이면 아래로 뼛가루 한 개를 빼 주는 칸(빼면 비운다), 7 미만이면 위에서 퇴비 아이템 한 개를 받는 칸
     * (받으면 insertItem + levelEvent 1500), 7 이면 칸 없음. 한 번 쓰면(changed) 더는 받지도 내주지도 않는다.
     */
    static final class ComposterInv implements Inv {
        private static final int NONE = 0, INPUT = 1, OUTPUT = 2;
        private final BlockLevel level;
        private final Pos pos;
        private final int state, kind;
        private ItemStack item;
        private boolean changed;

        private ComposterInv(BlockLevel level, Pos pos, int state, int kind, ItemStack item) {
            this.level = level;
            this.pos = pos;
            this.state = state;
            this.kind = kind;
            this.item = item;
        }

        static ComposterInv of(BlockLevel level, Pos pos, int state) {
            int lvl = B.prop("level").intValue(state);
            if (lvl == org.domi.furnace.server.block.types.ComposterBlock.READY) return new ComposterInv(level, pos, state, OUTPUT, B.stack("minecraft:bone_meal", 1));
            return new ComposterInv(level, pos, state, lvl < org.domi.furnace.server.block.types.ComposterBlock.MAX_LEVEL ? INPUT : NONE, ItemStack.EMPTY);
        }

        @Override public int size() { return kind == NONE ? 0 : 1; }

        @Override public String typeKey() { return "minecraft:composter"; }

        @Override public int maxStackSize() { return kind == NONE ? 99 : 1; }

        @Override public ItemStack get(int i) { return item; }

        /** SimpleContainer.setItem: 최대 수량 1 로 자르고 setChanged. */
        @Override
        public void setItem(int i, ItemStack s) {
            item = s.count() > 1 ? s.withCount(1) : s;
            setChanged();
        }

        @Override public void put(int i, ItemStack s) { item = s; }

        /** SimpleContainer.removeItem: 쪼개고, 무엇이든 빠졌으면 setChanged. */
        @Override
        public ItemStack removeItem(int i, int n) {
            if (item.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, item.count());
            ItemStack out = item.withCount(k);
            item = item.withCount(item.count() - k);
            setChanged();
            return out;
        }

        @Override
        public void setChanged() {
            if (kind == INPUT) {
                if (!item.isEmpty()) {
                    changed = true;
                    int ns = org.domi.furnace.server.block.types.ComposterBlock.insertItem(null, state, level, item, pos);
                    level.levelEvent(null, 1500, pos, ns != state ? 1 : 0);
                    item = ItemStack.EMPTY;   // removeItemNoUpdate
                }
            } else if (kind == OUTPUT) {
                org.domi.furnace.server.block.types.ComposterBlock.emptyFromHopper(state, level, pos);
                changed = true;
            }
        }

        @Override public boolean worldly() { return true; }

        @Override
        public int[] slotsForFace(int dir) {
            if (kind == INPUT) return dir == Dir.UP ? new int[] {0} : new int[0];
            if (kind == OUTPUT) return dir == Dir.DOWN ? new int[] {0} : new int[0];
            return new int[0];
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack s, int dir) {
            return kind == INPUT && !changed && dir == Dir.UP && org.domi.furnace.server.block.types.ComposterBlock.isCompostable(s);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack s, int dir) {
            return kind == OUTPUT && !changed && dir == Dir.DOWN && isItem(s, "minecraft:bone_meal");
        }
    }

    /** CompoundContainer(겹상자): 앞 용기 칸 다음 뒤 용기 칸. */
    static final class CompoundInv implements Inv {
        private final Inv a, b;

        CompoundInv(Inv a, Inv b) {
            this.a = a;
            this.b = b;
        }

        @Override public int size() { return a.size() + b.size(); }

        @Override public String typeKey() { return a.typeKey(); }

        @Override public ItemStack get(int i) { return i >= a.size() ? b.get(i - a.size()) : a.get(i); }

        @Override public void setItem(int i, ItemStack s) { if (i >= a.size()) b.setItem(i - a.size(), s); else a.setItem(i, s); }

        @Override public void put(int i, ItemStack s) { if (i >= a.size()) b.put(i - a.size(), s); else a.put(i, s); }

        @Override public ItemStack removeItem(int i, int n) { return i >= a.size() ? b.removeItem(i - a.size(), n) : a.removeItem(i, n); }

        @Override
        public void setChanged() {
            a.setChanged();
            b.setChanged();
        }

        @Override public boolean canPlaceItem(int i, ItemStack s) { return i >= a.size() ? b.canPlaceItem(i - a.size(), s) : a.canPlaceItem(i, s); }

        @Override public boolean isEmpty() { return a.isEmpty() && b.isEmpty(); }
    }

    /**
     * 용기 엔티티(상자·깔때기 수레, 상자 배). setChanged 는 없다.
     * 열지 않은 전리품 표는 칸에 닿을 때(get·setItem·put·removeItem) 푼다 — 바닐라 ContainerEntity 의 getChestVehicleItem 등이
     * unpackChestVehicleLootTable(null) 을 부르는 시점. 칸 수(getContainerSize)·isEmpty(isChestVehicleEmpty)는 풀지 않는다.
     */
    static final class EntityInv implements Inv {
        private final ContainerEntity entity;
        private final ItemStack[] items;
        private final String type;

        EntityInv(ContainerEntity e) {
            this.entity = e;
            this.items = e.chestVehicleItems();
            String t = e instanceof Entity en ? en.typeName() : "container";
            this.type = t.indexOf(':') < 0 ? "minecraft:" + t : t;
        }

        private ItemStack[] touch() {
            entity.unpackLootTable();
            return items;
        }

        @Override public String typeKey() { return type; }

        @Override public int size() { return items.length; }

        @Override public int maxStackSize() { return entity.maxStackSize(); }

        @Override public ItemStack get(int i) {
            ItemStack s = touch()[i];
            return s == null ? ItemStack.EMPTY : s;
        }

        @Override public void setItem(int i, ItemStack s) { touch()[i] = s.count() > maxStackSize(s) ? s.withCount(maxStackSize(s)) : s; }

        @Override public void put(int i, ItemStack s) { touch()[i] = s; }

        @Override
        public ItemStack removeItem(int i, int n) {
            ItemStack cur = get(i);
            if (cur.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, cur.count());
            items[i] = cur.withCount(cur.count() - k);
            return cur.withCount(k);
        }

        /** isChestVehicleEmpty: 표를 풀지 않고 지금 칸만 본다. */
        @Override
        public boolean isEmpty() {
            for (ItemStack s : items) if (s != null && !s.isEmpty()) return false;
            return true;
        }

        @Override public void setChanged() { }
    }

    /** 깔때기 수레용 칸 보기. */
    public static Inv entityInv(ContainerEntity e) { return new EntityInv(e); }
}

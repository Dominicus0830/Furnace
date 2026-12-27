// 바닐라 ItemFrame / GlowItemFrame: 블록 면에 걸리는 액자. 아이템 하나를 넣고(우클릭) 돌리며(8방향), 때리면 아이템이 먼저 빠지고 빈 액자는 부서져 떨어진다.
// Fixed(고정)면 건드릴 수 없고, Invisible 이면 투명하다. 폭발에는 아이템과 함께 통째로 부서진다.
// TODO: 지도 아이템(지도 데이터의 액자 연결·배너 확인).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.decoration.ItemFrame")
public class ItemFrame extends HangingEntity {
    public static final int DATA_ITEM = EntityDataIds.ItemFrame_DATA_ITEM, DATA_ROTATION = EntityDataIds.ItemFrame_DATA_ROTATION;
    private float dropChance = 1.0F;
    private boolean fixed;
    private final boolean glow;

    public ItemFrame(ChunkLevel level, int id) { this(EntityType.ITEM_FRAME, level, id, false); }

    public ItemFrame(ChunkLevel level, int id, Pos pos, int direction, boolean glow) {
        this(glow ? EntityType.GLOW_ITEM_FRAME : EntityType.ITEM_FRAME, level, id, glow);
        this.blockPos = pos;
        setDirection(direction);
    }

    protected ItemFrame(EntityType type, ChunkLevel level, int id, boolean glow) {
        super(type, level, id);
        this.glow = glow;
    }

    /** 고정된 액자는 밀리지 않는다. */
    @Override
    protected void moveBody(int mover, double dx, double dy, double dz) {
        if (!fixed) super.moveBody(mover, dx, dy, dz);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ITEM, SetEntityData.SERIALIZER_ITEM, ItemStack.EMPTY);
        entityData.define(DATA_ROTATION, SetEntityData.SERIALIZER_INT, 0);
    }

    private String sound(String kind) { return "minecraft:entity." + (glow ? "glow_item_frame" : "item_frame") + "." + kind; }

    @Override
    protected AABB calculateBoundingBox(Pos pos, int dir) {
        double cx = pos.x() + 0.5 - Dir.DX[dir] * 0.46875, cy = pos.y() + 0.5 - Dir.DY[dir] * 0.46875, cz = pos.z() + 0.5 - Dir.DZ[dir] * 0.46875;
        int axis = Dir.axis(dir);
        double sx = axis == Dir.AXIS_X ? 0.0625 : 0.75, sy = axis == Dir.AXIS_Y ? 0.0625 : 0.75, sz = axis == Dir.AXIS_Z ? 0.0625 : 0.75;
        return new AABB(cx - sx / 2, cy - sy / 2, cz - sz / 2, cx + sx / 2, cy + sy / 2, cz + sz / 2);
    }

    @Override
    public boolean survives() {
        if (fixed) return true;
        if (!level.noCollision(this, boundingBox())) return false;
        int behind = level.getBlockState(blockPos.relative(Dir.opposite(direction)));
        boolean solid = org.domi.furnace.server.block.B.isSolid(behind)
                || Dir.axis(direction) != Dir.AXIS_Y && org.domi.furnace.server.block.types.DiodeBlock.isDiode(behind);
        return solid && level.getEntitiesOfType(HangingEntity.class, boundingBox(), e -> e != this).isEmpty();
    }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (fixed) return (source.bypassesInvulnerability() || source.creativeSource()) && super.hurtByBody(source, amount, attacker);
        if (isInvulnerableTo(source)) return false;
        if (!source.explosion() && !getItem().isEmpty()) {
            if (nonLivingDamageCancelled(source, amount, attacker, false, false) || isRemoved()) return true;   // Paper: 취소면 아이템이 남는다(true)
            if (attacker instanceof Player p) {   // Paper PlayerItemFrameChangeEvent(REMOVE): 취소면 그대로, 바꾼 아이템이 떨어진다
                ItemStack out = level.gameEvents().itemFrameChange(p, this, getItem(), org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action.REMOVE);
                if (out == null) return true;
                setItem(out, false);
            }
            removeItem(attacker, false);
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_CHANGE, attacker);
            playSound(sound("remove_item"), 1.0F, 1.0F);
            return true;
        }
        return super.hurtByBody(source, amount, attacker);
    }

    @Override
    public void dropItem(Targetable attacker) {
        playSound(sound("break"), 1.0F, 1.0F);
        removeItem(attacker, true);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_CHANGE, attacker);
    }

    @Override
    public void playPlacementSound() { playSound(sound("place"), 1.0F, 1.0F); }

    private void removeItem(Targetable attacker, boolean withFrame) {
        if (fixed) return;
        ItemStack item = getItem();
        setItem(ItemStack.EMPTY);
        if (!level.gameRule("doEntityDrops")) {
            if (attacker == null) removeFramedMap(item);
            return;
        }
        if (attacker instanceof Player p && p.gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE) {
            removeFramedMap(item);
            return;
        }
        if (withFrame) spawnItem(new ItemStack(ItemContext.id("minecraft:item", glow ? "minecraft:glow_item_frame" : "minecraft:item_frame"), 1));
        if (!item.isEmpty()) {
            removeFramedMap(item);
            if (random.nextFloat() < dropChance) spawnItem(item);
        }
    }

    /** ItemFrame.removeFramedMap: 액자에 걸려 있던 지도면 지도 데이터에서 이 액자 표식을 뗀다. */
    private void removeFramedMap(ItemStack stack) {
        if (blockPos == null || !org.domi.furnace.server.map.MapItems.isFilledMap(stack)) return;
        var data = org.domi.furnace.server.map.MapStore.of(stack);
        if (data != null) data.removedFromFrame(blockPos.x(), blockPos.y(), blockPos.z(), id());
    }

    @Override
    public void kill() {
        removeFramedMap(getItem());
        super.kill();
    }

    public ItemStack getItem() { return (ItemStack) entityData.get(DATA_ITEM); }

    public void setItem(ItemStack stack) { setItem(stack, true); }

    /** ItemFrame.onSyncedDataUpdated: 물건 칸이 바뀌면 onItemChanged → recalculateBoundingBox(서버 스택은 불변이라 setEntityRepresentation 은 없음). */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_ITEM) recalculate();
        super.onSyncedDataUpdated(index);
    }

    public void setItem(ItemStack stack, boolean updateNeighbours) { setItem(stack, updateNeighbours, true); }

    /** Paper ItemFrame.setItem(stack, updateNeighbours, playSound). */
    public void setItem(ItemStack stack, boolean updateNeighbours, boolean playSound) {
        if (!stack.isEmpty()) stack = stack.withCount(1);
        entityData.set(DATA_ITEM, stack);
        if (!stack.isEmpty() && playSound) playSound(sound("add_item"), 1.0F, 1.0F);
        if (updateNeighbours && blockPos != null) level.updateNeighbourForOutputSignal(blockPos, org.domi.furnace.server.block.B.id("minecraft:air"));
    }

    public float dropChance() { return dropChance; }

    public void setDropChance(float v) { dropChance = v; }

    public boolean fixed() { return fixed; }

    public void setFixed(boolean v) { fixed = v; }

    /** ItemFrame.getAnalogOutput: 빈 액자 0, 아니면 돌림 % 8 + 1(비교기가 읽는다). */
    public int getAnalogOutput() { return getItem().isEmpty() ? 0 : rotation() % 8 + 1; }

    public int rotation() { return (Integer) entityData.get(DATA_ROTATION); }

    public void setRotation(int r) { setRotation(r, true); }

    private void setRotation(int r, boolean updateNeighbours) {
        entityData.set(DATA_ROTATION, r % 8);
        if (updateNeighbours && blockPos != null) level.updateNeighbourForOutputSignal(blockPos, org.domi.furnace.server.block.B.id("minecraft:air"));
    }

    @Override
    public boolean interact(Player p, int hand) {
        if (fixed) return false;
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack held = inv.get(ws);
        boolean hasItem = !getItem().isEmpty();
        if (!hasItem) {
            if (!held.isEmpty() && !isRemoved()) {
                var map = org.domi.furnace.server.map.MapStore.of(held);
                if (map != null && map.isTrackedCountOverLimit(org.domi.furnace.server.map.MapData.MAX_BANNERS_OR_FRAMES)) return false;
                ItemStack placed = level.gameEvents().itemFrameChange(p, this, held, org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action.PLACE);
                if (placed == null) return false;   // Paper: InteractionResult.FAIL
                setItem(placed);
                gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_CHANGE, p);
                if (p.gameMode() != org.domi.furnace.server.world.GameMode.CREATIVE) inv.update(ws, held, held.withCount(held.count() - 1));
            }
        } else {
            ItemStack kept = level.gameEvents().itemFrameChange(p, this, getItem(), org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action.ROTATE);
            if (kept == null) return false;   // Paper: InteractionResult.FAIL
            setItem(kept, false, false);
            playSound(sound("rotate_item"), 1.0F, 1.0F);
            setRotation(rotation() + 1);
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.BLOCK_CHANGE, p);
        }
        return true;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (!getItem().isEmpty()) {
            tag.putCompound("Item", ItemStackNbt.write(getItem()));
            tag.putByte("ItemRotation", (byte) rotation());
            tag.putFloat("ItemDropChance", dropChance);
        }
        tag.putByte("Facing", (byte) direction);
        tag.putBoolean("Invisible", isInvisible());   // 바닐라: 액자·갑옷 거치대만 저장
        tag.putBoolean("Fixed", fixed);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("Item") instanceof NbtCompound c && !c.tags().isEmpty()) {   // 비었거나 없는 태그면 지금 것을 그대로 둔다(공기를 적으면 비운다)
            ItemStack item = ItemStackNbt.read(c), old = getItem();
            if (!old.isEmpty() && !(old.count() == item.count() && old.sameItemSameTags(item))) removeFramedMap(old);
            entityData.set(DATA_ITEM, item.isEmpty() ? item : item.withCount(1));
            setRotation(tag.getIntOr0("ItemRotation"), false);
            if (tag.containsNumber("ItemDropChance")) dropChance = tag.getFloat("ItemDropChance");
        }
        setDirection(Math.abs((byte) tag.getIntOr0("Facing") % 6));   // Direction.from3DDataValue
        setInvisible(tag.getBoolean("Invisible"));
        fixed = tag.getBoolean("Fixed");
    }

    @Override
    protected float getEyeHeight(int pose, EntityDimensions d) { return 0.0F; }
}

// 플레이어를 블록 행위자로: 위치·시선·게임 모드는 플레이어에서, 손의 스택은 요청 때 잡은 사본에서 읽는다.
// 손을 바꾸면 기록만 하고(changed), 인벤토리 반영은 인벤토리를 가진 쪽(연결 스레드)이 한다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.GameMode;

public class PlayerActor implements BlockActor {

    private final Player player;
    private final ItemStack[] hands;
    private final boolean[] changed = new boolean[2];
    private final int permissionLevel;

    /** 손 사본 없이(파괴 효과의 "이 플레이어 빼고" 같은 용도). */
    public PlayerActor(Player player) { this(player, ItemStack.EMPTY, ItemStack.EMPTY, 0); }

    public PlayerActor(Player player, ItemStack mainHand, ItemStack offHand, int permissionLevel) {
        this.player = player;
        this.hands = new ItemStack[] {mainHand == null ? ItemStack.EMPTY : mainHand, offHand == null ? ItemStack.EMPTY : offHand};
        this.permissionLevel = permissionLevel;
    }

    public Player player() { return player; }

    /** 그 손의 스택이 바뀌었는가. */
    public boolean handChanged(int hand) { return changed[hand]; }

    @Override public float yRot() { return player.yaw(); }
    @Override public float xRot() { return player.pitch(); }
    @Override public double x() { return player.x(); }
    @Override public double y() { return player.y(); }
    @Override public double z() { return player.z(); }
    @Override public double eyeHeight() { return player.eyeY() - player.y(); }
    @Override public boolean isSecondaryUseActive() { return player.sneaking(); }
    @Override public boolean mayBuild() { return player.vitals().mayBuild(); }
    @Override public boolean canEat(boolean ignoreHunger) { return player.vitals().canEat(ignoreHunger); }
    @Override public void eat(int nutrition, float saturationModifier) { player.vitals().eat(nutrition, saturationModifier); }
    @Override public boolean instabuild() { return player.vitals().instabuild(); }
    @Override public boolean isSpectator() { return player.gameMode() == GameMode.SPECTATOR; }
    @Override public boolean isCreative() { return player.gameMode() == GameMode.CREATIVE; }
    @Override public int permissionLevel() { return permissionLevel; }
    @Override public ItemStack itemInHand(int hand) { return hands[hand]; }

    @Override public int selectedSlot() { return player.inventory().selected(); }

    @Override public ItemStack inventoryItem(int index) { return player.inventory().get(org.domi.furnace.server.entity.PlayerInventory.windowSlot(index)); }

    @Override
    public void setInventoryItem(int index, ItemStack stack) {
        player.inventory().set(org.domi.furnace.server.entity.PlayerInventory.windowSlot(index), stack);
    }
    @Override public void resyncVitals() { player.send(player.vitals().currentHealthPacket()); }
    @Override public void resyncHands() { org.domi.furnace.server.plugin.ClientResync.hands(player); }

    @Override
    public void setItemInHand(int hand, ItemStack stack) {
        hands[hand] = stack == null ? ItemStack.EMPTY : stack;
        changed[hand] = true;
    }

    @Override public void touchSubmergedMiningSpeed() { player.attributes().get(org.domi.furnace.server.attribute.Attribute.SUBMERGED_MINING_SPEED).materialize(); }
    @Override public Object handle() { return player; }
    @Override public java.util.UUID uuid() { return player.uuid(); }
    @Override public float luck() { return (float) org.domi.furnace.server.entity.PlayerAttributes.value(player, org.domi.furnace.server.attribute.Attribute.LUCK); }

    @Override
    public void openTextEdit(Pos pos, int state, boolean front) {
        player.send(new org.domi.furnace.server.net.protocol.play.BlockUpdate(pos.x(), pos.y(), pos.z(), state));
        player.send(new org.domi.furnace.server.net.protocol.play.OpenSignEditor(pos.x(), pos.y(), pos.z(), front));
    }

    @Override
    public void openCommandBlock(Pos pos, int blockEntityTypeId, org.domi.furnace.server.net.io.nbt.NbtCompound tag) {
        player.send(new org.domi.furnace.server.net.protocol.play.BlockEntityDataPacket(pos.x(), pos.y(), pos.z(), blockEntityTypeId, tag));
    }

    @Override public boolean isOnCooldown(ItemStack stack) { return player.isOnCooldown(stack); }
    @Override public void addCooldown(ItemStack stack, int ticks) { player.addCooldown(stack, ticks); }
    @Override public ItemStack afterUse(ItemStack before, ItemStack after) { return org.domi.furnace.server.entity.Consumables.afterUse(player, before, after); }

    @Override
    public InteractionResult startConsuming(int hand, ItemStack stack) {
        return switch (org.domi.furnace.server.entity.Consumables.start(player, hand, stack)) {
            case SKIP -> null;
            case FAIL -> InteractionResult.FAIL;
            case STARTED -> InteractionResult.CONSUME;
            case INSTANT -> InteractionResult.CONSUME.heldItemTransformedTo(org.domi.furnace.server.entity.Consumables.consume(player, stack));
        };
    }
    @Override public double[] knownMovement() { return player.knownMovement(); }
    /** open_book 은 손의 책이 바뀌었으면(쪽이 풀렸으면) 칸 갱신이 간 뒤에 보낸다 — {@link #flushOpenBook}. */
    private int pendingOpenBook = -1;

    @Override public void openBook(int hand) {
        if (!player.vitals().env().gameEvents().playerOpenBook(player, hand)) return;   // 플러그인 PlayerOpenBookEvent
        if (changed[hand]) pendingOpenBook = hand;
        else player.send(new org.domi.furnace.server.net.protocol.play.OpenBook(hand));
    }

    /** 보류한 open_book 을 보낸다(호출자가 바뀐 손을 인벤토리에 써 넣은 뒤). */
    public boolean hasPendingOpenBook() { return pendingOpenBook >= 0; }

    public void flushOpenBook() {
        if (pendingOpenBook < 0) return;
        int hand = pendingOpenBook;
        pendingOpenBook = -1;
        player.send(new org.domi.furnace.server.net.protocol.play.OpenBook(hand));
    }
    @Override public void startUsingItem(int hand, int ticks) {
        player.startUsingItem(hand, ticks);
    }
    @Override public boolean onGround() { return player.onGround(); }
    @Override public java.util.List<org.domi.furnace.server.effect.MobEffectInstance> activeEffects() { return player.vitals().activeEffects(); }

    @Override
    public org.domi.furnace.api.text.Text startSleepInBed(BlockLevel level, Pos pos) {
        if (!(level instanceof ChunkLevel cl)) return null;
        var problem = org.domi.furnace.server.entity.PlayerSleeping.startSleepInBed(player, cl, pos);
        return problem == null ? null : problem.message();
    }

    @Override
    public int startSleepInBedProblem(BlockLevel level, Pos pos) {
        if (!(level instanceof ChunkLevel cl)) return -1;
        var problem = org.domi.furnace.server.entity.PlayerSleeping.startSleepInBed(player, cl, pos);
        return problem == null ? -1 : problem.ordinal();
    }

    @Override
    public org.domi.furnace.server.plugin.GameEvents.BedFail bedFailEnter(BlockLevel level, Pos pos, int problem, boolean willExplode, org.domi.furnace.api.text.Text message) {
        return level.gameEvents().playerBedFailEnter(player, level.dimension(), pos, problem, willExplode, message);
    }

    @Override
    public boolean respawnPointIs(String dimension, Pos pos) {
        int[] rp = player.vitals().respawnPos();
        return rp != null && rp[0] == pos.x() && rp[1] == pos.y() && rp[2] == pos.z() && dimension.equals(player.vitals().respawnDimension());
    }

    @Override
    public boolean setRespawnPosition(String dimension, Pos pos, float angle, boolean forced, boolean sendMessage, org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause) {
        return player.vitals().setRespawnPosition(dimension, pos == null ? null : new int[] {pos.x(), pos.y(), pos.z()}, angle, forced, sendMessage, cause);
    }

    @Override
    public double blockInteractionRange() { return player.blockInteractionRange(); }

    /** 블록 상호작용 거리 판정(Player.canInteractWithBlock): 블록 상자와 눈 사이 거리 < 사거리 + buffer. */
    public boolean canInteractWithBlock(Pos pos, double buffer) {
        return player.canInteractWithBlock(pos.x(), pos.y(), pos.z(), buffer);
    }
}

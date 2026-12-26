// Paper BlockLockCheckEvent: 플레이어가 용기·신호기를 열려 할 때 잠금 검사 직전. 잠기지 않은 블록·관전자에게도 불린다.
// 결과 ALLOW 면 열쇠와 관계없이 열고, DENY 면 막는다(관전자도). DEFAULT 는 바닐라 검사(관전자이거나 열쇠가 맞으면 연다).
// 막히면 lockedMessage 를 액션 바에 띄우고 lockedSound 를 그 플레이어에게 들려준다(null 이면 없음).
package io.papermc.paper.event.block;

import com.google.common.base.Preconditions;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Nameable;
import org.bukkit.block.Lockable;
import org.bukkit.block.TileState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;

import io.papermc.paper.block.LockableTileState;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.inventory.ItemStack;

public class BlockLockCheckEvent extends BlockEvent {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Player player;
    private final ItemStack heldKey;
    private net.kyori.adventure.text.Component lockedMessage;
    private net.kyori.adventure.sound.Sound lockedSound;
    private ItemStack itemStack;
    private Result result = Result.DEFAULT;

    /** heldKey: 누를 때의 주 손(null 이면 지금 주 손 — Paper 와 같다). 서버 내부용. */
    public BlockLockCheckEvent(Block block, Player player, ItemStack heldKey, net.kyori.adventure.text.Component lockedMessage, net.kyori.adventure.sound.Sound lockedSound) {
        super(block);
        this.player = player;
        this.heldKey = heldKey;
        this.lockedMessage = lockedMessage;
        this.lockedSound = lockedSound;
    }



    public LockableTileState getBlockState() {
        BlockState state = getBlock().getState();
        if (!(state instanceof LockableTileState lockable)) {
            throw new IllegalStateException("Block state of lock-checked block is no longer a lockable tile state!");
        }
        return lockable;
    }

    public Player getPlayer() { return player; }

    /** 검사에 쓸 열쇠 — 따로 정하지 않았으면 블록을 누를 때 주 손에 든 것의 사본(고쳐도 손 아이템은 바뀌지 않는다 — 바꾸려면 setKeyItem). */
    public ItemStack getKeyItem() {
        if (itemStack != null) return itemStack;
        return heldKey != null ? heldKey : player.getInventory().getItemInMainHand();
    }

    public void setKeyItem(ItemStack stack) {
        if (stack == null) throw new IllegalArgumentException("stack cannot be null");
        this.itemStack = stack;
    }

    public void resetKeyItem() { this.itemStack = null; }

    public boolean isUsingCustomKeyItemStack() { return itemStack != null; }

    public Result getResult() { return result; }

    /** null 은 DEFAULT 로 본다(Paper 는 null 을 그대로 두고 ALLOW·DENY 가 아니면 바닐라 검사를 한다 — 같은 결과). */
    public void setResult(Result result) { this.result = result == null ? Result.DEFAULT : result; }

    public void denyWithMessageAndSound(net.kyori.adventure.text.Component lockedMessage, net.kyori.adventure.sound.Sound lockedSound) {
        this.result = Result.DENY;
        this.lockedMessage = lockedMessage;
        this.lockedSound = lockedSound;
    }

    public net.kyori.adventure.text.Component getLockedMessage() { return lockedMessage; }

    public void setLockedMessage(net.kyori.adventure.text.Component lockedMessage) { this.lockedMessage = lockedMessage; }

    public net.kyori.adventure.sound.Sound getLockedSound() { return lockedSound; }

    public void setLockedSound(net.kyori.adventure.sound.Sound lockedSound) { this.lockedSound = lockedSound; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }

    private final LockableTileState state;

    public BlockLockCheckEvent(final @NotNull Block block, final @NotNull LockableTileState state, final @NotNull Player player, final @NotNull Component lockedMessage, final @NotNull Sound lockedSound) {
        super(block);
        this.state = state;
        this.player = player;
        this.lockedMessage = lockedMessage;
        this.lockedSound = lockedSound;
    }
}

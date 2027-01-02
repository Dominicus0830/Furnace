// 바닐라 ServerPlayerGameMode 의 블록 부수기(handleBlockBreakAction·tick·destroyBlock·destroyAndAck).
// 플레이어마다 하나, 그 플레이어가 속한 region 스레드에서만 만진다. 서바이벌은 시작~완료 사이 경과 틱으로 진행도를 다시 계산해 검증하고
// (0.7 이상이면 바로, 모자라면 지연 파괴로 틱마다 이어 계산), 금 가는 단계는 다른 플레이어에게 방송한다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemTools;

@VanillaPort("net.minecraft.server.level.ServerPlayerGameMode")
public final class BlockBreaking {

    /** 클라이언트 player_action 의 상태 번호. */
    public static final int START_DESTROY_BLOCK = 0, ABORT_DESTROY_BLOCK = 1, STOP_DESTROY_BLOCK = 2;

    /** 부수기 결과를 바깥(연결)에 알리는 통로 — 블록 갱신 패킷 보내기·플러그인 파괴 이벤트. */
    public interface Host {
        /** ClientboundBlockUpdatePacket(pos, 지금 상태)를 그 플레이어에게. */
        void sendBlockUpdate(BlockLevel level, Pos pos);

        /** 파괴 직전 허가(Paper BlockBreakEvent) — 거짓이면 부수지 않고 블록을 되돌려 보낸다. */
        default boolean allowBreak(BlockLevel level, Pos pos, int state) { return true; }

        /**
         * BlockBreakEvent 나 BlockDropItemEvent 구독자가 있는가. 있으면 Paper 순서로 부순다: 경험치를 이벤트 앞에 뽑고, 떨구는 아이템을 모아 두었다가
         * 이벤트를 거친 뒤 월드에 넣고, 경험치는 이벤트가 정한 값으로 따로 뽑는다. 없으면 바닐라 순서 그대로다(경험치 난수 차례가 다르다).
         */
        default boolean controlsBreak() { return false; }

        /** controlsBreak 일 때의 파괴 직전 이벤트: 허가 여부와 드롭·경험치 조절(exp 는 이벤트에 미리 담을 기본 경험치). */
        default BreakDecision decideBreak(BlockLevel level, Pos pos, int state, int exp) { return new BreakDecision(allowBreak(level, pos, state), true, exp); }

        /** 부순 뒤 모아 둔 아이템에 대한 BlockDropItemEvent: 월드에 넣을 아이템만 돌려준다(취소면 빈 목록). oldState 는 부수기 전 상태. */
        default java.util.List<org.domi.furnace.server.entity.ItemEntity> dropItems(BlockLevel level, Pos pos, int oldState,
                                                                                java.util.List<org.domi.furnace.server.entity.ItemEntity> items) { return items; }

        /** 그 칸을 지금 region 이 만질 수 있는가(다른 region 칸이면 지연 파괴를 미룬다). */
        default boolean owns(Pos pos) { return true; }

        /** 부수기 시작 허가(Paper 의 PlayerInteractEvent LEFT_CLICK_BLOCK — 거리·높이·스폰 보호 검사 뒤, 크리에이티브 즉시 파괴 앞). 거짓이면 블록을 되돌려 보낸다. */
        default boolean allowStartDestroy(BlockLevel level, Pos pos) { return true; }

        /** 부수는 속도를 정한 뒤 BlockDamageEvent(Paper): null 이면 취소(부수기 시작 안 함), 아니면 처리기가 정한 instaBreak. */
        default Boolean blockDamage(BlockLevel level, Pos pos, boolean instaBreak) { return instaBreak; }

        /** 부수기를 도중에 그만둠(BlockDamageAbortEvent). */
        default void blockDamageAbort(BlockLevel level, Pos pos) {}

        /**
         * 클라이언트 캐기 예측 배율: 클라이언트가 이 칸을 서버와 같은 속도로 캐도록 플레이어 block_break_speed 를 그 플레이어에게만 factor 배로 보인다
         * (1 이면 진짜 값으로 되돌림). 다른 모양으로 보이는 사용자 블록만 1 이 아니다.
         */
        default void clientBreakSpeed(double factor) {}
    }

    /** BlockBreakEvent 가 정한 것: 허가, setDropItems, 떨굴 경험치. */
    public record BreakDecision(boolean allowed, boolean dropItems, int exp) {}

    private int gameTicks;
    private boolean isDestroyingBlock;
    private int destroyProgressStart;
    private Pos destroyPos = Pos.ZERO;
    private boolean hasDelayedDestroy;
    private Pos delayedDestroyPos = Pos.ZERO;
    private int delayedTickStart;
    private int lastSentState = -1;

    public int gameTicks() { return gameTicks; }

    public boolean isDestroyingBlock() { return isDestroyingBlock; }

    public boolean hasDelayedDestroy() { return hasDelayedDestroy; }

    /**
     * handleBlockBreakAction(pos, action, face, maxBuildHeight, sequence). ack 는 부르는 쪽이 이 뒤에 보낸다.
     * mayInteract: 스폰 보호·월드 보더 판정 결과(ServerLevel.mayInteract).
     */
    public void handleAction(BlockLevel level, BreakerActor player, Host host, Pos pos, int action, int maxBuildHeight, boolean mayInteract) {
        if (!player.canInteractWithBlock(pos, 1.0)) return;   // "too far" — 패킷 없음
        if (pos.y() >= maxBuildHeight) {
            host.sendBlockUpdate(level, pos);   // "too high"
            level.antiXrayLeftClick(pos);
            return;
        }
        switch (action) {
            case START_DESTROY_BLOCK -> {
                if (!mayInteract) {
                    host.sendBlockUpdate(level, pos);
                    return;
                }
                if (!host.allowStartDestroy(level, pos)) {
                    host.sendBlockUpdate(level, pos);
                    return;
                }
                if (player.isCreative()) {
                    destroyAndAck(level, player, host, pos);
                    return;
                }
                if (player.blockActionRestricted(level, pos)) {
                    host.sendBlockUpdate(level, pos);
                    return;
                }
                destroyProgressStart = gameTicks;
                float f = 1.0F;
                int state = level.getBlockState(pos);
                boolean air = BlockInfo.get().isAir(state);
                if (!air) {
                    // TODO(인챈트 효과): EnchantmentHelper.onHitBlock(손 아이템 hit_block 효과 — 바닐라 인챈트에는 없다)
                    BlockBehavior b = BlockBehaviors.at(level, pos, state);
                    b.attack(state, level, pos, player);
                    f = b.getDestroyProgress(state, player, level, pos);
                }
                Boolean insta = host.blockDamage(level, pos, f >= 1.0F);   // Paper: 공기여도 f 는 1.0 으로 넘어간다
                if (insta == null) return;
                if (!air && insta) {
                    setClientBreakSpeed(host, 1.0);
                    destroyAndAck(level, player, host, pos);
                } else {
                    if (isDestroyingBlock) host.sendBlockUpdate(level, destroyPos);   // 다른 블록을 시작함(클라 즉시 파괴를 서버가 거부)
                    isDestroyingBlock = true;
                    destroyPos = pos;
                    setClientBreakSpeed(host, air ? 1.0 : CustomBlockHooks.breakSpeedFactor(level, pos, state, player, f));
                    int i = (int) (f * 10.0F);
                    level.destroyBlockProgress(player.entityId(), pos, i);
                    lastSentState = i;
                }
            }
            case STOP_DESTROY_BLOCK -> {
                if (pos.equals(destroyPos)) {
                    int j = gameTicks - destroyProgressStart;
                    int state = level.getBlockState(pos);
                    if (!BlockInfo.get().isAir(state)) {
                        float f = BlockBehaviors.at(level, pos, state).getDestroyProgress(state, player, level, pos) * (float) (j + 1);
                        if (f >= 0.7F) {
                            isDestroyingBlock = false;
                            setClientBreakSpeed(host, 1.0);
                            level.destroyBlockProgress(player.entityId(), pos, -1);
                            destroyAndAck(level, player, host, pos);
                            return;
                        }
                        if (!hasDelayedDestroy) {
                            isDestroyingBlock = false;
                            setClientBreakSpeed(host, 1.0);
                            hasDelayedDestroy = true;
                            delayedDestroyPos = pos;
                            delayedTickStart = destroyProgressStart;
                        }
                    }
                }
            }
            case ABORT_DESTROY_BLOCK -> {
                isDestroyingBlock = false;
                setClientBreakSpeed(host, 1.0);
                if (!destroyPos.equals(pos)) level.destroyBlockProgress(player.entityId(), destroyPos, -1);   // 바닐라는 경고 로그도 남긴다
                level.destroyBlockProgress(player.entityId(), pos, -1);
                host.blockDamageAbort(level, pos);
            }
            default -> { return; }
        }
        level.antiXrayLeftClick(pos);
    }

    /** ServerPlayerGameMode.tick 의 부수기 부분 — 매 틱 플레이어 틱에서. 행위자는 부수는 중일 때만 만든다. */
    public void tick(BlockLevel level, java.util.function.Supplier<BreakerActor> actor, Host host) {
        gameTicks++;
        if (!hasDelayedDestroy && !isDestroyingBlock) return;
        BreakerActor player = actor.get();
        if (player == null) return;
        tick(level, player, host);
    }

    private void tick(BlockLevel level, BreakerActor player, Host host) {
        if (hasDelayedDestroy) {
            if (!host.owns(delayedDestroyPos)) return;
            int state = level.getBlockState(delayedDestroyPos);
            if (BlockInfo.get().isAir(state)) {
                hasDelayedDestroy = false;
            } else {
                float f = incrementDestroyProgress(level, player, state, delayedDestroyPos, delayedTickStart);
                if (f >= 1.0F) {
                    hasDelayedDestroy = false;
                    destroyBlock(level, player, host, delayedDestroyPos);
                }
            }
        } else if (isDestroyingBlock) {
            if (!host.owns(destroyPos)) return;
            int state = level.getBlockState(destroyPos);
            if (BlockInfo.get().isAir(state)) {
                level.destroyBlockProgress(player.entityId(), destroyPos, -1);
                lastSentState = -1;
                isDestroyingBlock = false;
                setClientBreakSpeed(host, 1.0);
            } else {
                incrementDestroyProgress(level, player, state, destroyPos, destroyProgressStart);
            }
        }
    }

    /** 지금 클라이언트에 보인 캐기 배율(1 = 진짜 값). 같은 값이면 다시 보내지 않는다. */
    private double clientBreakSpeed = 1.0;

    private void setClientBreakSpeed(Host host, double factor) {
        if (factor == clientBreakSpeed) return;
        clientBreakSpeed = factor;
        host.clientBreakSpeed(factor);
    }

    private float incrementDestroyProgress(BlockLevel level, BreakerActor player, int state, Pos pos, int startTick) {
        int i = gameTicks - startTick;
        float f = BlockBehaviors.at(level, pos, state).getDestroyProgress(state, player, level, pos) * (float) (i + 1);
        int j = (int) (f * 10.0F);
        if (j != lastSentState) {
            level.destroyBlockProgress(player.entityId(), pos, j);
            lastSentState = j;
        }
        return f;
    }

    /** destroyAndAck: 못 부수면 블록을 되돌려 보낸다. */
    public void destroyAndAck(BlockLevel level, BreakerActor player, Host host, Pos pos) {
        if (!destroyBlock(level, player, host, pos)) host.sendBlockUpdate(level, pos);
    }

    /**
     * destroyBlock(pos): 손 아이템이 블록을 칠 수 있는가 → 관리자 블록 권한 → 모험 제한 → playerWillDestroy → removeBlock → destroy →
     * (크리에이티브 끝) 맞는 도구 판정·도구 내구도(mineBlock) → 지웠고 맞는 도구면 playerDestroy(드롭).
     */
    public boolean destroyBlock(BlockLevel level, BreakerActor player, Host host, Pos pos) {
        int state = level.getBlockState(pos);
        ItemStack hand = player.itemInHand(BlockActor.MAIN_HAND);
        if (!canAttackBlock(hand, player, level, state, pos)) return false;
        Object blockEntity = level.getBlockEntity(pos);
        BlockBehavior block = BlockBehaviors.at(level, pos, state);
        if (isGameMasterBlock(state) && !player.canUseGameMasterBlocks()) {
            host.sendBlockUpdate(level, pos);   // sendBlockUpdated(pos, state, state, 3)
            return false;
        }
        if (player.blockActionRestricted(level, pos)) return false;
        boolean control = host.controlsBreak();
        BreakDecision decision;
        if (control) {
            // Paper: 크리에이티브가 아니고 맞는 도구면 이벤트에 미리 경험치를 담는다(getExpDrop 의 난수는 취소돼도 쓴 것이다)
            int exp = !player.isCreative() && block.correctToolForDrops(player, B.defaultState(B.block(state)))
                    ? block.expDrop(state, level, pos, hand) : 0;
            decision = host.decideBreak(level, pos, state, exp);
        } else {
            decision = new BreakDecision(host.allowBreak(level, pos, state), true, 0);
        }
        if (!decision.allowed()) {
            host.sendBlockUpdate(level, pos);
            return false;
        }
        java.util.List<org.domi.furnace.server.entity.ItemEntity> captured = control ? new java.util.ArrayList<>() : null;
        java.util.List<org.domi.furnace.server.entity.ItemEntity> prevCapture = control ? level.setCaptureDrops(captured) : null;
        boolean removed;
        try {
            int willState = block.playerWillDestroy(level, pos, state, player);
            removed = level.removeBlock(pos, false);
            if (removed) block.destroy(level, pos, willState);
            if (!player.isCreative()) {
                ItemStack tool = player.itemInHand(BlockActor.MAIN_HAND);
                boolean correct = block.correctToolForDrops(player, willState);
                mineBlock(level, player, willState, pos, tool);
                var enchantHooks = EnchantmentHooks.get();   // 플러그인 마법부여 효과
                if (enchantHooks != null) enchantHooks.mine(level, player, pos, willState, tool);
                var itemHooks = ItemBehaviorHooks.get();   // 플러그인 아이템 동작의 mineBlock
                if (itemHooks != null) itemHooks.mineBlock(level, player, pos, willState, tool);
                if (removed && correct) {
                    java.util.UUID prev = level.setExperienceTrigger(player.uuid());   // Paper popExperience(…, player): 구슬 원인은 부순 플레이어
                    try {
                        if (control) block.playerDestroy(level, player, pos, willState, blockEntity, tool, decision.dropItems(), false);
                        else block.playerDestroy(level, player, pos, willState, blockEntity, tool);
                    } finally {
                        level.setExperienceTrigger(prev);
                    }
                }
            }
        } finally {
            if (control) level.setCaptureDrops(prevCapture);
        }
        if (control) {
            if (decision.dropItems()) {   // 드롭을 껐으면 모아 둔 것(상자 쏟아짐 등)도 버린다 — Paper 와 같다
                for (var e : host.dropItems(level, pos, state, captured)) level.addCapturedDrop(e);
            }
            if (removed && decision.exp() > 0) level.popExperience(pos, decision.exp(), player.uuid());
        }
        return true;
    }

    /**
     * Item.canDestroyBlock: 칼·삼지창·철퇴는 크리에이티브에서 블록을 못 친다, 디버그 막대는 언제나 못 친다 — 대신 다음 속성을 고른다.
     */
    static boolean canAttackBlock(ItemStack hand, BlockActor player, BlockLevel level, int state, Pos pos) {
        String n = ItemTools.itemName(hand);
        if (n.equals("minecraft:debug_stick")) {
            ItemUse.debugStickInteraction(level, player, BlockActor.MAIN_HAND, state, pos, false, hand);
            return false;
        }
        // ItemStack.canDestroyBlock: tool.can_destroy_blocks_in_creative 가 false 인 아이템(검·삼지창·철퇴)은 크리에이티브가 못 부순다
        if (ItemTools.component(hand, ItemTools.TOOL) instanceof java.util.Map<?, ?> tool && Boolean.FALSE.equals(tool.get("can_destroy_blocks_in_creative"))) {
            return !player.isCreative();
        }
        return true;
    }

    private static final int COMMAND_BLOCK = B.id("command_block"), CHAIN_COMMAND_BLOCK = B.id("chain_command_block"),
            REPEATING_COMMAND_BLOCK = B.id("repeating_command_block"), STRUCTURE_BLOCK = B.id("structure_block"), JIGSAW = B.id("jigsaw");

    /** GameMasterBlock: 명령 블록 3종·구조물 블록·직소 블록. */
    public static boolean isGameMasterBlock(int state) {
        int b = B.block(state);
        return b == COMMAND_BLOCK || b == CHAIN_COMMAND_BLOCK || b == REPEATING_COMMAND_BLOCK || b == STRUCTURE_BLOCK || b == JIGSAW;
    }

    /**
     * ItemStack.mineBlock → Item.mineBlock: 도구(tool 컴포넌트)면 경도가 0 이 아닐 때 damage_per_block 만큼 내구도를 깎고 통계 used.
     */
    static void mineBlock(BlockLevel level, BreakerActor player, int state, Pos pos, ItemStack tool) {
        ItemTools.Tool t = ItemTools.tool(tool);
        if (t == null) return;
        int b = B.block(state);
        // ShearsItem.mineBlock: 가위는 경도 0 블록(풀 등)에서도 닳고, 불만 뺀다
        boolean wears = ItemTools.itemName(tool).equals("minecraft:shears") ? b != B.id("fire") && b != B.id("soul_fire")
                : BlockInfo.get().destroyTime(b) != 0.0F;
        if (wears && t.damagePerBlock() > 0) {
            hurtAndBreak(level, player, BlockActor.MAIN_HAND, tool, t.damagePerBlock(), org.domi.furnace.api.event.entity.ItemDamageCause.BLOCK_BREAK, null);
        }
        player.awardStat("minecraft:used:" + ItemTools.itemName(tool));
    }

    /**
     * ItemStack.hurtAndBreak(amount, level, player, MAINHAND): 무한 재료면 그대로, 내구 인챈트(remove_binomial: 레벨/(레벨+1),
     * 갑옷은 2L/(5L+5)… 여기서는 도구라 앞의 것)로 줄인 뒤 깎고, 다 닳으면 하나 줄이고 부서짐 이벤트.
     */
    static void hurtAndBreak(BlockLevel level, BreakerActor player, ItemStack stack, int amount) {
        hurtAndBreak(level, player, BlockActor.MAIN_HAND, stack, amount);
    }

    /** ItemStack.hurtAndBreak(amount, entity, slot): 무한 재료면 그대로, 내구성 확률로 줄이고, 다 닳으면 하나 줄이고 부서짐 이벤트. */
    public static void hurtAndBreak(BlockLevel level, BlockActor player, int hand, ItemStack stack, int amount) {
        hurtAndBreak(level, player, hand, stack, amount, org.domi.furnace.api.event.entity.ItemDamageCause.ITEM_USE, null);
    }

    /** cause·other 는 플러그인 PlayerItemDamageEvent 에 싣는 까닭과 상대 개체. */
    public static void hurtAndBreak(BlockLevel level, BlockActor player, int hand, ItemStack stack, int amount,
                                    org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        hurt(level, player, hand, stack, amount, cause, other, true);
    }

    /** ItemStack.hurtWithoutBreaking(amount, player): 같은 셈으로 깎되 마지막 하나는 남긴다(부서지지 않는다). */
    public static void hurtWithoutBreaking(BlockLevel level, BlockActor player, int hand, ItemStack stack, int amount,
                                           org.domi.furnace.api.event.entity.ItemDamageCause cause) {
        hurt(level, player, hand, stack, amount, cause, null, false);
    }

    private static void hurt(BlockLevel level, BlockActor player, int hand, ItemStack stack, int amount,
                             org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other, boolean canBreak) {
        if (!ItemTools.isDamageable(stack) || player.instabuild()) return;
        if (amount > 0) {
            int original = amount;
            int unbreaking = ItemTools.enchantmentLevel(stack, "minecraft:unbreaking");
            if (unbreaking > 0) {
                boolean armor = org.domi.furnace.server.item.ItemContext.isInTag("minecraft:item", "minecraft:enchantable/armor", stack.itemId());
                float chance = armor ? (2.0F + 2.0F * (unbreaking - 1)) / (10.0F + 5.0F * (unbreaking - 1))
                        : (float) unbreaking / (2.0F + (unbreaking - 1));
                int removed = 0;
                for (int j = 0; j < amount; j++) if (level.random().nextFloat() < chance) removed++;
                amount -= removed;
            }
            // Paper PlayerItemDamageEvent: 내구성으로 줄인 뒤(0 이어도), 깎기 전
            amount = org.domi.furnace.server.entity.ItemDamage.fire(level.gameEvents(), player.handle(), stack, amount, original, cause, other);
            if (amount <= 0) return;
        }
        int newDamage = ItemTools.damage(stack) + amount;
        if (!canBreak) newDamage = Math.min(newDamage, ItemTools.maxDamage(stack) - 1);
        ItemStack damaged = ItemTools.withDamage(stack, newDamage);
        org.domi.furnace.server.entity.AdvTriggers.durability(player.handle(), stack, newDamage);   // 바닐라: 깎기 전 스택으로 item_durability_changed
        if (newDamage >= ItemTools.maxDamage(stack)) {
            org.domi.furnace.server.entity.ItemDamage.broken(level.gameEvents(), player.handle(), damaged);   // Paper PlayerItemBreakEvent
            player.setItemInHand(hand, damaged.withCount(damaged.count() - 1));
            player.onEquippedItemBroken(hand, stack);
        } else {
            player.setItemInHand(hand, damaged);
        }
    }
}

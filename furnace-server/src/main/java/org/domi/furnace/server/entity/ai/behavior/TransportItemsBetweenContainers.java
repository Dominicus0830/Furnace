// 바닐라 TransportItemsBetweenContainers: 원천 상자에서 아이템을 한 번에 16개까지 꺼내 목표 상자에 넣는 행동(구리 골렘).
package org.domi.furnace.server.entity.ai.behavior;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Clip;
import org.domi.furnace.server.block.CollisionContext;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.types.ChestBlock;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.PathfinderMob;
import org.domi.furnace.server.entity.ai.brain.BlockPosTracker;
import org.domi.furnace.server.entity.ai.brain.GlobalPos;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.MemoryStatus;
import org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.Path;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.menu.Stacks;
import org.domi.furnace.server.world.ChestBlockEntity;

@VanillaPort("net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers")
public class TransportItemsBetweenContainers extends Behavior<PathfinderMob> {

    public static final int TARGET_INTERACTION_TIME = 60;

    public enum Interaction { PICKUP_ITEM, PICKUP_NO_ITEM, PLACE_ITEM, PLACE_NO_ITEM }

    private enum State { TRAVELLING, QUEUING, INTERACTING }

    /** 열고 닫는 동작(1·9·60틱). tick = 목표에 닿은 뒤 지난 틱. */
    public interface OnReached {
        void accept(PathfinderMob mob, Target target, int tick);
    }

    /** 목표 하나: 상자 칸·블록 엔티티·고른 때의 상태. */
    public record Target(Pos pos, ChestBlockEntity chest, TransportContainer container, int state) {}

    /** 상자(더블이면 오른쪽이 앞) — 바닐라 ChestBlock.getContainer(ignoreBlocked=false). */
    public static final class TransportContainer {
        private final ChunkLevel level;
        private final List<ChestBlockEntity> parts;

        private TransportContainer(ChunkLevel level, List<ChestBlockEntity> parts) {
            this.level = level;
            this.parts = parts;
        }

        public List<ChestBlockEntity> parts() { return parts; }

        public ChunkLevel level() { return level; }

        private int size() { return parts.size() * ChestBlockEntity.SLOTS; }

        private ChestBlockEntity part(int slot) {
            ChestBlockEntity c = parts.get(slot / ChestBlockEntity.SLOTS);
            if (c.lootTable != null) level.unpackContainerLoot(c);
            return c;
        }

        private ItemStack get(int slot) {
            ItemStack s = part(slot).items[slot % ChestBlockEntity.SLOTS];
            return s == null ? ItemStack.EMPTY : s;
        }

        private void set(int slot, ItemStack s) {
            ChestBlockEntity c = part(slot);
            int max = Math.min(99, ItemStackCodecs.maxStackSize(s));
            c.items[slot % ChestBlockEntity.SLOTS] = s.isEmpty() ? ItemStack.EMPTY : s.count() > max ? s.withCount(max) : s;
            c.setChanged(level);
        }

        private ItemStack remove(int slot, int n) {
            ItemStack cur = get(slot);
            if (cur.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, cur.count());
            ChestBlockEntity c = part(slot);
            c.items[slot % ChestBlockEntity.SLOTS] = k == cur.count() ? ItemStack.EMPTY : cur.withCount(cur.count() - k);
            c.setChanged(level);
            return cur.withCount(k);
        }

        boolean isEmpty() {
            for (int i = 0; i < size(); i++) if (!get(i).isEmpty()) return false;
            return true;
        }

        private void setChanged() {
            for (ChestBlockEntity c : parts) c.setChanged(level);
        }
    }

    private final float speedModifier;
    private final int horizontalSearchDistance, verticalSearchDistance;
    private final IntPredicate sourceBlockType, destinationBlockType;
    private final java.util.function.Predicate<Target> shouldQueueForTarget;
    private final Consumer<PathfinderMob> onStartTravelling;
    private final Map<Interaction, OnReached> onTargetInteractionActions;
    private Target target;
    private State state = State.TRAVELLING;
    private Interaction interaction;
    private int ticksSinceReachingTarget;

    public TransportItemsBetweenContainers(float speedModifier, IntPredicate source, IntPredicate destination, int horizontal, int vertical,
                                           Map<Interaction, OnReached> actions, Consumer<PathfinderMob> onStartTravelling,
                                           java.util.function.Predicate<Target> shouldQueue) {
        super(Map.of(MemoryModuleType.VISITED_BLOCK_POSITIONS, MemoryStatus.REGISTERED,
                MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS, MemoryStatus.REGISTERED,
                MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS, MemoryStatus.VALUE_ABSENT,
                MemoryModuleType.IS_PANICKING, MemoryStatus.VALUE_ABSENT));
        this.speedModifier = speedModifier;
        this.sourceBlockType = source;
        this.destinationBlockType = destination;
        this.horizontalSearchDistance = horizontal;
        this.verticalSearchDistance = vertical;
        this.onTargetInteractionActions = actions;
        this.onStartTravelling = onStartTravelling;
        this.shouldQueueForTarget = shouldQueue;
    }

    @Override
    protected void start(ChunkLevel level, PathfinderMob mob, long gameTime) {
        if (mob.getNavigation() instanceof GroundPathNavigation nav) nav.setCanPathToTargetsBelowSurface(true);
    }

    @Override
    protected boolean checkExtraStartConditions(ChunkLevel level, PathfinderMob mob) { return !mob.isLeashed(); }

    @Override
    protected boolean canStillUse(ChunkLevel level, PathfinderMob mob, long gameTime) {
        return mob.getBrain().getMemory(MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS).isEmpty() && !mob.isPanicking() && !mob.isLeashed();
    }

    @Override
    protected boolean timedOut(PathfinderMob mob) { return false; }

    @Override
    protected void tick(ChunkLevel level, PathfinderMob mob, long gameTime) {
        boolean changed = updateInvalidTarget(level, mob);
        if (target == null) {
            stop(level, mob, gameTime);
        } else if (!changed) {
            if (state == State.QUEUING) onQueuing(level, mob);
            if (state == State.TRAVELLING) onTravel(level, mob);
            if (state == State.INTERACTING) onReached(level, mob);
        }
    }

    private boolean updateInvalidTarget(ChunkLevel level, PathfinderMob mob) {
        if (hasValidTarget(level, mob)) return false;
        stopTargetingCurrentTarget(mob);
        Target found = findTarget(level, mob);
        if (found != null) {
            target = found;
            startTravelling(mob);
            setVisitedBlockPos(mob, level, target.pos());
        } else {
            enterCooldown(mob);
        }
        return true;
    }

    private void onQueuing(ChunkLevel level, PathfinderMob mob) {
        if (!anotherMobInteracting(level, target)) {
            state = State.TRAVELLING;
            walkTowards(mob);
        }
    }

    private void onTravel(ChunkLevel level, PathfinderMob mob) {
        if (withinDistance(3.0, level, target, mob, center(mob)) && anotherMobInteracting(level, target)) {
            stopInPlace(mob);
            state = State.QUEUING;
        } else if (withinDistance(interactionRange(mob), level, target, mob, center(mob))) {
            byContainer(mob, target.container(), () -> interaction = Interaction.PICKUP_ITEM, () -> interaction = Interaction.PICKUP_NO_ITEM,
                    () -> interaction = Interaction.PLACE_ITEM, () -> interaction = Interaction.PLACE_NO_ITEM);
            state = State.INTERACTING;
        } else {
            walkTowards(mob);
        }
    }

    private void onReached(ChunkLevel level, PathfinderMob mob) {
        if (!withinDistance(2.0, level, target, mob, center(mob))) {
            startTravelling(mob);
            return;
        }
        ticksSinceReachingTarget++;
        mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target.pos()));
        stopInPlace(mob);
        if (interaction != null) {
            OnReached action = onTargetInteractionActions.get(interaction);
            if (action != null) action.accept(mob, target, ticksSinceReachingTarget);
        }
        if (ticksSinceReachingTarget >= TARGET_INTERACTION_TIME) {
            TransportContainer container = target.container();
            byContainer(mob, container, () -> pickUp(mob, container), () -> stopTargetingCurrentTarget(mob),
                    () -> putDown(mob, container), () -> stopTargetingCurrentTarget(mob));
            startTravelling(mob);
        }
    }

    private void walkTowards(PathfinderMob mob) {
        if (target != null) BehaviorUtils.setWalkAndLookTargetMemories(mob, target.pos(), speedModifier, 0);
    }

    private void startTravelling(PathfinderMob mob) {
        onStartTravelling.accept(mob);
        state = State.TRAVELLING;
        interaction = null;
        ticksSinceReachingTarget = 0;
    }

    /** doReachedTargetInteraction: 손이 비었으면 꺼내기, 아니면 넣기 — 할 수 있는가에 따라 넷 중 하나. */
    private static void byContainer(PathfinderMob mob, TransportContainer container, Runnable pick, Runnable noPick, Runnable put, Runnable noPut) {
        if (pickingUp(mob)) {
            if (!container.isEmpty()) pick.run();
            else noPick.run();
        } else if (container.isEmpty() || hasHandItem(mob, container)) {
            put.run();
        } else {
            noPut.run();
        }
    }

    private Target findTarget(ChunkLevel level, PathfinderMob mob) {
        Pos at = mob.blockPosition();
        int horizontal = mob.isPassenger() ? 1 : horizontalSearchDistance;
        int vertical = mob.isPassenger() ? 1 : verticalSearchDistance;
        AABB area = new AABB(at.x(), at.y(), at.z(), at.x() + 1.0, at.y() + 1.0, at.z() + 1.0).inflate(horizontal, vertical, horizontal);
        Set<GlobalPos> visited = visited(mob), unreachable = unreachable(mob);
        int radius = Math.floorDiv(horizontal, 16) + 1;
        Target best = null;
        double bestDist = Float.MAX_VALUE;
        for (int cz = (at.z() >> 4) - radius; cz <= (at.z() >> 4) + radius; cz++) {
            for (int cx = (at.x() >> 4) - radius; cx <= (at.x() >> 4) + radius; cx++) {
                var column = level.listenerChunk(cx, cz);   // getChunkNow
                if (column == null) continue;
                for (BlockEntity be : column.blockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity chest)) continue;
                    Pos p = chest.pos();
                    double dx = p.x() + 0.5 - mob.x(), dy = p.y() + 0.5 - mob.y(), dz = p.z() + 0.5 - mob.z();
                    double dist = dx * dx + dy * dy + dz * dz;
                    if (dist >= bestDist || !area.contains(p.x(), p.y(), p.z())) continue;
                    Target t = tryTarget(level, chest);
                    if (t == null || !wanted(mob, t.state()) || alreadyVisited(level, visited, unreachable, t) || chest.lock != null) continue;
                    best = t;
                    bestDist = dist;
                }
            }
        }
        return best;
    }

    private static Target tryTarget(ChunkLevel level, ChestBlockEntity chest) {
        Pos pos = chest.pos();
        int s = level.getBlockState(pos);
        if (!(BlockBehaviors.of(s) instanceof ChestBlock block) || block.menuBlocked(s, level, pos)) return null;
        List<ChestBlockEntity> parts = List.of(chest);
        Pos other = block.doubleChestPartner(level, pos, s);
        if (other != null && level.getBlockEntity(other) instanceof ChestBlockEntity partner) {
            parts = block.isRightChest(s) ? List.of(chest, partner) : List.of(partner, chest);
        }
        return new Target(pos, chest, new TransportContainer(level, parts), s);
    }

    /** getConnectedTargets: 자신과(더블이면) 짝. */
    private static List<Target> connected(ChunkLevel level, Target t) {
        if (BlockBehaviors.of(t.state()) instanceof ChestBlock block && !block.isSingle(t.state())) {
            Pos other = block.connectedPos(t.state(), t.pos());
            if (level.getBlockEntity(other) instanceof ChestBlockEntity chest) {
                Target partner = tryTarget(level, chest);
                if (partner != null) return List.of(t, partner);
            }
        }
        return List.of(t);
    }

    private boolean hasValidTarget(ChunkLevel level, PathfinderMob mob) {
        boolean ok = target != null && wanted(mob, target.state()) && level.getBlockEntity(target.pos()) == target.chest();
        if (ok && !ChestBlock.isChestBlockedAt(level, target.pos())) {
            if (state != State.TRAVELLING) return true;
            if (hasValidTravellingPath(level, mob)) return true;
            markUnreachable(mob, level, target.pos());
        }
        return false;
    }

    private boolean hasValidTravellingPath(ChunkLevel level, PathfinderMob mob) {
        Path path = mob.getNavigation().getPath() == null ? mob.getNavigation().createPath(target.pos(), 0) : mob.getNavigation().getPath();
        double[] from = path == null || path.getEndNode() == null ? new double[] {mob.x(), mob.y(), mob.z()}
                : new double[] {path.getEndNode().x + 0.5, path.getEndNode().y, path.getEndNode().z + 0.5};
        from[1] += mob.boundingBox().getYsize() / 2.0;
        boolean within = withinDistance(interactionRange(mob), level, target, mob, from);
        return path == null && !within || within && canSeeAnySide(level, mob, from, target.pos());
    }

    private static double[] center(PathfinderMob mob) {
        return new double[] {mob.x(), mob.y() + mob.boundingBox().getYsize() / 2.0, mob.z()};
    }

    private static boolean canSeeAnySide(ChunkLevel level, PathfinderMob mob, double[] from, Pos pos) {
        for (int d : Dir.ALL) {
            Clip.Result hit = Clip.clipCollider(level, CollisionContext.of(mob), from[0], from[1], from[2],
                    pos.x() + 0.5 + 0.5 * Dir.DX[d], pos.y() + 0.5 + 0.5 * Dir.DY[d], pos.z() + 0.5 + 0.5 * Dir.DZ[d]);
            if (!hit.miss() && hit.pos().equals(pos)) return true;
        }
        return false;
    }

    private static boolean withinDistance(double range, ChunkLevel level, Target t, PathfinderMob mob, double[] center) {
        AABB box = mob.boundingBox();
        double hx = box.getXsize() / 2.0, hy = box.getYsize() / 2.0, hz = box.getZsize() / 2.0;
        double[] b = BlockBehaviors.of(t.state()).getCollisionShape(t.state(), level, t.pos(), CollisionContext.EMPTY).bounds();
        if (b == null) return false;
        Pos p = t.pos();
        AABB around = new AABB(b[0] - range, b[1] - 0.5, b[2] - range, b[3] + range, b[4] + 0.5, b[5] + range).move(p.x(), p.y(), p.z());
        return around.intersects(center[0] - hx, center[1] - hy, center[2] - hz, center[0] + hx, center[1] + hy, center[2] + hz);
    }

    private static Set<GlobalPos> visited(PathfinderMob mob) {
        return mob.getBrain().getMemory(MemoryModuleType.VISITED_BLOCK_POSITIONS).orElse(Set.of());
    }

    private static Set<GlobalPos> unreachable(PathfinderMob mob) {
        return mob.getBrain().getMemory(MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS).orElse(Set.of());
    }

    private static boolean alreadyVisited(ChunkLevel level, Set<GlobalPos> visited, Set<GlobalPos> unreachable, Target t) {
        for (Target c : connected(level, t)) {
            GlobalPos g = new GlobalPos(level.dimension(), c.pos());
            if (visited.contains(g) || unreachable.contains(g)) return true;
        }
        return false;
    }

    private void setVisitedBlockPos(PathfinderMob mob, ChunkLevel level, Pos pos) {
        Set<GlobalPos> set = new HashSet<>(visited(mob));
        set.add(new GlobalPos(level.dimension(), pos));
        if (set.size() > 10) enterCooldown(mob);
        else mob.getBrain().setMemoryWithExpiry(MemoryModuleType.VISITED_BLOCK_POSITIONS, set, 6000L);
    }

    private void markUnreachable(PathfinderMob mob, ChunkLevel level, Pos pos) {
        Set<GlobalPos> set = new HashSet<>(visited(mob));
        set.remove(new GlobalPos(level.dimension(), pos));
        Set<GlobalPos> lost = new HashSet<>(unreachable(mob));
        lost.add(new GlobalPos(level.dimension(), pos));
        if (lost.size() > 50) {
            enterCooldown(mob);
        } else {
            mob.getBrain().setMemoryWithExpiry(MemoryModuleType.VISITED_BLOCK_POSITIONS, set, 6000L);
            mob.getBrain().setMemoryWithExpiry(MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS, lost, 6000L);
        }
    }

    private boolean wanted(PathfinderMob mob, int blockState) {
        return pickingUp(mob) ? sourceBlockType.test(blockState) : destinationBlockType.test(blockState);
    }

    private static double interactionRange(PathfinderMob mob) {
        Path path = mob.getNavigation().getPath();
        return path != null && path.isDone() ? 1.0 : 0.5;
    }

    private boolean anotherMobInteracting(ChunkLevel level, Target t) {
        for (Target c : connected(level, t)) if (shouldQueueForTarget.test(c)) return true;
        return false;
    }

    private static boolean pickingUp(PathfinderMob mob) { return mob.getMainHandItem().isEmpty(); }

    private static boolean hasHandItem(PathfinderMob mob, TransportContainer container) {
        ItemStack hand = mob.getMainHandItem();
        for (int i = 0; i < container.size(); i++) if (Stacks.isSameItem(container.get(i), hand)) return true;
        return false;
    }

    private void pickUp(PathfinderMob mob, TransportContainer container) {
        ItemStack picked = ItemStack.EMPTY;
        for (int i = 0; i < container.size(); i++) {
            ItemStack s = container.get(i);
            if (!s.isEmpty()) {
                picked = container.remove(i, Math.min(s.count(), 16));
                break;
            }
        }
        mob.setItemSlot(EquipmentSlot.MAINHAND, picked);
        mob.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        container.setChanged();
        clearMemoriesAfterMatchingTargetFound(mob);
    }

    private void putDown(PathfinderMob mob, TransportContainer container) {
        ItemStack left = addItems(mob.getMainHandItem(), container);
        container.setChanged();
        mob.setItemSlot(EquipmentSlot.MAINHAND, left);
        if (left.isEmpty()) clearMemoriesAfterMatchingTargetFound(mob);
        else stopTargetingCurrentTarget(mob);
    }

    private static ItemStack addItems(ItemStack hand, TransportContainer container) {
        for (int i = 0; i < container.size(); i++) {
            ItemStack there = container.get(i);
            if (there.isEmpty()) {
                container.set(i, hand);
                return ItemStack.EMPTY;
            }
            int max = ItemStackCodecs.maxStackSize(there);
            if (Stacks.isSameItemSameComponents(there, hand) && there.count() < max) {
                int room = max - there.count();
                int moved = Math.min(room, hand.count());
                ItemStack grown = there.withCount(there.count() + moved);
                // 바닐라는 손 스택에서 옮긴 수가 아니라 남은 자리만큼 뺀다(음수면 빈 스택)
                hand = hand.count() - room <= 0 ? ItemStack.EMPTY : hand.withCount(hand.count() - room);
                container.set(i, grown);
                if (hand.isEmpty()) return ItemStack.EMPTY;
            }
        }
        return hand;
    }

    private void stopTargetingCurrentTarget(PathfinderMob mob) {
        ticksSinceReachingTarget = 0;
        target = null;
        mob.getNavigation().stop();
        mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

    private void clearMemoriesAfterMatchingTargetFound(PathfinderMob mob) {
        stopTargetingCurrentTarget(mob);
        mob.getBrain().eraseMemory(MemoryModuleType.VISITED_BLOCK_POSITIONS);
        mob.getBrain().eraseMemory(MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS);
    }

    private void enterCooldown(PathfinderMob mob) {
        stopTargetingCurrentTarget(mob);
        mob.getBrain().setMemory(MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS, 140);
        mob.getBrain().eraseMemory(MemoryModuleType.VISITED_BLOCK_POSITIONS);
        mob.getBrain().eraseMemory(MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS);
    }

    @Override
    protected void stop(ChunkLevel level, PathfinderMob mob, long gameTime) {
        startTravelling(mob);
        if (mob.getNavigation() instanceof GroundPathNavigation nav) nav.setCanPathToTargetsBelowSurface(false);
    }

    private static void stopInPlace(PathfinderMob mob) {
        mob.stopInPlace();
        mob.setDeltaMovement(0.0, mob.vy(), 0.0);
    }
}

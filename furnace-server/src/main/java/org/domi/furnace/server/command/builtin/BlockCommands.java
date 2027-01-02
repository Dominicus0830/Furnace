// 바닐라 SetBlockCommand·FillCommand. 좌표·인자는 명령 스레드에서 풀고, 블록을 바꾸는 일은 그 칸 주인 region 스레드에서 한다
// (결과 메시지는 일이 끝난 뒤 전역 스레드에서). /fill 은 영역 전체가 한 region 에 로드돼 있어야 한다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.command.PostMessages;
import org.domi.furnace.server.command.arguments.BlockPosArgument;
import org.domi.furnace.server.command.arguments.BlockPredicateArgument;
import org.domi.furnace.server.command.arguments.BlockStateArgument;
import org.domi.furnace.server.command.brigadier.ArgumentBuilder;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.Dynamic2CommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.commands.SetBlockCommand", "net.minecraft.server.commands.FillCommand"})
public final class BlockCommands {

    private BlockCommands() {}

    private static final SimpleCommandExceptionType SETBLOCK_FAILED = new SimpleCommandExceptionType(Text.translatable("commands.setblock.failed"));
    private static final SimpleCommandExceptionType FILL_FAILED = new SimpleCommandExceptionType(Text.translatable("commands.fill.failed"));
    private static final Dynamic2CommandExceptionType FILL_TOO_BIG =
            new Dynamic2CommandExceptionType((max, given) -> Text.translatable("commands.fill.toobig", max, given));

    enum Mode { REPLACE, OUTLINE, HOLLOW, DESTROY }

    // ------------------------------------------------------------------ setblock

    public static void registerSetBlock(CommandDispatcher<CommandSource> d) {
        BlockPredicateArgument.Predicate keep = (level, pos) -> level.isEmptyBlock(pos);
        d.register(literal("setblock").requires(CommandSource.needs(2))
                .then(argument("pos", BlockPosArgument.blockPos())
                        .then(argument("block", BlockStateArgument.block())
                                .executes(c -> setBlock(c, Mode.REPLACE, null, false))
                                .then(literal("destroy").executes(c -> setBlock(c, Mode.DESTROY, null, false)))
                                .then(literal("keep").executes(c -> setBlock(c, Mode.REPLACE, keep, false)))
                                .then(literal("replace").executes(c -> setBlock(c, Mode.REPLACE, null, false)))
                                .then(literal("strict").executes(c -> setBlock(c, Mode.REPLACE, null, true))))));
    }

    private static int setBlock(CommandContext<CommandSource> c, Mode mode, BlockPredicateArgument.Predicate filter, boolean strict) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        int[] p = BlockPosArgument.getBlockPos(c, "pos");
        BlockStateArgument.BlockInput input = BlockStateArgument.getBlock(c, "block");
        Pos pos = new Pos(p[0], p[1], p[2]);
        PostMessages post = new PostMessages();
        return post.finish(source, EntityOps.atRegionQuick(source.level(), pos.x(), pos.z(), region -> {
            {
                RegionLevel level = region.level();
                checkLoaded(level, pos);
                if (filter != null && !filter.test(level, pos)) throw SETBLOCK_FAILED.create();
                boolean place;
                if (mode == Mode.DESTROY) {
                    level.destroyBlock(pos, true);
                    place = !B.isAir(input.state()) || !level.isEmptyBlock(pos);
                } else {
                    place = true;
                }
                int old = level.getBlockState(pos);
                if (place && !place(level, pos, input, flags(strict))) throw SETBLOCK_FAILED.create();
                if (!strict) level.updateNeighboursOnBlockSet(pos, old);
                post.success(source, () -> Text.translatable("commands.setblock.success", pos.x(), pos.y(), pos.z()), true);
                return 1;
            }
        }));
    }

    // ------------------------------------------------------------------ fill

    public static void registerFill(CommandDispatcher<CommandSource> d) {
        BlockPredicateArgument.Predicate keep = (level, pos) -> level.isEmptyBlock(pos);
        d.register(literal("fill").requires(CommandSource.needs(2))
                .then(argument("from", BlockPosArgument.blockPos())
                        .then(argument("to", BlockPosArgument.blockPos())
                                .then(modes(argument("block", BlockStateArgument.block()), c -> null)
                                        .then(literal("replace")
                                                .executes(c -> fill(c, Mode.REPLACE, null, false))
                                                .then(modes(argument("filter", BlockPredicateArgument.blockPredicate()),
                                                        c -> BlockPredicateArgument.getBlockPredicate(c, "filter"))))
                                        .then(literal("keep").executes(c -> fill(c, Mode.REPLACE, keep, false)))))));
    }

    @FunctionalInterface
    private interface FilterArgument {
        BlockPredicateArgument.Predicate get(CommandContext<CommandSource> c) throws CommandSyntaxException;
    }

    /** 바닐라 wrapWithMode: 블록(또는 필터) 뒤에 붙는 outline·hollow·destroy·strict. */
    private static <T extends ArgumentBuilder<CommandSource, T>> T modes(T node, FilterArgument filter) {
        node.executes(c -> fill(c, Mode.REPLACE, filter.get(c), false));
        node.then(literal("outline").executes(c -> fill(c, Mode.OUTLINE, filter.get(c), false)));
        node.then(literal("hollow").executes(c -> fill(c, Mode.HOLLOW, filter.get(c), false)));
        node.then(literal("destroy").executes(c -> fill(c, Mode.DESTROY, filter.get(c), false)));
        node.then(literal("strict").executes(c -> fill(c, Mode.REPLACE, filter.get(c), true)));
        return node;
    }

    private static int fill(CommandContext<CommandSource> c, Mode mode, BlockPredicateArgument.Predicate filter, boolean strict) throws CommandSyntaxException {
        CommandSource source = c.getSource();
        int[] a = BlockPosArgument.getBlockPos(c, "from"), b = BlockPosArgument.getBlockPos(c, "to");
        BlockStateArgument.BlockInput input = BlockStateArgument.getBlock(c, "block");
        Pos from = new Pos(a[0], a[1], a[2]), to = new Pos(b[0], b[1], b[2]);
        int minX = Math.min(a[0], b[0]), minY = Math.min(a[1], b[1]), minZ = Math.min(a[2], b[2]);
        int maxX = Math.max(a[0], b[0]), maxY = Math.max(a[1], b[1]), maxZ = Math.max(a[2], b[2]);
        PostMessages post = new PostMessages();
        boolean small = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1) <= SMALL_FILL;
        EntityOps.RegionTask<Integer> body = region -> {
            {
                RegionLevel level = region.level();
                checkLoaded(level, from);
                checkLoaded(level, to);
                long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
                int limit = level.gameRuleInt("commandModificationBlockLimit");
                if (volume > limit) throw FILL_TOO_BIG.create(limit, volume);
                // 바닐라는 사이의 청크를 동기로 불러오지만, 여기선 영역 전체가 이 region 에 로드돼 있어야 한다.
                for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                    for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                        if (!level.hasChunkAt(new Pos(cx << 4, minY, cz << 4))) throw BlockPosArgument.ERROR_NOT_LOADED.create();
                    }
                }
                int count = fillArea(level, minX, minY, minZ, maxX, maxY, maxZ, mode, filter, input, strict);
                if (count == 0) throw FILL_FAILED.create();
                int n = count;
                post.success(source, () -> Text.translatable("commands.fill.success", n), true);
                return n;
            }
        };
        return post.finish(source, small ? EntityOps.atRegionQuick(source.level(), minX, minZ, body) : EntityOps.atRegion(source.level(), minX, minZ, body));
    }

    /** 이만큼까지의 /fill 은 함수 파일에서 줄줄이 부르는 작은 채우기로 보고 setblock 처럼 그 자리에서 돌린다(약 3ms 이하). 큰 것은 전역 스레드를 붙잡지 않게 보낸다. */
    private static final int SMALL_FILL = 4096;

    /**
     * 바닐라 fillBlocks 본문: 상자를 z → y → x 순으로 놓은 뒤(strict 가 아니면) 바뀐 칸마다 updateNeighboursOnBlockSet. 바뀐 칸 수
     * (destroy 로 부순 칸은 놓지 못해도 센다). 상자 전체가 이 region 에 로드돼 있어야 한다.
     */
    static int fillArea(RegionLevel level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Mode mode,
                        BlockPredicateArgument.Predicate filter, BlockStateArgument.BlockInput input, boolean strict) {
        record Updated(Pos pos, int oldState) { }
        List<Updated> changed = new ArrayList<>();
        int count = 0;
        int air = B.defaultState("minecraft:air");
        for (int z = minZ; z <= maxZ; z++) for (int y = minY; y <= maxY; y++) for (int x = minX; x <= maxX; x++) {   // BlockPos.betweenClosed
            Pos pos = new Pos(x, y, z);
            if (filter != null && !filter.test(level, pos)) continue;
            int old = level.getBlockState(pos);
            boolean destroyed = mode == Mode.DESTROY && level.destroyBlock(pos, true);
            boolean edge = x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ;
            BlockStateArgument.BlockInput what = switch (mode) {
                case REPLACE, DESTROY -> input;
                case OUTLINE -> edge ? input : null;
                case HOLLOW -> edge ? input : new BlockStateArgument.BlockInput(air, null);
            };
            if (what == null || !place(level, pos, what, flags(strict))) {
                if (destroyed) count++;
                continue;
            }
            if (!strict) changed.add(new Updated(pos, old));
            count++;
        }
        for (Updated u : changed) level.updateNeighboursOnBlockSet(u.pos(), u.oldState());
        return count;
    }

    // ------------------------------------------------------------------ 공통

    /** BlockPosArgument.getLoadedBlockPos: 이 region 에 로드돼 있고 월드 안이어야. */
    private static void checkLoaded(BlockLevel level, Pos pos) throws CommandSyntaxException {
        if (!level.hasChunkAt(pos)) throw BlockPosArgument.ERROR_NOT_LOADED.create();
        if (!level.isInWorldBounds(pos)) throw BlockPosArgument.ERROR_OUT_OF_WORLD.create();
    }

    /** setblock·fill 의 놓기 플래그: 블록 엔티티 부작용(내용물 쏟기)은 건너뛰고, strict 면 모양 맞춤·놓일 때 동작·이웃 알림도 없다. */
    private static int flags(boolean strict) {
        return BlockLevel.UPDATE_CLIENTS | BlockLevel.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS
                | (strict ? BlockLevel.UPDATE_KNOWN_SHAPE | BlockLevel.UPDATE_SUPPRESS_DROPS | BlockLevel.UPDATE_SKIP_PLACE : 0);
    }

    /** BlockInput.place(level, pos, flags): 이웃 모양으로 맞춘 상태(공기가 되면 원래 상태)를 놓는다. 블록 엔티티 내용이 바뀌어도 참. */
    private static boolean place(BlockLevel level, Pos pos, BlockStateArgument.BlockInput input, int flags) {
        int s = (flags & BlockLevel.UPDATE_KNOWN_SHAPE) != 0 ? input.state() : B.updateFromNeighbourShapes(input.state(), level, pos);
        if (B.isAir(s)) s = input.state();
        s = input.overwriteWithDefined(s);
        CloneCommand.clearCustom(level, pos);
        boolean changed = level.setBlock(pos, s, flags);
        if (input.nbt() instanceof NbtCompound tag && level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BlockEntity be) {
            NbtCompound before = be.saveWithoutMetadata();
            be.loadWithComponentsInLevel(level, (NbtCompound) NbtTags.freeze(NbtTags.copy(tag)));
            if (!NbtTags.equal(be.saveWithoutMetadata(), before)) {
                changed = true;
                be.setChanged(level);
                level.sendBlockUpdated(pos);
            }
        }
        return changed;
    }
}

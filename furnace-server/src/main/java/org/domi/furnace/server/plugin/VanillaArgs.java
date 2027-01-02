// 플러그인 명령의 바닐라 인자 형(Paper VanillaArgumentProviderImpl 자리): API VanillaArg → 서버 인자 형, 읽은 서버 값 → API 값.
// Paper 처럼 읽는 순간 값으로 바꾸고(없는 차원 오류도 읽기 오류), 출처가 있어야 끝나는 값(선택자·좌표·프로필)은 resolve(출처) 로 푼다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.command.CommandSourceView;
import org.domi.furnace.api.command.VanillaArg;
import org.domi.furnace.api.math.Vector3d;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.BlockPosArgument;
import org.domi.furnace.server.command.arguments.BlockStateArgument;
import org.domi.furnace.server.command.arguments.ComponentArgument;
import org.domi.furnace.server.command.arguments.DimensionArgument;
import org.domi.furnace.server.command.arguments.EntityAnchorArgument;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.EntitySelector;
import org.domi.furnace.server.command.arguments.FloatRangeArgument;
import org.domi.furnace.server.command.arguments.GameModeArgument;
import org.domi.furnace.server.command.arguments.GameProfileArgument;
import org.domi.furnace.server.command.arguments.HeightmapTypeArgument;
import org.domi.furnace.server.command.arguments.IntRangeArgument;
import org.domi.furnace.server.command.arguments.ItemArgument;
import org.domi.furnace.server.command.arguments.ItemPredicateArgument;
import org.domi.furnace.server.command.arguments.MessageArgument;
import org.domi.furnace.server.command.arguments.MinMaxBounds;
import org.domi.furnace.server.command.arguments.ResourceLocationArgument;
import org.domi.furnace.server.command.arguments.ScoreboardArguments;
import org.domi.furnace.server.command.arguments.TemplateArguments;
import org.domi.furnace.server.command.arguments.TimeArgument;
import org.domi.furnace.server.command.arguments.UuidArgument;
import org.domi.furnace.server.command.arguments.Vec3Argument;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.scores.ChatFormatting;
import org.domi.furnace.server.scores.DisplaySlot;
import org.domi.furnace.server.scores.ObjectiveCriteria;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.HeightmapType;

final class VanillaArgs {

    private VanillaArgs() {}

    /** 서버 인자 형(클라이언트에 보낼 번호·속성·예시·자동완성까지 바닐라 것). */
    static ArgumentType<?> type(CommandBuilder.ArgType.Vanilla v) {
        return switch (v.kind()) {
            case ENTITY -> EntityArgument.entity();
            case ENTITIES -> EntityArgument.entities();
            case PLAYER -> EntityArgument.player();
            case PLAYERS -> EntityArgument.players();
            case GAME_PROFILE -> GameProfileArgument.gameProfile();
            case BLOCK_POS -> BlockPosArgument.blockPos();
            case VEC3 -> Vec3Argument.vec3(v.option() != 0);
            case ROTATION -> org.domi.furnace.server.command.arguments.RotationArgument.rotation();
            case VEC2 -> org.domi.furnace.server.command.arguments.Vec2Argument.vec2(v.option() != 0);
            case BLOCK_PREDICATE -> org.domi.furnace.server.command.arguments.BlockPredicateArgument.blockPredicate();
            case BLOCK_STATE -> BlockStateArgument.block();
            case ITEM_STACK -> ItemArgument.item();
            case ITEM_PREDICATE -> ItemPredicateArgument.itemPredicate();
            case COLOR -> ScoreboardArguments.color();
            case COMPONENT -> ComponentArgument.textComponent();
            case STYLE -> ScoreboardArguments.style();
            case MESSAGE -> MessageArgument.message();
            case SCOREBOARD_SLOT -> ScoreboardArguments.displaySlot();
            case RESOURCE_LOCATION -> ResourceLocationArgument.id();
            case INT_RANGE -> IntRangeArgument.intRange();
            case FLOAT_RANGE -> FloatRangeArgument.floatRange();
            case DIMENSION -> DimensionArgument.dimension();
            case GAME_MODE -> GameModeArgument.gameMode();
            case HEIGHTMAP -> HeightmapTypeArgument.heightmap();
            case UUID -> UuidArgument.uuid();
            case OBJECTIVE_CRITERIA -> ScoreboardArguments.criteria();
            case ENTITY_ANCHOR -> EntityAnchorArgument.anchor();
            case TIME -> TimeArgument.time(v.option());
            case TEMPLATE_MIRROR -> TemplateArguments.mirror();
            case TEMPLATE_ROTATION -> TemplateArguments.rotation();
            case COLUMN_POS -> org.domi.furnace.server.command.arguments.ColumnPosArgument.columnPos();
            case ANGLE -> org.domi.furnace.server.command.arguments.AngleArgument.angle();
            case SWIZZLE -> org.domi.furnace.server.command.arguments.SwizzleArgument.swizzle();
            case HEX_COLOR -> org.domi.furnace.server.command.arguments.HexColorArgument.hexColor();
            case RESOURCE -> org.domi.furnace.server.command.arguments.ResourceArgument.resource(v.registry());
            // 제안은 클라이언트가 동기화받은 레지스트리로 스스로 한다
            case RESOURCE_KEY -> org.domi.furnace.server.command.arguments.ResourceKeyArgument.key(v.registry(), List::of);
        };
    }

    /**
     * 트리 노드의 바닐라 인자(Paper NativeWrapperArgumentType): 읽으면서 API 값으로 바꾸고(바꾸기 오류도 읽기 오류), 클라이언트·자동완성·예시는 바닐라 형 그대로.
     */
    record Native(PluginHost host, CommandBuilder.ArgType.Vanilla spec, ArgumentType<?> base) implements ArgumentType<Object> {
        @Override
        public Object parse(StringReader reader) throws CommandSyntaxException { return toApi(host, spec, base.parse(reader)); }

        @Override
        public <S> java.util.concurrent.CompletableFuture<org.domi.furnace.server.command.brigadier.Suggestions> listSuggestions(
                org.domi.furnace.server.command.brigadier.CommandContext<S> context, org.domi.furnace.server.command.brigadier.SuggestionsBuilder builder) {
            return base.listSuggestions(context, builder);
        }

        @Override
        public java.util.Collection<String> getExamples() { return base.getExamples(); }

        @Override
        public String networkId() { return base.networkId(); }

        @Override
        public void writeProperties(io.netty.buffer.ByteBuf buf) { base.writeProperties(buf); }
    }

    /** reader 의 커서에서 읽어 API 값으로(Paper NativeWrapperArgumentType.parse). */
    static Object parse(PluginHost host, CommandBuilder.ArgType.Vanilla v, CommandBuilder.ArgReader reader) {
        StringReader sr = new StringReader(reader.input());
        sr.setCursor(reader.cursor());
        try {
            Object value = toApi(host, v, type(v).parse(sr));
            reader.cursor(sr.getCursor());
            return value;
        } catch (CommandSyntaxException e) {
            throw error(e);
        }
    }

    /** 바닐라 형의 자동완성(Paper NativeWrapperArgumentType.listSuggestions) — 문맥은 출처만 든 빈 문맥. */
    static java.util.concurrent.CompletableFuture<List<CommandBuilder.Suggestion>> suggest(PluginHost host, CommandBuilder.ArgType.Vanilla v,
                                                                                          CommandSourceView view, String input, int start) {
        if (start < 0 || start > input.length()) throw new IndexOutOfBoundsException("start " + start + " outside the input");
        CommandSource src = view == null ? null : source(host, view);
        var ctx = new org.domi.furnace.server.command.brigadier.CommandContext<CommandSource>(src, input, java.util.Map.of(), null, null, List.of(),
                org.domi.furnace.server.command.brigadier.StringRange.at(start), null, null, false);
        return type(v).listSuggestions(ctx, new org.domi.furnace.server.command.brigadier.SuggestionsBuilder(input, start)).thenApply(s -> {
            List<CommandBuilder.Suggestion> out = new ArrayList<>(s.getList().size());
            for (var x : s.getList()) {
                out.add(new CommandBuilder.Suggestion(x.getRange().start(), x.getRange().end(), x.getText(), x.getTooltip(),
                        x instanceof org.domi.furnace.server.command.brigadier.IntegerSuggestion));
            }
            return out;
        });
    }

    static CommandParseException error(CommandSyntaxException e) {
        return new CommandParseException(e.getRawMessage(), e.getInput(), e.getInput() == null ? -1 : e.getCursor());
    }

    private static Object toApi(PluginHost host, CommandBuilder.ArgType.Vanilla v, Object raw) throws CommandSyntaxException {
        return switch (v.kind()) {
            case ENTITY, ENTITIES, PLAYER, PLAYERS -> new Selector(host, v.kind(), (EntitySelector) raw);
            case GAME_PROFILE -> profiles(host, (GameProfileArgument.Result) raw);
            case BLOCK_POS -> blockPos(host, (BlockPosArgument.Coordinates) raw);
            case VEC3 -> position(host, (BlockPosArgument.Coordinates) raw);
            case VEC2, COLUMN_POS -> {
                org.domi.furnace.server.command.arguments.WorldCoordinates c = (org.domi.furnace.server.command.arguments.WorldCoordinates) raw;
                yield (VanillaArg.Coordinates) view -> {
                    double[] p = c.getPosition(source(host, view));
                    return new Vector3d(p[0], p[1], p[2]);
                };
            }
            case ROTATION -> {
                var r = (org.domi.furnace.server.command.arguments.RotationArgument.Rotation) raw;
                yield (VanillaArg.Coordinates) view -> {
                    var v2 = r.get(source(host, view));
                    return new Vector3d(v2.x(), v2.y(), 0);
                };
            }
            case BLOCK_PREDICATE -> blockCondition((org.domi.furnace.server.command.arguments.BlockPredicateArgument.Predicate) raw);
            case ANGLE -> {
                var angle = (org.domi.furnace.server.command.arguments.AngleArgument.SingleAngle) raw;
                yield (VanillaArg.Angle) view -> angle.getAngle(source(host, view));
            }
            case SWIZZLE -> {
                java.util.Set<String> axes = new java.util.LinkedHashSet<>();
                for (Object axis : (java.util.EnumSet<?>) raw) axes.add(axis.toString().toLowerCase(java.util.Locale.ROOT));
                yield java.util.Collections.unmodifiableSet(axes);
            }
            case HEX_COLOR -> raw;
            case BLOCK_STATE -> {
                BlockStateArgument.BlockInput in = (BlockStateArgument.BlockInput) raw;
                var tag = in.nbt() instanceof org.domi.furnace.server.net.io.nbt.NbtCompound c ? ApiNbt.toApi(c) : null;
                yield new VanillaArg.BlockInput(ApiConvert.block(in.state(), host.core().world().blockRegistry()), tag);
            }
            case ITEM_STACK -> ApiConvert.item(((ItemArgument.ItemInput) raw).createItemStack(1, true), host.core().world().itemRegistry());
            case ITEM_PREDICATE -> {
                ItemPredicateArgument.Result r = (ItemPredicateArgument.Result) raw;
                yield (Predicate<org.domi.furnace.api.item.ItemStack>) item -> r.test(ApiConvert.item(item));
            }
            case COLOR -> ((ChatFormatting) raw).key();
            case COMPONENT, STYLE, UUID, TIME -> raw;
            case MESSAGE -> new Message((MessageArgument.Message) raw);
            case SCOREBOARD_SLOT -> ((DisplaySlot) raw).key();
            case RESOURCE_LOCATION, RESOURCE, RESOURCE_KEY -> raw.toString();
            case INT_RANGE, FLOAT_RANGE -> new VanillaArg.Range(((MinMaxBounds) raw).min(), ((MinMaxBounds) raw).max());
            case DIMENSION -> {
                // Paper world(): DimensionArgument#getDimension 처럼 서버에 없는 차원은 argument.dimension.invalid(읽기 오류)
                ResourceId id = (ResourceId) raw;
                String key = id.namespace() + ":" + id.path();
                if (host.core().world(key) == null) throw DimensionArgument.ERROR_INVALID_VALUE.create(key);
                yield host.worldHandle(key);
            }
            case GAME_MODE -> org.domi.furnace.api.entity.GameMode.byId(((GameMode) raw).id());
            case HEIGHTMAP -> ((HeightmapType) raw).name();
            case OBJECTIVE_CRITERIA -> ((ObjectiveCriteria) raw).name();
            case ENTITY_ANCHOR -> ((EntityAnchorArgument.Anchor) raw).name();
            case TEMPLATE_MIRROR -> TemplateArguments.mirror().enumName((Integer) raw);
            case TEMPLATE_ROTATION -> TemplateArguments.rotation().enumName((Integer) raw);
        };
    }

    // ---- 출처로 푸는 값

    /** API 출처 → 서버 출처(서버가 준 자리면 그대로, 아니면 보낸 쪽 출처에 자리만 바꾼 것). */
    static CommandSource source(PluginHost host, CommandSourceView view) {
        if (view instanceof PluginCommandNodes.View v) return v.src;
        return PluginCommandNodes.toSource(host, host.source(view.sender()), view);
    }

    private static VanillaArg.Profiles profiles(PluginHost host, GameProfileArgument.Result r) {
        return view -> {
            try {
                List<org.domi.furnace.api.entity.ProfileData> out = new ArrayList<>();
                for (GameProfile p : r.getNames(source(host, view))) out.add(PluginHost.profileData(p));
                return out;
            } catch (CommandSyntaxException e) {
                throw error(e);
            }
        };
    }

    private static VanillaArg.BlockCoordinates blockPos(PluginHost host, BlockPosArgument.Coordinates c) {
        // 바닐라 Coordinates.getBlockPos = BlockPos.containing(getPosition)
        return view -> {
            double[] p = c.getPosition(source(host, view));
            return new org.domi.furnace.api.world.BlockPos((int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]));
        };
    }

    private static VanillaArg.BlockCondition blockCondition(org.domi.furnace.server.command.arguments.BlockPredicateArgument.Predicate predicate) {
        return (world, pos) -> {
            WorldHandle w = (WorldHandle) world;
            if (!w.handle().isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) return null;
            var region = w.ownedRegion(pos, "BlockInWorldPredicate#testBlock");
            if (region == null || !region.chunkLoaded(new org.domi.furnace.server.world.ChunkPos(pos.x() >> 4, pos.z() >> 4))) return null;
            return predicate.test(region.level(), new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()));
        };
    }

    private static VanillaArg.Coordinates position(PluginHost host, BlockPosArgument.Coordinates c) {
        return view -> {
            double[] p = c.getPosition(source(host, view));
            return new Vector3d(p[0], p[1], p[2]);
        };
    }

    /** 엔티티 선택자(Paper entity/entities/player/players 의 resolve). */
    static final class Selector implements VanillaArg.Selector {
        private final PluginHost host;
        private final VanillaArg kind;
        private final EntitySelector selector;

        Selector(PluginHost host, VanillaArg kind, EntitySelector selector) {
            this.host = host;
            this.kind = kind;
            this.selector = selector;
        }

        @Override
        public String onlyType() { return selector.onlyType(); }

        @Override
        public List<org.domi.furnace.api.entity.Entity> resolve(CommandSourceView view) {
            CommandSource src = source(host, view);
            try {
                return switch (kind) {
                    case PLAYER -> List.of(host.player(selector.findSinglePlayer(src)));
                    case PLAYERS -> {
                        List<org.domi.furnace.api.entity.Entity> out = new ArrayList<>();
                        for (Player p : selector.findPlayers(src)) out.add(host.player(p));
                        yield out;
                    }
                    case ENTITY -> {
                        // 바닐라 findSingleEntity
                        List<Rider> list = riders(src);
                        if (list.isEmpty()) throw EntitySelector.NO_ENTITIES_FOUND.create();
                        if (list.size() > 1) throw EntityArgument.ERROR_NOT_SINGLE_ENTITY.create();
                        yield List.of(handle(list.get(0)));
                    }
                    default -> {
                        List<org.domi.furnace.api.entity.Entity> out = new ArrayList<>();
                        for (Rider r : riders(src)) out.add(handle(r));
                        yield out;
                    }
                };
            } catch (CommandSyntaxException e) {
                throw error(e);
            }
        }

        /**
         * 엔티티까지 고르는 해석. 서버 스레드(전역·region)면 빌림 구간에서 각 region 을 빌려 바로 고르고, 그 밖의 스레드(플러그인 비동기 작업)는
         * 각 region 에 맡긴 결과를 기다린다(그 스레드는 region 이 기다리는 상대가 아니다).
         */
        private List<Rider> riders(CommandSource src) throws CommandSyntaxException {
            if (serverThread()) {
                try (var access = org.domi.furnace.server.world.RegionBorrow.open()) {
                    return selector.findRidersNow(src);
                }
            }
            try {
                return selector.findRiders(src).join();
            } catch (CompletionException e) {
                if (e.getCause() instanceof CommandSyntaxException cse) throw cse;
                throw e;
            }
        }

        private org.domi.furnace.api.entity.Entity handle(Rider r) {
            return r instanceof Player p ? host.player(p) : EntityHandle.of(host, (Entity) r);
        }
    }

    /** 서버 스레드(전역·region 작업자, 또는 빌림 구간을 연 스레드)인가 — 그러면 region 을 빌려 바로 푼다. */
    static boolean serverThread() {
        return org.domi.furnace.server.sched.GlobalThread.isGlobalThread() || org.domi.furnace.server.world.Regionizer.isRegionWorkerThread()
                || org.domi.furnace.server.world.RegionBorrow.active();
    }

    /** 채팅 메시지 인자(Paper SignedMessageResolverImpl 의 서버 값). */
    record Message(MessageArgument.Message message) implements VanillaArg.Message {
        @Override
        public String text() { return message.text(); }
    }
}

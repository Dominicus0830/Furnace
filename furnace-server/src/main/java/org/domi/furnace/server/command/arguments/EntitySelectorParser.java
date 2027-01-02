// 바닐라 EntitySelectorParser — @p @a @r @s @e @n + [옵션], 또는 이름/UUID. 오류 키·커서 위치가 바닐라와 같다.
package org.domi.furnace.server.command.arguments;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.selector.EntitySelectorParser")
public final class EntitySelectorParser {

    public static final SimpleCommandExceptionType ERROR_INVALID_NAME_OR_UUID = new SimpleCommandExceptionType(Text.translatable("argument.entity.invalid"));
    public static final DynamicCommandExceptionType ERROR_UNKNOWN_SELECTOR_TYPE = new DynamicCommandExceptionType(t -> Text.translatable("argument.entity.selector.unknown", t));
    public static final SimpleCommandExceptionType ERROR_SELECTORS_NOT_ALLOWED = new SimpleCommandExceptionType(Text.translatable("argument.entity.selector.not_allowed"));
    public static final SimpleCommandExceptionType ERROR_MISSING_SELECTOR_TYPE = new SimpleCommandExceptionType(Text.translatable("argument.entity.selector.missing"));
    public static final SimpleCommandExceptionType ERROR_EXPECTED_END_OF_OPTIONS = new SimpleCommandExceptionType(Text.translatable("argument.entity.options.unterminated"));
    public static final DynamicCommandExceptionType ERROR_EXPECTED_OPTION_VALUE = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.valueless", n));
    public static final DynamicCommandExceptionType ERROR_UNKNOWN_OPTION = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.unknown", n));
    public static final DynamicCommandExceptionType ERROR_INAPPLICABLE_OPTION = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.inapplicable", n));
    public static final SimpleCommandExceptionType ERROR_LIMIT_TOO_SMALL = new SimpleCommandExceptionType(Text.translatable("argument.entity.options.limit.toosmall"));
    public static final DynamicCommandExceptionType ERROR_SORT_UNKNOWN = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.sort.irreversible", n));
    public static final DynamicCommandExceptionType ERROR_GAME_MODE_INVALID = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.mode.invalid", n));
    public static final DynamicCommandExceptionType ERROR_ENTITY_TYPE_INVALID = new DynamicCommandExceptionType(n -> Text.translatable("argument.entity.options.type.invalid", n));
    public static final SimpleCommandExceptionType ERROR_LEVEL_NEGATIVE = new SimpleCommandExceptionType(Text.translatable("argument.entity.options.level.negative"));
    public static final SimpleCommandExceptionType ERROR_RANGE_NEGATIVE = new SimpleCommandExceptionType(Text.translatable("argument.entity.options.distance.negative"));

    private static final BiFunction<SuggestionsBuilder, Consumer<SuggestionsBuilder>, CompletableFuture<Suggestions>> SUGGEST_NOTHING = (b, names) -> b.buildFuture();
    /** 옵션 이름 — 바닐라 등록 순서. */
    private static final List<String> OPTIONS = List.of("name", "distance", "level", "x", "y", "z", "dx", "dy", "dz", "x_rotation", "y_rotation", "limit",
            "sort", "gamemode", "team", "type", "tag", "nbt", "scores", "advancements", "predicate");

    private final StringReader reader;
    private final boolean allowSelectors;
    private int maxResults;
    private boolean includesEntities;
    private String onlyType;
    private boolean worldLimited;
    private MinMaxBounds distance = MinMaxBounds.ANY;
    private Double x, y, z, deltaX, deltaY, deltaZ;
    private EntitySelector.Order order = EntitySelector.Order.ARBITRARY;
    private boolean currentEntity;
    private String playerName;
    private UUID entityUUID;
    private boolean usesSelectors;
    private boolean typeLimitedInversely;
    private boolean limited, sorted, typeLimited, nameSet, gamemodeSet, levelSet, advancementsSet;
    private boolean nameNotSet, gamemodeNotSet, teamSet, scoresSet, xRotationSet, yRotationSet;
    /** 읽다 멈춘 자리에서 낼 자동완성(바닐라 suggestions). */
    private BiFunction<SuggestionsBuilder, Consumer<SuggestionsBuilder>, CompletableFuture<Suggestions>> suggestions = SUGGEST_NOTHING;
    private int startPosition;
    private final List<Predicate<Rider>> predicates = new ArrayList<>();
    /** 점수판이 필요한 조건(team=·scores=) — 해석할 때 서버 점수판을 받는다. */
    private final List<java.util.function.BiPredicate<org.domi.furnace.server.scores.Scoreboard, Rider>> boardPredicates = new ArrayList<>();

    /** 서버 상태가 필요한 조건(advancements=·predicate=) — 해석할 때 서버를 받는다. */
    private final List<java.util.function.BiPredicate<org.domi.furnace.server.ServerCore, Rider>> serverPredicates = new ArrayList<>();

    public EntitySelectorParser(StringReader reader, boolean allowSelectors) {
        this.reader = reader;
        this.allowSelectors = allowSelectors;
    }

    public EntitySelector parse() throws CommandSyntaxException {
        startPosition = reader.getCursor();
        suggestions = this::suggestNameOrSelector;
        if (reader.canRead() && reader.peek() == '@') {
            if (!allowSelectors) throw ERROR_SELECTORS_NOT_ALLOWED.createWithContext(reader);
            reader.skip();
            parseSelector();
        } else {
            parseNameOrUUID();
        }
        EntitySelector selector = new EntitySelector(maxResults, includesEntities, worldLimited, List.copyOf(predicates), List.copyOf(boardPredicates), List.copyOf(serverPredicates), distance, x, y, z,
                deltaX, deltaY, deltaZ, order, currentEntity, playerName, entityUUID, usesSelectors);
        selector.onlyType = onlyType;
        return selector;
    }

    private void parseNameOrUUID() throws CommandSyntaxException {
        if (reader.canRead()) suggestions = this::suggestName;
        int start = reader.getCursor();
        String s = reader.readString();
        try {
            entityUUID = UUID.fromString(s);
            includesEntities = true;
        } catch (IllegalArgumentException e) {
            if (s.isEmpty() || s.length() > 16) {
                reader.setCursor(start);
                throw ERROR_INVALID_NAME_OR_UUID.createWithContext(reader);
            }
            includesEntities = false;
            playerName = s;
        }
        maxResults = 1;
    }

    private void parseSelector() throws CommandSyntaxException {
        usesSelectors = true;
        suggestions = (b, names) -> {
            SuggestionsBuilder at = b.createOffset(b.getStart() - 1);
            fillSelectorSuggestions(at);
            return b.add(at).buildFuture();
        };
        if (!reader.canRead()) throw ERROR_MISSING_SELECTOR_TYPE.createWithContext(reader);
        int start = reader.getCursor();
        char c = reader.read();
        switch (c) {
            case 'p' -> { maxResults = 1; includesEntities = false; order = EntitySelector.Order.NEAREST; typeLimited = true; onlyType = "minecraft:player"; }
            case 'a' -> { maxResults = Integer.MAX_VALUE; includesEntities = false; order = EntitySelector.Order.ARBITRARY; typeLimited = true; onlyType = "minecraft:player"; }
            case 'r' -> { maxResults = 1; includesEntities = false; order = EntitySelector.Order.RANDOM; typeLimited = true; onlyType = "minecraft:player"; }
            case 's' -> { maxResults = 1; includesEntities = true; currentEntity = true; }
            case 'e' -> { maxResults = Integer.MAX_VALUE; includesEntities = true; }
            case 'n' -> { maxResults = 1; includesEntities = true; order = EntitySelector.Order.NEAREST; }
            default -> {
                reader.setCursor(start);
                throw ERROR_UNKNOWN_SELECTOR_TYPE.createWithContext(reader, "@" + c);
            }
        }
        suggestions = (b, names) -> b.suggest("[").buildFuture();
        if (reader.canRead() && reader.peek() == '[') {
            reader.skip();
            parseOptions();
        }
    }

    private void parseOptions() throws CommandSyntaxException {
        suggestions = (b, names) -> suggestOptionNames(b);
        reader.skipWhitespace();
        while (reader.canRead() && reader.peek() != ']') {
            reader.skipWhitespace();
            int start = reader.getCursor();
            String name = reader.readString();
            checkOption(name, start);
            reader.skipWhitespace();
            if (!reader.canRead() || reader.peek() != '=') {
                reader.setCursor(start);
                throw ERROR_EXPECTED_OPTION_VALUE.createWithContext(reader, name);
            }
            reader.skip();
            reader.skipWhitespace();
            suggestions = SUGGEST_NOTHING;
            handleOption(name, start);
            reader.skipWhitespace();
            suggestions = (b, names) -> b.suggest(",").suggest("]").buildFuture();
            if (reader.canRead()) {
                if (reader.peek() == ',') {
                    reader.skip();
                    suggestions = (b, names) -> suggestOptionNames(b);
                    continue;
                }
                if (reader.peek() != ']') throw ERROR_EXPECTED_END_OF_OPTIONS.createWithContext(reader);
            }
        }
        if (!reader.canRead()) throw ERROR_EXPECTED_END_OF_OPTIONS.createWithContext(reader);
        reader.skip();
        suggestions = SUGGEST_NOTHING;
    }

    /** 바닐라 EntitySelectorOptions.get: 모르는 옵션인지, 지금 쓸 수 있는 옵션인지를 값보다 먼저 본다. */
    private void checkOption(String name, int start) throws CommandSyntaxException {
        if (!OPTIONS.contains(name)) {
            reader.setCursor(start);
            throw ERROR_UNKNOWN_OPTION.createWithContext(reader, name);
        }
        if (!canUse(name)) inapplicable(name, start);
    }

    private boolean canUse(String name) {
        return switch (name) {
            case "name" -> !nameSet;
            case "distance" -> distance == MinMaxBounds.ANY;
            case "level" -> !levelSet;
            case "x" -> x == null;
            case "y" -> y == null;
            case "z" -> z == null;
            case "dx" -> deltaX == null;
            case "dy" -> deltaY == null;
            case "dz" -> deltaZ == null;
            case "x_rotation" -> !xRotationSet;
            case "y_rotation" -> !yRotationSet;
            case "limit" -> !currentEntity && !limited;
            case "sort" -> !currentEntity && !sorted;
            case "gamemode" -> !gamemodeSet;
            case "team" -> !teamSet;
            case "type" -> !typeLimited;
            case "scores" -> !scoresSet;
            case "advancements" -> !advancementsSet;
            default -> true;   // tag·nbt·predicate 는 몇 번이든
        };
    }

    // ------------------------------------------------------------------ 자동완성

    /** 바닐라 fillSuggestions: 읽기가 멈춘 자리(성공이면 끝)에서 후보를 낸다. names 는 플레이어 이름을 넣는 쪽. */
    public CompletableFuture<Suggestions> fillSuggestions(SuggestionsBuilder builder, Consumer<SuggestionsBuilder> names) {
        return suggestions.apply(builder.createOffset(reader.getCursor()), names);
    }

    private CompletableFuture<Suggestions> suggestNameOrSelector(SuggestionsBuilder b, Consumer<SuggestionsBuilder> names) {
        names.accept(b);
        if (allowSelectors) fillSelectorSuggestions(b);
        return b.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestName(SuggestionsBuilder b, Consumer<SuggestionsBuilder> names) {
        SuggestionsBuilder at = b.createOffset(startPosition);
        names.accept(at);
        return b.add(at).buildFuture();
    }

    private static void fillSelectorSuggestions(SuggestionsBuilder b) {
        b.suggest("@p", Text.translatable("argument.entity.selector.nearestPlayer"));
        b.suggest("@a", Text.translatable("argument.entity.selector.allPlayers"));
        b.suggest("@r", Text.translatable("argument.entity.selector.randomPlayer"));
        b.suggest("@s", Text.translatable("argument.entity.selector.self"));
        b.suggest("@e", Text.translatable("argument.entity.selector.allEntities"));
        b.suggest("@n", Text.translatable("argument.entity.selector.nearestEntity"));
    }

    /** 바닐라 EntitySelectorOptions.suggestNames: 지금 쓸 수 있고 입력으로 시작하는 옵션. */
    private CompletableFuture<Suggestions> suggestOptionNames(SuggestionsBuilder b) {
        for (String o : OPTIONS) {
            if (canUse(o) && o.startsWith(b.getRemainingLowerCase())) b.suggest(o + "=", Text.translatable("argument.entity.options." + o + ".description"));
        }
        return b.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestGameModes(SuggestionsBuilder b) {
        String s = b.getRemainingLowerCase();
        boolean plain = !gamemodeNotSet, inverted = true;
        if (!s.isEmpty()) {
            if (s.charAt(0) == '!') {
                plain = false;
                s = s.substring(1);
            } else {
                inverted = false;
            }
        }
        for (var m : org.domi.furnace.server.world.GameMode.values()) {
            if (!m.key().startsWith(s)) continue;
            if (inverted) b.suggest("!" + m.key());
            if (plain) b.suggest(m.key());
        }
        return b.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestTypes(SuggestionsBuilder b) {
        var types = EntityTypes.all().stream().map(org.domi.furnace.server.data.ResourceId::parse).toList();
        var tags = org.domi.furnace.server.entity.EntityTypeTags.names().stream().map(org.domi.furnace.server.data.ResourceId::parse).toList();
        SharedSuggestions.suggestResource(types, b, "!");
        SharedSuggestions.suggestResource(tags, b, "!#");
        if (!typeLimitedInversely) {
            SharedSuggestions.suggestResource(types, b);
            SharedSuggestions.suggestResource(tags, b, "#");
        }
        return b.buildFuture();
    }

    private boolean shouldInvertValue() {
        reader.skipWhitespace();
        if (reader.canRead() && reader.peek() == '!') {
            reader.skip();
            reader.skipWhitespace();
            return true;
        }
        return false;
    }

    private void inapplicable(String name, int start) throws CommandSyntaxException {
        reader.setCursor(start);
        throw ERROR_INAPPLICABLE_OPTION.createWithContext(reader, name);
    }

    private void handleOption(String name, int optionStart) throws CommandSyntaxException {
        switch (name) {
            case "name" -> {
                int start = reader.getCursor();
                boolean invert = shouldInvertValue();
                String value = reader.readString();
                if (nameNotSet && !invert) inapplicable(name, start);
                if (invert) nameNotSet = true;
                else nameSet = true;
                predicates.add(p -> value.equals(p.selectorName()) != invert);
            }
            case "distance" -> {
                int start = reader.getCursor();
                MinMaxBounds b = MinMaxBounds.fromReader(reader, false);
                if (b.min() != null && b.min() < 0 || b.max() != null && b.max() < 0) {
                    reader.setCursor(start);
                    throw ERROR_RANGE_NEGATIVE.createWithContext(reader);
                }
                distance = b;
                worldLimited = true;
            }
            case "level" -> {
                int start = reader.getCursor();
                MinMaxBounds b = MinMaxBounds.fromReader(reader, true);
                if (b.min() != null && b.min() < 0 || b.max() != null && b.max() < 0) {
                    reader.setCursor(start);
                    throw ERROR_LEVEL_NEGATIVE.createWithContext(reader);
                }
                levelSet = true;
                includesEntities = false;
                // 바닐라: 플레이어만, 경험 레벨이 범위 안인가
                predicates.add(p -> p instanceof Player pl && b.matches(pl.vitals().xpLevel()));
            }
            case "x" -> { x = reader.readDouble(); worldLimited = true; }
            case "y" -> { y = reader.readDouble(); worldLimited = true; }
            case "z" -> { z = reader.readDouble(); worldLimited = true; }
            case "dx" -> { deltaX = reader.readDouble(); worldLimited = true; }
            case "dy" -> { deltaY = reader.readDouble(); worldLimited = true; }
            case "dz" -> { deltaZ = reader.readDouble(); worldLimited = true; }
            case "x_rotation", "y_rotation" -> {
                MinMaxBounds b = MinMaxBounds.fromReaderDegrees(reader);
                boolean pitch = name.equals("x_rotation");
                if (pitch) xRotationSet = true;
                else yRotationSet = true;
                predicates.add(p -> b.matchesDegrees(pitch ? p.riderXRot() : p.riderYRot()));
            }
            case "limit" -> {
                int start = reader.getCursor();
                int limit = reader.readInt();
                if (limit < 1) {
                    reader.setCursor(start);
                    throw ERROR_LIMIT_TOO_SMALL.createWithContext(reader);
                }
                maxResults = limit;
                limited = true;
            }
            case "sort" -> {
                int start = reader.getCursor();
                suggestions = (b, names) -> SharedSuggestions.suggest(List.of("nearest", "furthest", "random", "arbitrary"), b);
                String s = reader.readUnquotedString();
                order = switch (s) {
                    case "nearest" -> EntitySelector.Order.NEAREST;
                    case "furthest" -> EntitySelector.Order.FURTHEST;
                    case "random" -> EntitySelector.Order.RANDOM;
                    case "arbitrary" -> EntitySelector.Order.ARBITRARY;
                    default -> {
                        reader.setCursor(start);
                        throw ERROR_SORT_UNKNOWN.createWithContext(reader, s);
                    }
                };
                sorted = true;
            }
            case "gamemode" -> {
                suggestions = (b, names) -> suggestGameModes(b);
                int start = reader.getCursor();
                boolean invert = shouldInvertValue();
                if (gamemodeNotSet && !invert) inapplicable(name, start);
                String s = reader.readUnquotedString();
                org.domi.furnace.server.world.GameMode mode = null;
                for (var m : org.domi.furnace.server.world.GameMode.values()) if (m.key().equals(s)) mode = m;
                if (mode == null) {
                    reader.setCursor(start);
                    throw ERROR_GAME_MODE_INVALID.createWithContext(reader, s);
                }
                includesEntities = false;
                if (invert) gamemodeNotSet = true;
                else gamemodeSet = true;
                org.domi.furnace.server.world.GameMode target = mode;
                predicates.add(p -> p instanceof Player pl && pl.gameMode() == target != invert);
            }
            case "type" -> {
                suggestions = (b, names) -> suggestTypes(b);
                int start = reader.getCursor();
                boolean invert = shouldInvertValue();
                if (typeLimitedInversely && !invert) inapplicable(name, start);   // 바닐라: type=!x 다음 양성 type 은 거절
                if (invert) typeLimitedInversely = true;
                if (reader.canRead() && reader.peek() == '#') {
                    reader.skip();
                    String tag = readResourceLocation();
                    String fullTag = tag.contains(":") ? tag : "minecraft:" + tag;
                    int[] ids = org.domi.furnace.server.entity.EntityTypeTags.ids(fullTag);
                    predicates.add(p -> {
                        var t = org.domi.furnace.server.entity.EntityType.byName(p.typeName());
                        boolean in = false;
                        if (t != null && ids != null) for (int id : ids) if (id == t.id()) in = true;
                        return in != invert;
                    });
                } else {
                    String type = readResourceLocation();
                    String full = type.contains(":") ? type : "minecraft:" + type;
                    if (!org.domi.furnace.server.command.arguments.EntityTypes.isKnown(full)) {
                        reader.setCursor(start);
                        throw ERROR_ENTITY_TYPE_INVALID.createWithContext(reader, full);   // 바닐라: ResourceLocation 문자열(이름공간 포함)
                    }
                    boolean isPlayer = full.equals("minecraft:player");
                    if (isPlayer && !invert) includesEntities = false;
                    if (!invert) typeLimited = true;
                    if (!invert) onlyType = full;
                    predicates.add(p -> p.typeName().equals(full) != invert);
                }
            }
            case "tag" -> {
                boolean invert = shouldInvertValue();
                String v = reader.readUnquotedString();
                // 바닐라: 빈 값이면 태그가 하나도 없는 것, 아니면 그 태그를 가진 것(! 이면 반대)
                predicates.add(p -> {
                    var tags = p.getTags();
                    return (v.isEmpty() ? tags.isEmpty() : tags.contains(v)) != invert;
                });
            }
            case "team" -> {
                boolean invert = shouldInvertValue();
                String v = reader.readUnquotedString();
                if (!invert) teamSet = true;
                // 바닐라: 살아 있는 엔티티만, 팀 이름(팀 없으면 "")이 같은가
                boardPredicates.add((board, p) -> {
                    if (!(p instanceof Player) && !(p instanceof org.domi.furnace.server.entity.LivingEntity)) return false;
                    var team = board.getPlayersTeam(org.domi.furnace.server.scores.ScoreHolder.nameOf(p));
                    return (team == null ? "" : team.name()).equals(v) != invert;
                });
            }
            case "scores" -> {
                java.util.Map<String, MinMaxBounds> scores = new java.util.HashMap<>();
                reader.expect('{');
                reader.skipWhitespace();
                while (reader.canRead() && reader.peek() != '}') {
                    reader.skipWhitespace();
                    String obj = reader.readUnquotedString();
                    reader.skipWhitespace();
                    reader.expect('=');
                    reader.skipWhitespace();
                    scores.put(obj, MinMaxBounds.fromReader(reader, true));
                    reader.skipWhitespace();
                    if (reader.canRead() && reader.peek() == ',') reader.skip();
                }
                reader.expect('}');
                scoresSet = true;
                if (!scores.isEmpty()) {
                    boardPredicates.add((board, p) -> {
                        var holder = org.domi.furnace.server.scores.ScoreHolder.forNameOnly(org.domi.furnace.server.scores.ScoreHolder.nameOf(p));
                        for (var e : scores.entrySet()) {
                            var o = board.getObjective(e.getKey());
                            if (o == null) return false;
                            var info = board.getPlayerScoreInfo(holder, o);
                            if (info == null || !e.getValue().matches(info.value())) return false;
                        }
                        return true;
                    });
                }
            }
            case "nbt" -> {
                boolean invert = shouldInvertValue();
                org.domi.furnace.server.net.io.nbt.NbtCompound pattern = TagParser.parseCompoundAsArgument(reader);
                // 바닐라: 저장 꼴 NBT(플레이어는 SelectedItem 포함)와 부분 일치. 엔티티는 소유 region 스레드에서 판정된다.
                predicates.add(p -> {
                    org.domi.furnace.server.net.io.nbt.NbtCompound tag;
                    if (p instanceof Player pl) {
                        try (var menuHeld = pl.menuLock().hold()) { tag = org.domi.furnace.server.entity.PlayerData.snapshotNbt(pl); }
                    } else {
                        tag = ((org.domi.furnace.server.entity.Entity) p).saveWithoutId(new org.domi.furnace.server.net.io.nbt.NbtCompound());
                    }
                    return org.domi.furnace.server.net.io.nbt.NbtTags.compareNbt(pattern, tag, true) != invert;
                });
            }
            case "advancements" -> {
                java.util.Map<org.domi.furnace.server.data.ResourceId, Predicate<org.domi.furnace.server.advancement.AdvancementProgress>> map = new java.util.HashMap<>();
                reader.expect('{');
                reader.skipWhitespace();
                while (reader.canRead() && reader.peek() != '}') {
                    reader.skipWhitespace();
                    var id = ResourceLocationArgument.id().parse(reader);
                    reader.skipWhitespace();
                    reader.expect('=');
                    reader.skipWhitespace();
                    if (reader.canRead() && reader.peek() == '{') {
                        java.util.Map<String, Boolean> crit = new java.util.HashMap<>();
                        reader.skipWhitespace();
                        reader.expect('{');
                        reader.skipWhitespace();
                        while (reader.canRead() && reader.peek() != '}') {
                            reader.skipWhitespace();
                            String c = reader.readUnquotedString();
                            reader.skipWhitespace();
                            reader.expect('=');
                            reader.skipWhitespace();
                            crit.put(c, reader.readBoolean());
                            reader.skipWhitespace();
                            if (reader.canRead() && reader.peek() == ',') reader.skip();
                        }
                        reader.skipWhitespace();
                        reader.expect('}');
                        reader.skipWhitespace();
                        // 진행에 없는 기준이면 거짓
                        map.put(id, prog -> {
                            for (var e : crit.entrySet()) {
                                Boolean done = prog.criterionState(e.getKey());
                                if (done == null || done.booleanValue() != e.getValue()) return false;
                            }
                            return true;
                        });
                    } else {
                        boolean want = reader.readBoolean();
                        map.put(id, prog -> prog.isDone() == want);
                    }
                    reader.skipWhitespace();
                    if (reader.canRead() && reader.peek() == ',') reader.skip();
                }
                reader.expect('}');
                if (!map.isEmpty()) {
                    serverPredicates.add((server, p) -> {
                        if (!(p instanceof Player pl)) return false;
                        var dp = server.dataPacks();
                        var mgr = dp == null ? null : dp.advancements();
                        for (var e : map.entrySet()) {
                            var adv = mgr == null ? null : mgr.get(e.getKey());
                            var pa = pl.advancements();
                            // 진행 읽기는 PlayerAdvancements 잠금 안에서(award·revoke 와 겹치지 않게)
                            if (adv == null || pa == null || !pa.testProgress(adv, e.getValue())) return false;
                        }
                        return true;
                    });
                    includesEntities = false;
                }
                advancementsSet = true;
            }
            case "predicate" -> {
                boolean invert = shouldInvertValue();
                String id = ResourceLocationArgument.id().parse(reader).toString();
                // 바닐라 SELECTOR 문맥: this_entity = 대상, origin = 대상 위치. 없는 predicate 는 반전과 무관하게 거짓.
                serverPredicates.add((server, p) -> {
                    var dp = server.dataPacks();
                    var cond = dp == null || dp.loot() == null ? null : dp.loot().predicate(id);
                    var w = server.world(p.dimensionKey());
                    if (cond == null || w == null) return false;
                    var params = new org.domi.furnace.server.loot.LootParams()
                            .with(org.domi.furnace.server.loot.LootParams.THIS_ENTITY, lootEntity(p))
                            .with(org.domi.furnace.server.loot.LootParams.ORIGIN, new double[]{p.x(), p.y(), p.z()});
                    return invert ^ server.commandCondition(w, cond, params);
                });
            }
            default -> {
                reader.setCursor(optionStart);
                throw ERROR_UNKNOWN_OPTION.createWithContext(reader, name);
            }
        }
    }

    private String readResourceLocation() {
        int start = reader.getCursor();
        while (reader.canRead() && isResourceChar(reader.peek())) reader.skip();
        return reader.getString().substring(start, reader.getCursor()).toLowerCase(Locale.ROOT);
    }

    private static boolean isResourceChar(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c == '_' || c == ':' || c == '/' || c == '.' || c == '-';
    }

    private static org.domi.furnace.server.loot.LootEntity lootEntity(Rider r) {
        if (r instanceof Player p) return org.domi.furnace.server.ServerCore.playerLootEntity(p);
        if (r instanceof org.domi.furnace.server.entity.LivingEntity l) return l.lootEntity();
        // 비생명체: 소유 스레드에서 불린다 — 종류·불·땅·위치만(장비·종류별 값은 없다)
        var e = (org.domi.furnace.server.entity.Entity) r;
        return new org.domi.furnace.server.loot.LootEntity() {
            public String type() { return e.typeName(); }
            public boolean isOnFire() { return e.isOnFire(); }
            public boolean onGround() { return e.onGround(); }
            public double[] position() { return new double[]{e.x(), e.y(), e.z()}; }
        };
    }
}

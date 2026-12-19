package net.minecraft.commands.arguments.selector;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.WrappedMinMaxBounds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/**
 * 엔티티 선택자 읽개(Mojang 이름 shim): {@link #parse(boolean)} 만 손 몸통이다 — 선택자 옵션 표(EntitySelectorOptions)가 껍데기에서 비어 있어,
 * 앞머리(@ 허락·빠진 종류·모르는 종류)는 바닐라처럼 여기서 같은 오류 상수로 보고 나머지는 서버 선택자 읽개가 읽는다(NmsSelectors).
 * 그래서 GameProfileArgument·MessageArgument·ScoreHolderArgument 의 Paper 몸통이 이 읽개로 돈다. 필드·게터·세터·제안은 Paper 와 같은 모양(몸통은 Paper).
 */
class EntitySelectorParser {

    private final StringReader reader;
    private final boolean allowSelectors;
    private int maxResults;
    private boolean includesEntities;
    private boolean worldLimited;
    private MinMaxBounds.Doubles distance;
    private MinMaxBounds.Ints level;
    private Double x;
    private Double y;
    private Double z;
    private Double deltaX;
    private Double deltaY;
    private Double deltaZ;
    private WrappedMinMaxBounds rotX;
    private WrappedMinMaxBounds rotY;
    private final List<Predicate<Entity>> predicates;
    private BiConsumer<Vec3, List<? extends Entity>> order;
    private boolean currentEntity;
    private String playerName;
    private int startPosition;
    private UUID entityUUID;
    private BiFunction<SuggestionsBuilder, Consumer<SuggestionsBuilder>, CompletableFuture<Suggestions>> suggestions;
    private boolean hasNameEquals;
    private boolean hasNameNotEquals;
    private boolean isLimited;
    private boolean isSorted;
    private boolean hasGamemodeEquals;
    private boolean hasGamemodeNotEquals;
    private boolean hasTeamEquals;
    private boolean hasTeamNotEquals;
    private EntityType<?> type;
    private boolean typeInverse;
    private boolean hasScores;
    private boolean hasAdvancements;
    private boolean usesSelectors;
    public boolean parsingEntityArgumentSuggestions;

    public EntitySelectorParser(StringReader reader, boolean allowSelectors) {
        this(reader, allowSelectors, false);
    }

    public EntitySelectorParser(StringReader reader, boolean allowSelectors, boolean parsingEntityArgumentSuggestions) {
        this.parsingEntityArgumentSuggestions = parsingEntityArgumentSuggestions;
        this.distance = MinMaxBounds.Doubles.ANY;
        this.level = MinMaxBounds.Ints.ANY;
        this.rotX = WrappedMinMaxBounds.ANY;
        this.rotY = WrappedMinMaxBounds.ANY;
        this.predicates = new ArrayList<>();
        this.order = EntitySelector.ORDER_ARBITRARY;
        this.suggestions = (builder, consumer) -> builder.buildFuture(); // 바닐라 SUGGEST_NOTHING 과 같은 일
        this.reader = reader;
        this.allowSelectors = allowSelectors;
    }

    public EntitySelector parse() throws CommandSyntaxException {
        return this.parse(false);
    }

    /**
     * Paper parse(Z): @ 로 시작하면 허락(allowSelectors 만 본다)·빠진 종류·모르는 종류(@a·@e·@n·@p·@r·@s 밖)를 바닐라 오류 상수로 — MessageArgument 가 이 두
     * 종류 오류를 같은 상수인지로 골라 건너뛴다. 권한 넘기기면 선택자를 쓴 것으로 치지 않는다(실행 때 선택자 권한 검사 없음).
     */
    public EntitySelector parse(boolean overridePermissions) throws CommandSyntaxException {
        this.startPosition = this.reader.getCursor();
        if (this.reader.canRead() && this.reader.peek() == '@') {
            if (!this.allowSelectors) throw org.domi.furnace.compat.nms.NmsSelectors.parserError("ERROR_SELECTORS_NOT_ALLOWED").createWithContext(this.reader);
            this.reader.skip();
            if (!this.reader.canRead()) throw org.domi.furnace.compat.nms.NmsSelectors.parserError("ERROR_MISSING_SELECTOR_TYPE").createWithContext(this.reader);
            int at = this.reader.getCursor();
            char c = this.reader.read();
            if ("aenprs".indexOf(c) < 0) {
                this.reader.setCursor(at);
                throw org.domi.furnace.compat.nms.NmsSelectors.unknownSelectorType().createWithContext(this.reader, "@" + c);
            }
            this.reader.setCursor(this.startPosition);
        }
        EntitySelector selector = org.domi.furnace.compat.nms.NmsSelectors.parse(this.reader, false, false, true, overridePermissions);
        this.maxResults = selector.getMaxResults();
        this.includesEntities = selector.includesEntities();
        this.currentEntity = selector.isSelfSelector();
        this.usesSelectors = selector.usesSelector();
        return selector;
    }
}

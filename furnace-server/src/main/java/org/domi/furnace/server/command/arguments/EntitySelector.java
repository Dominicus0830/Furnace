// 바닐라 EntitySelector — 파싱된 선택자. 현재 서버 엔티티는 플레이어뿐이므로 플레이어를 대상으로 해석한다.
package org.domi.furnace.server.command.arguments;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.commands.arguments.selector.EntitySelector")
public final class EntitySelector {

    public static final SimpleCommandExceptionType NO_ENTITIES_FOUND = new SimpleCommandExceptionType(Text.translatable("argument.entity.notfound.entity"));
    public static final SimpleCommandExceptionType NO_PLAYERS_FOUND = new SimpleCommandExceptionType(Text.translatable("argument.entity.notfound.player"));

    public enum Order { ARBITRARY, NEAREST, FURTHEST, RANDOM }

    final int maxResults;
    final boolean includesEntities;
    final boolean worldLimited;
    final List<Predicate<Rider>> predicates;
    final List<java.util.function.BiPredicate<org.domi.furnace.server.scores.Scoreboard, Rider>> boardPredicates;
    final List<java.util.function.BiPredicate<org.domi.furnace.server.ServerCore, Rider>> serverPredicates;
    final MinMaxBounds range;
    final Double x, y, z;            // 기준점(없으면 소스 위치)
    final Double dx, dy, dz;         // 상자 크기
    final Order order;
    final boolean currentEntity;
    final String playerName;
    final UUID entityUUID;
    final boolean usesSelector;
    String onlyType;                 // 읽개가 만든 뒤 한 번 적는다(바닐라 EntitySelector.type)

    EntitySelector(int maxResults, boolean includesEntities, boolean worldLimited, List<Predicate<Rider>> predicates,
                   List<java.util.function.BiPredicate<org.domi.furnace.server.scores.Scoreboard, Rider>> boardPredicates,
                   List<java.util.function.BiPredicate<org.domi.furnace.server.ServerCore, Rider>> serverPredicates, MinMaxBounds range,
                   Double x, Double y, Double z, Double dx, Double dy, Double dz, Order order, boolean currentEntity,
                   String playerName, UUID entityUUID, boolean usesSelector) {
        this.maxResults = maxResults;
        this.includesEntities = includesEntities;
        this.worldLimited = worldLimited;
        this.predicates = predicates;
        this.boardPredicates = boardPredicates;
        this.serverPredicates = serverPredicates;
        this.range = range;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.order = order;
        this.currentEntity = currentEntity;
        this.playerName = playerName;
        this.entityUUID = entityUUID;
        this.usesSelector = usesSelector;
    }

    public int getMaxResults() { return maxResults; }

    public boolean includesEntities() { return includesEntities; }

    public boolean isSelfSelector() { return currentEntity; }

    public boolean usesSelector() { return usesSelector; }

    public String onlyType() { return onlyType; }

    private void checkPermissions(CommandSource source) throws CommandSyntaxException {
        if (usesSelector && !source.hasPermission(2)) throw EntitySelectorParser.ERROR_SELECTORS_NOT_ALLOWED.create();
    }

    public Player findSinglePlayer(CommandSource source) throws CommandSyntaxException {
        checkPermissions(source);
        List<Player> list = findPlayers(source);
        if (list.size() != 1) throw NO_PLAYERS_FOUND.create();
        return list.get(0);
    }

    /** 바닐라 findPlayers — 이름/UUID 지정이면 그 플레이어, @s 면 소스, 아니면 조건·정렬·개수 제한. */
    public List<Player> findPlayers(CommandSource source) throws CommandSyntaxException {
        checkPermissions(source);
        if (playerName != null) {
            Player p = source.getServer().playerByName(playerName);
            return p == null ? List.of() : List.of(p);
        }
        if (entityUUID != null) {
            Player p = source.getServer().playerByUuid(entityUUID);
            return p == null ? List.of() : List.of(p);
        }
        double ox = x != null ? x : source.x(), oy = y != null ? y : source.y(), oz = z != null ? z : source.z();
        Predicate<Rider> test = buildPredicate(source, ox, oy, oz);
        if (currentEntity) {
            Player self = source.getPlayer();
            return self != null && test.test(self) ? List.of(self) : List.of();
        }
        List<Player> out = new ArrayList<>();
        String here = worldLimited ? source.level().dimension() : null;
        for (Player p : source.getServer().players()) if ((here == null || here.equals(p.dimension())) && test.test(p)) out.add(p);
        return sortAndLimit(ox, oy, oz, out);
    }

    /**
     * 플레이어 말고 일반 엔티티도 고르는 해석(바닐라 findEntities). 엔티티는 region 이 나눠 갖고 있으므로 모든 region 에서 후보를 모아
     * (각자 제 스레드에서) 합친다 — 그래서 결과는 나중에 완성될 수 있다. 플레이어만 고르는 선택자는 바로 완성된 결과를 돌려준다.
     * 차이: 순서는 플레이어(접속 순) 다음 엔티티 id 순이다(바닐라는 레벨의 엔티티 조회 순서).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public CompletableFuture<List<Rider>> findRiders(CommandSource source) throws CommandSyntaxException {
        checkPermissions(source);
        if (playerName != null || !includesEntities) return CompletableFuture.completedFuture((List) findPlayers(source));
        if (currentEntity) {
            // @s: 소스의 실행 주체 엔티티(플레이어·일반 엔티티) — 조건을 통과하면 그것 하나(완료 future, 지름길)
            Rider self = source.entity();
            double sx = x != null ? x : source.x(), sy = y != null ? y : source.y(), sz = z != null ? z : source.z();
            if (self == null) return CompletableFuture.completedFuture(List.of());
            if (unconditional()) return CompletableFuture.completedFuture(List.of(self));   // 볼 상태가 없으면 region 에 물을 것도 없다(바닐라도 그대로 돌려준다)
            Predicate<Rider> test = buildPredicate(source, sx, sy, sz);
            // 일반 엔티티는 소유 region 스레드에서 판정(nbt= 의 saveWithoutId 등). 플레이어는 지름길 그대로.
            if (self instanceof Entity) {
                return org.domi.furnace.server.command.EntityOps.onOwner(source, self, r -> test.test(r) ? List.of(r) : List.<Rider>of());
            }
            return CompletableFuture.completedFuture(test.test(self) ? List.of(self) : List.of());
        }
        var server = source.getServer();
        if (entityUUID != null) {
            Player p = server.playerByUuid(entityUUID);
            if (p != null) return CompletableFuture.completedFuture(List.of(p));
            List<CompletableFuture<Entity>> found = new ArrayList<>();
            for (var w : server.worlds()) {
                CompletableFuture<Entity> f = new CompletableFuture<>();
                found.add(f);
                CompletableFuture.allOf(w.forEachRegion(r -> {
                    var lvl = r.level();
                    Entity e = lvl == null ? null : lvl.entities().get(entityUUID);
                    if (e != null && !f.isDone()) f.complete(e);
                }).toArray(new CompletableFuture[0])).whenComplete((v, ex) -> f.complete(null));
            }
            return CompletableFuture.allOf(found.toArray(new CompletableFuture[0])).thenApply(v -> {
                for (var f : found) {
                    Entity e = f.join();
                    if (e != null) return (List<Rider>) List.<Rider>of(e);
                }
                return List.<Rider>of();
            });
        }
        double ox = x != null ? x : source.x(), oy = y != null ? y : source.y(), oz = z != null ? z : source.z();
        Predicate<Rider> test = buildPredicate(source, ox, oy, oz);
        AABB near = searchBox(ox, oy, oz);
        List<Rider> players = new ArrayList<>();
        String here = source.level().dimension();
        for (Player p : server.players()) if ((!worldLimited || here.equals(p.dimension())) && test.test(p)) players.add(p);
        List<CompletableFuture<List<Entity>>> parts = new ArrayList<>();
        for (var w : worldLimited ? List.of(source.level()) : server.worlds()) {
            java.util.concurrent.ConcurrentLinkedQueue<Entity> hits = new java.util.concurrent.ConcurrentLinkedQueue<>();
            CompletableFuture<List<Entity>> part = new CompletableFuture<>();
            parts.add(part);
            CompletableFuture.allOf(w.forEachRegion(r -> {
                var lvl = r.level();
                if (lvl == null) return;
                candidates(lvl.entities(), near, e -> { if (!e.isRemoved() && test.test(e)) hits.add(e); });
            }).toArray(new CompletableFuture[0])).whenComplete((v, ex) -> {
                java.util.TreeMap<Integer, Entity> byId = new java.util.TreeMap<>();   // region 넘김 중 두 곳에 보인 엔티티는 한 번만
                for (Entity e : hits) byId.putIfAbsent(e.id(), e);
                List<Entity> l = new ArrayList<>(byId.values());
                part.complete(l);
            });
        }
        return CompletableFuture.allOf(parts.toArray(new CompletableFuture[0])).thenApply(v -> {
            List<Rider> all = new ArrayList<>(players);
            for (var part : parts) all.addAll(part.join());
            return sortAndLimit(ox, oy, oz, all);
        });
    }

    /**
     * {@link #findRiders} 의 동기판: 빌림 구간(전역 스레드의 플러그인 명령·region 틱) 안에서 각 region 을 빌려 같은 조건·순서로 바로 고른다.
     * Paper 플러그인 API(EntitySelectorArgumentResolver.resolve)가 결과를 바로 돌려받는 자리. 빌리지 못한 region 은 건너뛴다(엔티티 조회 Now API 와 같다).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public List<Rider> findRidersNow(CommandSource source) throws CommandSyntaxException {
        checkPermissions(source);
        if (playerName != null || !includesEntities) return (List) findPlayers(source);
        if (currentEntity) {
            Rider self = source.entity();
            if (self == null) return List.of();
            if (self instanceof Entity e && !org.domi.furnace.server.world.RegionBorrow.claimEntity(e)) return List.of();
            double sx = x != null ? x : source.x(), sy = y != null ? y : source.y(), sz = z != null ? z : source.z();
            return buildPredicate(source, sx, sy, sz).test(self) ? List.of(self) : List.of();
        }
        var server = source.getServer();
        if (entityUUID != null) {
            Player p = server.playerByUuid(entityUUID);
            if (p != null) return List.of(p);
            for (var w : server.worlds()) {
                for (var r : w.regionizer().regionsSnapshot()) {
                    var lvl = claimedLevel(r);
                    Entity e = lvl == null ? null : lvl.entities().get(entityUUID);
                    if (e != null) return List.of(e);
                }
            }
            return List.of();
        }
        double ox = x != null ? x : source.x(), oy = y != null ? y : source.y(), oz = z != null ? z : source.z();
        Predicate<Rider> test = buildPredicate(source, ox, oy, oz);
        AABB near = searchBox(ox, oy, oz);
        List<Rider> all = new ArrayList<>();
        String here = source.level().dimension();
        for (Player p : server.players()) if ((!worldLimited || here.equals(p.dimension())) && test.test(p)) all.add(p);
        for (var w : worldLimited ? List.of(source.level()) : server.worlds()) {
            java.util.TreeMap<Integer, Entity> byId = new java.util.TreeMap<>();
            for (var r : w.regionizer().regionsSnapshot()) {
                var lvl = claimedLevel(r);
                if (lvl == null) continue;
                candidates(lvl.entities(), near, e -> { if (!e.isRemoved() && test.test(e)) byId.putIfAbsent(e.id(), e); });
            }
            all.addAll(byId.values());
        }
        return sortAndLimit(ox, oy, oz, all);
    }

    /** region 을 빌려(이미 가졌으면 그대로) 그 레벨. 못 빌리면 null. */
    private static org.domi.furnace.server.world.RegionLevel claimedLevel(org.domi.furnace.server.world.Region r) {
        if (!org.domi.furnace.server.world.RegionBorrow.claim(() -> org.domi.furnace.server.world.Regionizer.live(r))) return null;
        var now = org.domi.furnace.server.world.Regionizer.live(r);
        return now == null ? null : now.level();
    }

    public List<Player> findEntities(CommandSource source) throws CommandSyntaxException { return findPlayers(source); }

    /** 위치·거리 말고 옵션 필터(name·tag·type·gamemode 등)만 적용한 판정. */
    public boolean matchesFilters(Rider r) {
        if (!boardPredicates.isEmpty() || !serverPredicates.isEmpty())
            throw new IllegalStateException("team=, scores=, advancements= and predicate= need the server - use matchesFilters(server, r)");
        for (Predicate<Rider> q : predicates) if (!q.test(r)) return false;
        return true;
    }

    /** 점수판·서버 조건까지 포함한 옵션 필터 판정. */
    public boolean matchesFilters(org.domi.furnace.server.ServerCore server, Rider r) {
        for (Predicate<Rider> q : predicates) if (!q.test(r)) return false;
        var board = server.scoreboard();
        for (var bp : boardPredicates) if (!bp.test(board, r)) return false;
        for (var sp : serverPredicates) if (!sp.test(server, r)) return false;
        return true;
    }

    private Predicate<Rider> buildPredicate(CommandSource source, double ox, double oy, double oz) {
        Predicate<Rider> p = q -> true;
        for (Predicate<Rider> q : predicates) p = p.and(q);
        if (!boardPredicates.isEmpty()) {
            var board = source.getServer().scoreboard();
            for (var bp : boardPredicates) p = p.and(q -> bp.test(board, q));
        }
        if (!serverPredicates.isEmpty()) {
            var server = source.getServer();
            for (var sp : serverPredicates) p = p.and(q -> sp.test(server, q));
        }
        AABB box = deltaBox(ox, oy, oz);
        if (box != null) p = p.and(q -> q.boundingBox().intersects(box));   // 충돌 상자와 겹치는가
        if (!range.isAny()) {
            p = p.and(q -> range.matchesSqr(sq(q.x() - ox) + sq(q.y() - oy) + sq(q.z() - oz)));
        }
        return p;
    }

    /** 어떤 조건도 없는가(@s 가 상태를 볼 필요가 없는지). */
    private boolean unconditional() {
        return predicates.isEmpty() && boardPredicates.isEmpty() && serverPredicates.isEmpty() && range.isAny() && dx == null && dy == null && dz == null;
    }

    /** dx·dy·dz 상자(하나도 없으면 null). */
    private AABB deltaBox(double ox, double oy, double oz) {
        if (dx == null && dy == null && dz == null) return null;
        double x1 = ox + (dx == null ? 0 : dx), y1 = oy + (dy == null ? 0 : dy), z1 = oz + (dz == null ? 0 : dz);
        return new AABB(Math.min(ox, x1), Math.min(oy, y1), Math.min(oz, z1), Math.max(ox, x1) + 1, Math.max(oy, y1) + 1, Math.max(oz, z1) + 1);
    }

    /**
     * 조건을 통과할 수 있는 엔티티가 모두 드는 상자(바닐라처럼 dx 상자, 없으면 distance 최대값 둘레). 좁힐 수 없으면 null.
     * distance 는 발 위치로 재므로 몸통 상자가 발에서 조금 벗어난 것(그림·액자)도 들도록 넉넉히 넓힌다 — 정확한 판정은 조건이 한다.
     */
    private AABB searchBox(double ox, double oy, double oz) {
        AABB box = deltaBox(ox, oy, oz);
        if (box != null || range.max() == null) return box;
        double d = Math.abs(range.max()) + 2.0;
        return new AABB(ox - d, oy - d, oz - d, ox + d, oy + d, oz + d);
    }

    /** 상자가 있으면 그 둘레 구역만, 없으면 모두 훑는다. */
    private static void candidates(org.domi.furnace.server.entity.EntityStore store, AABB box, java.util.function.Consumer<Entity> out) {
        if (box == null) for (Entity e : store.all()) out.accept(e);
        else store.forEachInAnySize(box, out);
    }

    private <T extends Rider> List<T> sortAndLimit(double ox, double oy, double oz, List<T> list) {
        if (list.size() > 1) {
            switch (order) {
                case NEAREST -> list.sort(Comparator.comparingDouble(q -> sq(q.x() - ox) + sq(q.y() - oy) + sq(q.z() - oz)));
                case FURTHEST -> list.sort(Comparator.comparingDouble(q -> -(sq(q.x() - ox) + sq(q.y() - oy) + sq(q.z() - oz))));
                case RANDOM -> Collections.shuffle(list);
                case ARBITRARY -> { }
            }
        }
        return list.size() > maxResults ? new ArrayList<>(list.subList(0, maxResults)) : list;
    }

    private static double sq(double v) { return v * v; }

    /** 바닐라 EntitySelector.joinNames — ComponentUtils.formatList(회색 ", " 구분). */
    public static Text joinNames(List<Player> players) {
        Text out = Text.empty();
        for (int i = 0; i < players.size(); i++) {
            if (i > 0) out = out.append(Text.text(", ").color(org.domi.furnace.api.text.NamedTextColor.GRAY));
            out = out.append(Text.text(players.get(i).name()));
        }
        return out;
    }
}

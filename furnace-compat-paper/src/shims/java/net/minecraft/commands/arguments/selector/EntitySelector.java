package net.minecraft.commands.arguments.selector;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * 엔티티 선택자(Mojang 이름 shim): {@code EntityArgument} 가 서버 선택자 읽개로 읽은 것({@link #furnaceOf})이고, 고르기는 서버 선택자가 한다
 * (같은 조건·정렬·개수 — 서버가 바닐라 선택자를 옮긴 것). 고르기가 빈 목록·여럿일 때의 오류는 바닐라 그대로. 나머지 멤버는 Paper 몸통.
 */
class EntitySelector {

    public static final int INFINITE = Integer.MAX_VALUE;
    public static final java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, List<? extends Entity>> ORDER_ARBITRARY = (pos, list) -> {};

    /** 바닐라 ANY_TYPE: 종류를 가리지 않는다. */
    private static final net.minecraft.world.level.entity.EntityTypeTest<Entity, ?> ANY_TYPE = new net.minecraft.world.level.entity.EntityTypeTest<Entity, Entity>() {
        public Entity tryCast(Entity entity) { return entity; }

        public Class<? extends Entity> getBaseClass() { return Entity.class; }
    };

    private final int maxResults;
    private final boolean includesEntities;
    private final boolean worldLimited;
    private final List<java.util.function.Predicate<Entity>> contextFreePredicates;
    private final net.minecraft.advancements.critereon.MinMaxBounds.Doubles range;
    private final java.util.function.Function<net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> position;
    private final net.minecraft.world.phys.AABB aabb;
    private final java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, List<? extends Entity>> order;
    private final boolean currentEntity;
    private final String playerName;
    private final java.util.UUID entityUUID;
    private final net.minecraft.world.level.entity.EntityTypeTest<Entity, ?> type;
    private final boolean usesSelector;

    /** 서버 선택자(여럿 고르는 판 — 하나만 고르는 판의 오류는 아래 find* 가 바닐라처럼 낸다). 없으면 서버가 읽지 않은 선택자. */
    private org.domi.furnace.api.command.VanillaArg.Selector furnaceSelector;

    /** 바닐라 생성자(EntitySelectorParser.getSelector 가 부른다). 조건·범위·정렬은 들고만 있다 — 고르기는 서버 선택자를 든 것만 된다. */
    public EntitySelector(int maxResults, boolean includesEntities, boolean worldLimited, List<java.util.function.Predicate<Entity>> contextFreePredicates,
                          net.minecraft.advancements.critereon.MinMaxBounds.Doubles range, java.util.function.Function<net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> position,
                          net.minecraft.world.phys.AABB aabb, java.util.function.BiConsumer<net.minecraft.world.phys.Vec3, List<? extends Entity>> order, boolean currentEntity,
                          String playerName, java.util.UUID entityUUID, net.minecraft.world.entity.EntityType<?> type, boolean usesSelector) {
        this.maxResults = maxResults;
        this.includesEntities = includesEntities;
        this.worldLimited = worldLimited;
        this.contextFreePredicates = contextFreePredicates;
        this.range = range;
        this.position = position;
        this.aabb = aabb;
        this.order = order;
        this.currentEntity = currentEntity;
        this.playerName = playerName;
        this.entityUUID = entityUUID;
        this.type = type == null ? ANY_TYPE : type;
        this.usesSelector = usesSelector;
    }

    /** 서버 선택자를 든 선택자(개수 한도·엔티티 포함·자기 자신·선택자 쓰임은 바닐라 게터용). */
    public static EntitySelector furnaceOf(org.domi.furnace.api.command.VanillaArg.Selector selector, int maxResults, boolean includesEntities, boolean currentEntity, boolean usesSelector) {
        EntitySelector s = new EntitySelector(maxResults, includesEntities, false, List.of(), null, java.util.function.Function.identity(), null, ORDER_ARBITRARY,
                currentEntity, null, null, selector.onlyType() == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .getValue(net.minecraft.resources.ResourceLocation.parse(selector.onlyType())), usesSelector);
        s.furnaceSelector = selector;
        return s;
    }

    /** Paper 비공개 addEntities: 그 월드(상자가 있으면 그 안)에서 종류·조건이 맞는 엔티티를 한도까지 담는다(Paper 의 월드 전체 훑기는 청크 시스템 것이라 Bukkit 목록으로). */
    private void addEntities(List<Entity> result, net.minecraft.server.level.ServerLevel world, net.minecraft.world.phys.AABB box, java.util.function.Predicate<Entity> predicate) {
        int limit = this.order == ORDER_ARBITRARY ? this.maxResults : Integer.MAX_VALUE;
        if (result.size() >= limit) return;
        var found = this.aabb == null ? world.getWorld().getEntities()
                : world.getWorld().getNearbyEntities(new org.bukkit.util.BoundingBox(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
        for (org.bukkit.entity.Entity bukkit : found) {
            Entity entity = ((org.bukkit.craftbukkit.entity.CraftEntity) bukkit).getHandle();
            if ((this.type == ANY_TYPE || entity.getType() == this.type) && predicate.test(entity)) {
                result.add(entity);
                if (result.size() >= limit) return;
            }
        }
    }

    public int getMaxResults() { return this.maxResults; }

    public boolean includesEntities() { return this.includesEntities; }

    public boolean isSelfSelector() { return this.currentEntity; }

    public boolean isWorldLimited() { return this.worldLimited; }

    public boolean usesSelector() { return this.usesSelector; }

    private org.domi.furnace.api.command.VanillaArg.Selector furnace(String what) {
        var s = this.furnaceSelector;
        if (s == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("EntitySelector#" + what, "only selectors read by EntityArgument are resolved by the server");
        return s;
    }

    public Entity findSingleEntity(CommandSourceStack source) throws CommandSyntaxException {
        List<? extends Entity> list = this.findEntities(source);
        if (list.isEmpty()) throw org.domi.furnace.compat.nms.NmsSelectors.error("NO_ENTITIES_FOUND").create();
        if (list.size() > 1) throw org.domi.furnace.compat.nms.NmsSelectors.error("ERROR_NOT_SINGLE_ENTITY").create();
        return list.get(0);
    }

    public List<? extends Entity> findEntities(CommandSourceStack source) throws CommandSyntaxException {
        return org.domi.furnace.compat.nms.NmsSelectors.entities(this.furnace("findEntities"), source);
    }

    public ServerPlayer findSinglePlayer(CommandSourceStack source) throws CommandSyntaxException {
        List<ServerPlayer> list = this.findPlayers(source);
        if (list.size() != 1) throw org.domi.furnace.compat.nms.NmsSelectors.error("NO_PLAYERS_FOUND").create();
        return list.get(0);
    }

    public List<ServerPlayer> findPlayers(CommandSourceStack source) throws CommandSyntaxException {
        return org.domi.furnace.compat.nms.NmsSelectors.players(this.furnace("findPlayers"), source);
    }
}

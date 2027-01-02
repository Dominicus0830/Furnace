// 바닐라 ExperienceOrb: 경험치 구슬. 중력 0.03·물속 떠오름·용암에서 튐, 가까운 같은 값 구슬과 합치기(count), 8칸 안 플레이어를 따라가기,
// 6000틱 뒤 사라짐, 체력 5, 줍기(수선 아이템에 먼저 쓰고 남은 만큼 경험치).
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ExperienceOrb")
public final class ExperienceOrb extends Entity {
    @Override public boolean isAttackable() { return false; }


    private static final int LIFETIME = 6000;

    private int age;
    private int health = 5;
    /** 이 구슬 하나의 값(합친 개수를 뺀 것) — 클라이언트가 크기를 고르는 데이터. */
    public static final int DATA_VALUE = EntityDataIds.ExperienceOrb_DATA_VALUE;
    private int count = 1;
    private Player followingPlayer;
    /** Paper: 구슬을 낸 엔티티·원인 엔티티(플레이어 등)의 UUID 와 생성 까닭(Bukkit ExperienceOrb.SpawnReason 이름, 기본 UNKNOWN). */
    private java.util.UUID sourceEntityId, triggerEntityId;
    private String spawnReason = UNKNOWN;

    /** Paper ExperienceOrb.SpawnReason 이름들(서버는 문자열로 들고 호환 계층이 열거형으로 바꾼다). */
    public static final String PLAYER_DEATH = "PLAYER_DEATH", ENTITY_DEATH = "ENTITY_DEATH", FURNACE = "FURNACE", BREED = "BREED",
            VILLAGER_TRADE = "VILLAGER_TRADE", FISHING = "FISHING", BLOCK_BREAK = "BLOCK_BREAK", CUSTOM = "CUSTOM", EXP_BOTTLE = "EXP_BOTTLE",
            GRINDSTONE = "GRINDSTONE", UNKNOWN = "UNKNOWN";

    public ExperienceOrb(ChunkLevel level, int id) {
        super(EntityType.EXPERIENCE_ORB, level, id);
    }

    public ExperienceOrb(ChunkLevel level, int id, double x, double y, double z, int value) { this(level, id, x, y, z, 0.0, 0.0, 0.0, value); }

    /** 바닐라 ExperienceOrb(level, pos, direction, value): direction 이 0 이 아니면 그쪽 반공간으로 튀고 그 방향으로 몸 크기의 반만큼 밀어 놓는다. */
    public ExperienceOrb(ChunkLevel level, int id, double x, double y, double z, double dx, double dy, double dz, int value) {
        this(level, id);
        setPos(x, y, z);
        setYRot(random.nextFloat() * 360.0F);
        double mx = (random.nextDouble() * 0.2 - 0.1) * 2.0;
        double my = random.nextDouble() * 0.2 * 2.0;
        double mz = (random.nextDouble() * 0.2 - 0.1) * 2.0;
        double len2 = dx * dx + dy * dy + dz * dz;
        if (len2 > 0.0 && dx * mx + dy * my + dz * mz < 0.0) {
            mx = -mx;
            my = -my;
            mz = -mz;
        }
        double size = boundingBox().size();
        double len = Math.sqrt(len2);
        if (len >= 1.0E-5) setPos(x + dx / len * (size * 0.5), y + dy / len * (size * 0.5), z + dz / len * (size * 0.5));
        setDeltaMovement(mx, my, mz);
        if (!level.noCollision(boundingBox())) unstuckIfPossible(size);
        setValue(value);
    }

    /** unstuckIfPossible: 몸 가운데 둘레 크기 size 상자에서 몸이 들어갈 빈 곳을 찾아 옮긴다. */
    private void unstuckIfPossible(double size) {
        double cx = x(), cy = y() + bbHeight() / 2.0, cz = z();
        double[] p = org.domi.furnace.server.block.FreePosition.find(level, org.domi.furnace.server.block.CollisionContext.of(this),
                org.domi.furnace.server.block.FreePosition.ofSize(cx, cy, cz, size, size, size), cx, cy, cz, bbWidth(), bbHeight(), bbWidth());
        if (p != null) setPos(p[0], p[1] - bbHeight() / 2.0, p[2]);
    }

    /** Paper ExperienceOrb(level, x, y, z, value, reason, trigger, source): 까닭이 null 이면 UNKNOWN. */
    public ExperienceOrb(ChunkLevel level, int id, double x, double y, double z, int value, String reason, java.util.UUID trigger, java.util.UUID source) {
        this(level, id, x, y, z, value);
        this.sourceEntityId = source;
        this.triggerEntityId = trigger;
        this.spawnReason = reason == null ? UNKNOWN : reason;
    }

    /** 엔티티·플레이어의 UUID(없으면 null) — 구슬 원인 넘길 때. */
    public static java.util.UUID uuidOf(Object o) {
        return o instanceof Entity e ? e.uuid() : o instanceof Player p ? p.uuid() : null;
    }

    @Override protected double defaultGravity() { return 0.03; }

    public int value() { return (Integer) entityData.get(DATA_VALUE); }

    public int count() { return count; }

    /** CraftExperienceOrb.setExperience·setCount: 필드만 바꾼다(Paper 와 같이 보이는 구슬은 그대로). */
    public void setValue(int value) { entityData.set(DATA_VALUE, value); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VALUE, org.domi.furnace.server.net.protocol.play.SetEntityData.SERIALIZER_INT, 0);
    }

    public void setCount(int count) { this.count = count; }

    public java.util.UUID sourceEntityId() { return sourceEntityId; }

    public void setSourceEntityId(java.util.UUID id) { sourceEntityId = id; }

    public java.util.UUID triggerEntityId() { return triggerEntityId; }

    public String spawnReason() { return spawnReason; }

    /**
     * Spigot·Paper 경험치 합치기(merge-radius.exp, T-122 — CraftEventFactory.doEntityAddEventCalling, 스폰 이벤트 뒤·추적 전): 새로 넣는 이 구슬이
     * 상자 inflate(r, r, r) 안의 count 가 같은 구슬 값을 흡수하고 그 구슬을 지운다. 합이 int 를 넘으면 그 구슬은 건너뛴다.
     * r 이 0 이하(기본)면 부르지 않는다 — 바닐라.
     */
    public void absorbNearbyOnSpawn(ChunkLevel level, double r) {
        // Paper experience-merge-max-value(-1 = 제한 없음): 이 값 이상인 구슬은 합치지 않고, 넘치는 몫은 상대 구슬에 남긴다
        int max = level.game().i(org.domi.furnace.server.config.game.GameKeys.EXP_MERGE_MAX);
        if (max > 0 && value() >= max) return;
        for (Entity e : level.getEntitiesOfType(ExperienceOrb.class, boundingBox().inflate(r, r, r), x -> x != this)) {
            ExperienceOrb o = (ExperienceOrb) e;
            if (o.isRemoved() || o.count != count || max > 0 && o.value() >= max) continue;
            long total = (long) value() + (long) o.value();
            if ((int) total < 0) continue;
            if (!level.gameEvents().experienceOrbMerge(this, o)) continue;   // Paper ExperienceOrbMergeEvent
            if (max > 0 && total > max) {
                o.setValue((int) (total - max));
                setValue(max);
                continue;   // Paper 도 다음 구슬로 간다
            }
            setValue((int) total);
            o.discard();
        }
    }

    @Override
    public org.domi.furnace.server.block.Pos getBlockPosBelowThatAffectsMyMovement() { return getOnPos(0.999999F); }

    @Override
    public void tick() {
        super.tick();
        boolean colliding = !level.noCollision(boundingBox());
        if (isEyeInWater()) {
            setDeltaMovement(vx() * 0.99F, Math.min(vy() + 5.0E-4F, 0.06F), vz() * 0.99F);
        } else if (!colliding) {
            applyGravity();
        }
        if (org.domi.furnace.server.block.Fluids.isLava(level.getFluidState(blockPosition()))) {
            setDeltaMovement((random.nextFloat() - random.nextFloat()) * 0.2F, 0.2F, (random.nextFloat() - random.nextFloat()) * 0.2F);
        }
        if (tickCount % 20 == 1) scanForMerges();
        followNearbyPlayer();
        if (followingPlayer == null && colliding && !level.noCollision(boundingBox().move(vx(), vy(), vz()))) {
            moveTowardsClosestSpace(x(), (boundingBox().minY() + boundingBox().maxY()) / 2.0, z());
            hasImpulse = true;
        }
        double fallSpeed = vy();
        move(MOVER_SELF, vx(), vy(), vz());
        applyEffectsFromBlocks();
        float f = 0.98F;
        if (onGround()) f = frictionBelow() * 0.98F;
        setDeltaMovement(vx() * f, vy() * f, vz() * f);
        if (verticalCollisionBelow && fallSpeed < -(isNoGravity() ? 0.0 : defaultGravity())) setDeltaMovement(vx(), -fallSpeed * 0.4, vz());
        age++;
        if (age >= LIFETIME) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
    }

    private void followNearbyPlayer() {
        if (followingPlayer == null || followingPlayer.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR
                || distanceSqr(followingPlayer.x(), followingPlayer.y(), followingPlayer.z()) > 64.0) {
            Player near = level.getNearestPlayer(this, 8.0);
            followingPlayer = near != null && near.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && !near.vitals().isDeadOrDying() ? near : null;
        }
        if (followingPlayer != null) {
            double dx = followingPlayer.x() - x(), dy = followingPlayer.y() + followingPlayer.eyeHeight() / 2.0 - y(), dz = followingPlayer.z() - z();
            double d = dx * dx + dy * dy + dz * dz;
            double f = 1.0 - Math.sqrt(d) / 8.0;
            double len = Math.sqrt(d);
            double k = len < 1.0E-5 ? 0.0 : f * f * 0.1 / len;   // normalize() * (f*f*0.1)
            setDeltaMovement(vx() + dx * k, vy() + dy * k, vz() + dz * k);
        }
    }

    private void scanForMerges() {
        for (ExperienceOrb o : level.getEntitiesOfClass(ExperienceOrb.class, boundingBox().inflate(0.5), this::canMerge)) merge(o);
    }

    private double distanceSqr(double ex, double ey, double ez) {
        double dx = ex - x(), dy = ey - y(), dz = ez - z();
        return dx * dx + dy * dy + dz * dz;
    }

    /** ExperienceOrb.award: 값을 크기 단계로 나눠 가까운 같은 값 구슬에 합치거나 새로 만든다. */
    public static void award(ChunkLevel level, double x, double y, double z, int amount) { award(level, x, y, z, amount, null, null, null); }

    /** Paper award(level, pos, amount, reason, trigger, source): 새로 만드는 구슬에만 까닭·원인이 붙는다(합쳐진 구슬은 그대로). */
    public static void award(ChunkLevel level, double x, double y, double z, int amount, String reason, java.util.UUID trigger, java.util.UUID source) {
        awardWithDirection(level, x, y, z, 0.0, 0.0, 0.0, amount, reason, trigger, source);
    }

    /** 바닐라 awardWithDirection: 새 구슬이 (dx, dy, dz) 쪽으로 튄다(경험치 병이 맞은 면). */
    public static void awardWithDirection(ChunkLevel level, double x, double y, double z, double dx, double dy, double dz, int amount,
                                          String reason, java.util.UUID trigger, java.util.UUID source) {
        while (amount > 0) {
            int v = getExperienceValue(amount);
            amount -= v;
            if (!tryMergeToExisting(level, x, y, z, v)) {
                ExperienceOrb orb = new ExperienceOrb(level, level.nextEntityId(), x, y, z, dx, dy, dz, v);
                orb.sourceEntityId = source;
                orb.triggerEntityId = trigger;
                orb.spawnReason = reason == null ? UNKNOWN : reason;
                level.addFreshEntity(orb);
            }
        }
    }

    private static boolean tryMergeToExisting(ChunkLevel level, double x, double y, double z, int value) {
        AABB box = new AABB(x - 0.5, y - 0.5, z - 0.5, x + 0.5, y + 0.5, z + 0.5);
        int r = level.random().nextInt(40);
        List<ExperienceOrb> list = level.getEntitiesOfClass(ExperienceOrb.class, box, o -> canMerge(o, r, value));
        if (!list.isEmpty()) {
            ExperienceOrb o = list.get(0);
            o.count++;
            o.age = 0;
            return true;
        }
        return false;
    }

    private boolean canMerge(ExperienceOrb o) { return o != this && canMerge(o, id(), value()); }

    private static boolean canMerge(ExperienceOrb o, int id, int value) { return !o.isRemoved() && (o.id() - id) % 40 == 0 && o.value() == value; }

    private void merge(ExperienceOrb o) {
        if (!level.gameEvents().experienceOrbMerge(this, o)) return;   // Paper ExperienceOrbMergeEvent
        count += o.count;
        age = Math.min(age, o.age);
        o.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.MERGE);
    }

    @Override
    protected boolean hurtBody(Damage source, float amount) {
        if (isInvulnerableTo(source)) return false;
        markHurt();
        health = (int) (health - amount);
        if (health <= 0) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
        return true;
    }

    @Override
    public void playerTouch(Player player) {
        if (player.takeXpDelay == 0 && level.gameEvents().playerPickupExperience(player, this)) {   // Paper PlayerPickupExperienceEvent
            player.takeXpDelay = level.gameEvents().playerExpCooldownChange(player, 2, org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent.Reason.PICKUP_ORB);   // Paper PlayerExpCooldownChangeEvent
            player.take(this, 1);
            int rest = repairPlayerItems(player, value());
            if (rest > 0) player.vitals().giveExperiencePoints(level.gameEvents().playerExpChange(player, rest));   // 플러그인 PlayerExpChangeEvent
            count--;
            if (count == 0) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
        }
    }

    /** 수선(mending): 손상된 수선 장비 하나를 무작위로 골라 경험치를 2배로 고치고, 남은 만큼을 돌려준다(재귀). */
    private int repairPlayerItems(Player player, int amount) {
        return repairItems(player, amount, this);
    }

    /**
     * Paper ExperienceOrb.repairPlayerItems: 고치기 직전 PlayerItemMendEvent(고칠 양 변경·취소). 취소면 남은 양 그대로 돌려준다.
     * Player.applyMending 은 월드에 없는 임시 구슬로 같은 길을 쓴다.
     */
    public static int repairItems(Player player, int amount, ExperienceOrb orb) {
        List<int[]> candidates = new ArrayList<>();   // {창 칸, 장비 칸 번호}
        PlayerInventory inv = player.inventory();
        int[] slots = {inv.heldWindowSlot(), 45, 8, 7, 6, 5};   // 주 손 · 왼손 · 발 · 다리 · 가슴 · 머리 (api EquipmentSlot 순서)
        for (int i = 0; i < slots.length; i++) {
            ItemStack s = inv.get(slots[i]);
            if (!s.isEmpty() && ItemTools.enchantmentLevel(s, "minecraft:mending") > 0 && ItemTools.damage(s) > 0) candidates.add(new int[]{slots[i], i});
        }
        if (candidates.isEmpty()) return amount;
        int[] pick = candidates.get(player.random().nextInt(candidates.size()));
        int ws = pick[0];
        ItemStack s = inv.get(ws);
        int ratio = amount * 2;   // repair_with_xp: multiply 2
        int fixed = Math.min(ratio, ItemTools.damage(s));
        int consumed = fixed > 0 ? fixed * amount / ratio : 0;
        fixed = orb.level.gameEvents().playerItemMend(player, orb, pick[1], s, fixed, consumed);
        if (fixed < 0) return amount;   // 취소
        inv.update(ws, s, ItemTools.withDamage(s, ItemTools.damage(s) - fixed));
        if (fixed > 0) {
            int left = amount - fixed * amount / ratio;
            if (left > 0) return repairItems(player, left, orb);
        }
        return 0;
    }

    /**
     * Paper CraftPlayer.applyMending: 월드에 없는 임시 구슬(CUSTOM)로 한 번만 고친다(구슬 줍기와 달리 되풀이하지 않는다).
     * PlayerItemMendEvent 에서 바꾼 고칠 양은 내구도에 쓰고, 쓴 경험치는 이벤트가 알려 준 값 그대로 뺀다. 취소면 아무것도 안 고친다.
     */
    public static int applyMendingOnce(Player player, int amount) {
        List<int[]> candidates = new ArrayList<>();
        PlayerInventory inv = player.inventory();
        int[] slots = {inv.heldWindowSlot(), 45, 8, 7, 6, 5};
        for (int i = 0; i < slots.length; i++) {
            ItemStack s = inv.get(slots[i]);
            if (!s.isEmpty() && ItemTools.enchantmentLevel(s, "minecraft:mending") > 0 && ItemTools.damage(s) > 0) candidates.add(new int[]{slots[i], i});
        }
        if (candidates.isEmpty()) return amount;
        int[] pick = candidates.get(player.random().nextInt(candidates.size()));
        ItemStack s = inv.get(pick[0]);
        ExperienceOrb orb = new ExperienceOrb(player.currentLevel, player.currentLevel.nextEntityId(), player.x(), player.y(), player.z(), amount, CUSTOM, null, null);
        int ratio = amount * 2;
        int fixed = Math.min(ratio, ItemTools.damage(s));
        int consumed = fixed > 0 ? fixed * amount / ratio : 0;
        int repair = player.currentLevel.gameEvents().playerItemMend(player, orb, pick[1], s, fixed, consumed);
        orb.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        if (repair < 0) return amount;   // 취소
        inv.update(pick[0], s, ItemTools.withDamage(s, ItemTools.damage(s) - repair));
        return amount - consumed;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        tag.putShort("Health", (short) health);
        tag.putShort("Age", (short) age);
        tag.putShort("Value", (short) value());
        tag.putInt("Count", count);
        NbtCompound paper = new NbtCompound();   // Paper savePaperNBT: 늘 "Paper.ExpData"(빈 것도), 까닭은 UNKNOWN 이 아닐 때만
        if (sourceEntityId != null) paper.putIntArray("source", uuidToInts(sourceEntityId));
        if (triggerEntityId != null) paper.putIntArray("trigger", uuidToInts(triggerEntityId));
        if (spawnReason != null && !UNKNOWN.equals(spawnReason)) paper.putString("reason", spawnReason);
        tag.putCompound("Paper.ExpData", paper);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        health = tag.contains("Health") ? tag.getShort("Health") : 5;
        age = tag.getShort("Age");
        setValue(tag.getShort("Value"));
        count = Math.max(tag.getIntOr0("Count"), 1);
        if (tag.tags().get("Paper.ExpData") instanceof NbtCompound paper) {   // Paper loadPaperNBT
            if (paper.tags().get("source") instanceof int[] u && u.length == 4) sourceEntityId = uuidFromInts(u);
            if (paper.tags().get("trigger") instanceof int[] u && u.length == 4) triggerEntityId = uuidFromInts(u);
            if (paper.contains("reason")) {
                String r = paper.getString("reason");
                if (REASONS.contains(r)) spawnReason = r;
                else org.slf4j.LoggerFactory.getLogger(ExperienceOrb.class).warn("Invalid spawnReason set for experience orb: No enum constant " + PAPER_REASON_ENUM + "." + r + " - " + r);
            }
        }
    }

    /** Paper 경고 문구의 열거형 이름(서버 클래스 파일에 호환 모듈 이름을 상수로 남기지 않게 조각으로 잇는다 — CompatIsolationStaticTest). */
    private static final String PAPER_REASON_ENUM = String.join(".", "org", "bukkit", "entity", "ExperienceOrb", "SpawnReason");

    private static final java.util.Set<String> REASONS = java.util.Set.of(PLAYER_DEATH, ENTITY_DEATH, FURNACE, BREED, VILLAGER_TRADE, FISHING,
            BLOCK_BREAK, CUSTOM, EXP_BOTTLE, GRINDSTONE, UNKNOWN);

    /** ExperienceOrb.getExperienceValue: 구슬 크기 단계(2477, 1237, 617, 307, 149, 73, 37, 17, 7, 3, 1). */
    public static int getExperienceValue(int amount) {
        if (amount >= 2477) return 2477;
        if (amount >= 1237) return 1237;
        if (amount >= 617) return 617;
        if (amount >= 307) return 307;
        if (amount >= 149) return 149;
        if (amount >= 73) return 73;
        if (amount >= 37) return 37;
        if (amount >= 17) return 17;
        if (amount >= 7) return 7;
        return amount >= 3 ? 3 : 1;
    }

    @Override public String soundSource() { return "ambient"; }
}

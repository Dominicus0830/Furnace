// 바닐라 ArmorStand: 손 2칸·방어구 4칸을 놓는 거치대. 우클릭한 높이로 칸을 골라 아이템을 바꿔 끼우고, 때리면 5틱 안에 두 번째 타격에 부서진다(아이템과 장비를 떨군다).
// 자세는 머리·몸·양팔·양다리 회전(데이터 16~21), 플래그(작게·팔·받침 없음·마커)는 15 번.
// 부술 때(크리에이티브·두 번째 타격) 참나무 널빤지 블록 입자를 뿌리고, 맨손/도구로 부순 거치대 아이템은 거치대의 커스텀 이름을 이어받는다.
// TODO: 탑승자 처리(없음).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.decoration.ArmorStand")
public class ArmorStand extends LivingEntity {

    private static final String[] FALL_SOUNDS = {"minecraft:entity.armor_stand.fall", "minecraft:entity.armor_stand.fall"};

    @Override
    public String[] fallSounds() { return FALL_SOUNDS; }


    /** ArmorStand.isAffectedByPotions = false. */
    @Override public boolean isAffectedByPotions() { return false; }

    /** ArmorStand.isPushable = false. */
    @Override public boolean isPushable() { return false; }

    /** ArmorStand.pushEntities: 거리² 0.2 이하의 탈 수 있는 광산 수레만 민다. */
    @Override
    protected void pushEntities() {
        if (level == null || !level.game().bool(org.domi.furnace.server.config.game.GameKeys.ARMOR_STAND_COLLISIONS)) return;
        for (Entity e : level.getEntitiesOfType(AbstractMinecart.class, boundingBox(), en -> ((AbstractMinecart) en).getMinecartType() == AbstractMinecart.Type.RIDEABLE)) {
            double dx = x() - e.x(), dy = y() - e.y(), dz = z() - e.z();
            if (dx * dx + dy * dy + dz * dz <= 0.2) e.push(this);
        }
    }

    /** ArmorStand.thunderHit: 번개에 맞아도 아무 일 없다. */
    @Override
    public void thunderHit(org.domi.furnace.server.block.ChunkLevel level, LightningBolt bolt) {}

    public static final int DATA_CLIENT_FLAGS = EntityDataIds.ArmorStand_DATA_CLIENT_FLAGS, DATA_HEAD_POSE = EntityDataIds.ArmorStand_DATA_HEAD_POSE, DATA_BODY_POSE = EntityDataIds.ArmorStand_DATA_BODY_POSE, DATA_LEFT_ARM_POSE = EntityDataIds.ArmorStand_DATA_LEFT_ARM_POSE, DATA_RIGHT_ARM_POSE = EntityDataIds.ArmorStand_DATA_RIGHT_ARM_POSE,
            DATA_LEFT_LEG_POSE = EntityDataIds.ArmorStand_DATA_LEFT_LEG_POSE, DATA_RIGHT_LEG_POSE = EntityDataIds.ArmorStand_DATA_RIGHT_LEG_POSE;
    public static final int FLAG_SMALL = 1, FLAG_SHOW_ARMS = 4, FLAG_NO_BASE_PLATE = 8, FLAG_MARKER = 16;
    private static final String[] POSE_NAMES = {"Head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
    private static final int[] POSE_IDS = {DATA_HEAD_POSE, DATA_BODY_POSE, DATA_LEFT_ARM_POSE, DATA_RIGHT_ARM_POSE, DATA_LEFT_LEG_POSE, DATA_RIGHT_LEG_POSE};
    private static final float[][] POSE_DEFAULTS = {{0, 0, 0}, {0, 0, 0}, {-10, 0, -10}, {-15, 0, 10}, {-1, 0, -1}, {1, 0, 1}};

    private final ItemStack[] handItems = {ItemStack.EMPTY, ItemStack.EMPTY};
    private final ItemStack[] armorItems = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private int disabledSlots;
    public long lastHit = Long.MIN_VALUE / 2;

    public ArmorStand(ChunkLevel level, int id) {
        super(EntityType.ARMOR_STAND, level, id);
        setMaxUpStep(0.0F);
        if (level != null) canTick = level.game().bool(org.domi.furnace.server.config.game.GameKeys.ARMOR_STAND_TICK);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CLIENT_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        for (int i = 0; i < 6; i++) entityData.define(POSE_IDS[i], SetEntityData.SERIALIZER_ROTATIONS, POSE_DEFAULTS[i].clone());
    }

    // ------------------------------------------------------------------ 장비

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return switch (slot.type()) {
            case HAND -> handItems[slot.index()];
            case ARMOR -> armorItems[slot.index()];
        };
    }

    /** ArmorStand.setItemSlot: 손·방어구 칸을 바꾸고 onEquipItem(old, new). */
    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        ItemStack old;
        switch (slot.type()) {
            case HAND -> { old = handItems[slot.index()]; handItems[slot.index()] = stack; }
            case ARMOR -> { old = armorItems[slot.index()]; armorItems[slot.index()] = stack; }
            default -> throw new IllegalStateException();
        }
        noTickEquipmentDirty = true;   // Paper setItemSlot
        onEquipItem(slot, old, stack);
    }

    /** 제자리 수정 — 장착 소리·게임 이벤트 없이. */
    @Override
    public void updateItemSlot(EquipmentSlot slot, ItemStack stack) {
        switch (slot.type()) {
            case HAND -> handItems[slot.index()] = stack;
            case ARMOR -> armorItems[slot.index()] = stack;
        }
    }

    // ------------------------------------------------------------------ 투명

    /** 바닐라 ArmorStand.invisible: 마지막으로 정한 투명 — 효과가 바뀌어도 거치대는 투명 효과가 아니라 이 값으로 돌아간다. */
    private boolean invisible;

    @Override
    public void setInvisible(boolean v) {
        invisible = v;
        super.setInvisible(v);
    }

    /** ArmorStand.updateInvisibilityStatus: 투명 효과·효과 입자를 보지 않는다. */
    @Override
    protected void updateInvisibilityStatus() { setInvisible(invisible); }

    // ------------------------------------------------------------------ 플래그

    private boolean flag(int f) { return ((Byte) entityData.get(DATA_CLIENT_FLAGS) & f) != 0; }

    private void setFlag(int f, boolean on) {
        byte b = (Byte) entityData.get(DATA_CLIENT_FLAGS);
        entityData.set(DATA_CLIENT_FLAGS, (byte) (on ? b | f : b & ~f));
    }

    public boolean isSmall() { return flag(FLAG_SMALL); }

    public void setSmall(boolean v) { setFlag(FLAG_SMALL, v); }

    public boolean showArms() { return flag(FLAG_SHOW_ARMS); }

    public void setShowArms(boolean v) { setFlag(FLAG_SHOW_ARMS, v); }

    public boolean noBasePlate() { return flag(FLAG_NO_BASE_PLATE); }

    public void setNoBasePlate(boolean v) { setFlag(FLAG_NO_BASE_PLATE, v); }

    public boolean isMarker() { return flag(FLAG_MARKER); }

    /** 바닐라 hasPhysics: marker 도 NoGravity 도 아니다. */
    private boolean hasPhysics() { return !isMarker() && !isNoGravity(); }

    @Override public boolean isBaby() { return isSmall(); }

    @Override public boolean ignoreExplosion() { return isInvisible(); }

    @Override public boolean isIgnoringBlockTriggers() { return isMarker(); }

    @Override public boolean skipAttackInteraction(Player attacker) { return !attacker.mayInteract(level, blockPosition()); }

    /** 바닐라 ArmorStand.isEffectiveAi: 물리(marker 도 NoGravity 도 아님)가 있을 때만 움직인다. */
    @Override protected boolean isEffectiveAi() { return super.isEffectiveAi() && hasPhysics(); }

    /** getPistonPushReaction: 마커면 IGNORE. */
    @Override
    public boolean ignoresPistonPush() { return isMarker(); }

    public void setMarker(boolean v) {
        setFlag(FLAG_MARKER, v);
        noPhysics = !hasPhysics();
    }

    /** ArmorStand.onSyncedDataUpdated: 깃발 칸이 바뀌면 refreshDimensions(blocksBuilding 은 서버에 아직 없음). */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_CLIENT_FLAGS) refreshDimensions();
        super.onSyncedDataUpdated(index);
    }

    private static final EntityDimensions MARKER_DIMENSIONS = EntityDimensions.fixed(0.0F, 0.0F);
    private static final EntityDimensions BABY_DIMENSIONS = EntityDimensions.of(EntityType.ARMOR_STAND).scale(0.5F);

    @Override
    public EntityDimensions getDimensions(int pose) { return isMarker() ? MARKER_DIMENSIONS : isBaby() ? BABY_DIMENSIONS : EntityDimensions.of(type); }

    /** 크기가 바뀌어도 자리는 밀지 않는다. */
    @Override
    protected void refreshDimensions() {
        double px = x(), py = y(), pz = z();
        super.refreshDimensions();
        setPos(px, py, pz);
    }

    public float[] pose(int index) { return (float[]) entityData.get(POSE_IDS[index]); }

    public void setPose(int index, float[] rot) { entityData.set(POSE_IDS[index], rot); }

    /** 바닐라 Rotations 생성자: 무한·NaN 은 0, 나머지는 % 360. */
    public static float[] rotations(float x, float y, float z) {
        return new float[] {norm(x), norm(y), norm(z)};
    }

    private static float norm(float v) { return !Float.isInfinite(v) && !Float.isNaN(v) ? v % 360.0F : 0.0F; }

    public int disabledSlots() { return disabledSlots; }

    public void setDisabledSlots(int bits) { disabledSlots = bits; }

    // Paper ArmorStand.canMove·canTick(처음 값은 furnace.yml entity-ticking.armor-stands, 기본 참)·canTickSetByAPI·noTickEquipmentDirty
    public boolean canMove = true;
    public boolean canTick = true, canTickSetByApi, noTickEquipmentDirty;

    public boolean canTick() { return canTick; }

    public void setCanTickByApi(boolean v) {
        canTick = v;
        canTickSetByApi = true;
    }

    /** Paper ArmorStand.move: canMove 가 거짓이면 움직이지 않는다. */
    @Override
    protected void moveBody(int mover, double dx, double dy, double dz) {
        if (canMove) super.moveBody(mover, dx, dy, dz);
    }

    @Override public boolean isPickable() { return !isMarker(); }

    /** ArmorStand.canBeSeenByAnyone: 투명하지 않고 마커가 아니다(살아 있는지는 보지 않는다). */
    @Override public boolean canBeSeenByAnyone() { return !isInvisible() && !isMarker(); }

    // ------------------------------------------------------------------ 틱

    @Override
    public void tick() {
        if (!canTick) {   // Paper: 틱을 건너뛰고 바뀐 장비만 알린다(자세는 동기 데이터라 따로 할 일 없음)
            if (noTickEquipmentDirty) {
                noTickEquipmentDirty = false;
                detectEquipmentUpdates();
            }
            return;
        }
        super.tick();
    }

    /** ArmorStand.tickHeadTurn: 몸통은 늘 바라보는 방향이다. */
    @Override
    protected void tickHeadTurn(float targetBody) {
        yBodyRotO = yRotO;
        yBodyRot = yRot();
    }

    @Override
    protected void travel(float inX, float inY, float inZ) {
        if (hasPhysics()) super.travel(inX, inY, inZ);
    }

    @Override
    public void setYBodyRot(float v) {
        yBodyRotO = yRotO = v;
        yHeadRotO = yHeadRot = v;
    }

    @Override
    public void setYHeadRot(float v) { setYBodyRot(v); }

    // ------------------------------------------------------------------ 우클릭

    /** ArmorStand.interactAt: hitY 는 거치대 발 기준 높이. 칸을 바꿔 끼웠으면 true(안 되면 클라이언트가 이어서 일반 우클릭을 보낸다). */
    public boolean interactAt(Player p, double hitY, int hand) {
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack held = inv.get(ws);
        if (isMarker() || held.itemId() == ItemContext.id("minecraft:item", "minecraft:name_tag")) return false;
        if (p.gameMode() == org.domi.furnace.server.world.GameMode.SPECTATOR) return true;
        EquipmentSlot target = Mob.equipmentSlotFor(held);
        if (held.isEmpty()) {
            EquipmentSlot byHeight = slotAt(hitY);
            // 손이 비었으면 높이로 고른 칸을 시도하고, 막혔으면 빈 손 기본 칸(주 손)을 쓴다
            EquipmentSlot chosen = isDisabled(byHeight) ? target : byHeight;
            return hasItemInSlot(chosen) && swapSlot(p, chosen, held, ws, hand);
        }
        if (isDisabled(target)) return false;
        if (target.type() == EquipmentSlot.Type.HAND && !showArms()) return false;
        return swapSlot(p, target, held, ws, hand);
    }

    private boolean hasItemInSlot(EquipmentSlot slot) { return !getItemBySlot(slot).isEmpty(); }

    private EquipmentSlot slotAt(double hitY) {
        EquipmentSlot r = EquipmentSlot.MAINHAND;
        boolean small = isSmall();
        double d = small ? hitY * 2.0 : hitY;
        if (d >= 0.1 && d < 0.1 + (small ? 0.8 : 0.45) && hasItemInSlot(EquipmentSlot.FEET)) r = EquipmentSlot.FEET;
        else if (d >= 0.9 + (small ? 0.3 : 0.0) && d < 0.9 + (small ? 1.0 : 0.7) && hasItemInSlot(EquipmentSlot.CHEST)) r = EquipmentSlot.CHEST;
        else if (d >= 0.4 && d < 0.4 + (small ? 1.0 : 0.8) && hasItemInSlot(EquipmentSlot.LEGS)) r = EquipmentSlot.LEGS;
        else if (d >= 1.6 && hasItemInSlot(EquipmentSlot.HEAD)) r = EquipmentSlot.HEAD;
        else if (!hasItemInSlot(EquipmentSlot.MAINHAND) && hasItemInSlot(EquipmentSlot.OFFHAND)) r = EquipmentSlot.OFFHAND;
        return r;
    }

    public boolean isSlotDisabled(EquipmentSlot slot) { return isDisabled(slot); }

    private boolean isDisabled(EquipmentSlot slot) {
        return (disabledSlots & 1 << slotBit(slot)) != 0 || slot.type() == EquipmentSlot.Type.HAND && !showArms();
    }

    /** EquipmentSlot.getFilterBit 의 아래 8비트: 바닐라 번호(주 손 0, 보조 손 5, 발 1, 다리 2, 가슴 3, 머리 4). */
    private static int slotBit(EquipmentSlot s) {
        return switch (s) {
            case MAINHAND -> 0;
            case FEET -> 1;
            case LEGS -> 2;
            case CHEST -> 3;
            case HEAD -> 4;
            case OFFHAND -> 5;
        };
    }

    private boolean swapSlot(Player p, EquipmentSlot slot, ItemStack held, int windowSlot, int hand) {
        ItemStack cur = getItemBySlot(slot);
        if (!cur.isEmpty() && (disabledSlots & 1 << slotBit(slot) + 8) != 0) return false;
        if (cur.isEmpty() && (disabledSlots & 1 << slotBit(slot) + 16) != 0) return false;
        if (level != null && !level.gameEvents().armorStandManipulate(p, this, held, cur, slot, hand)) {
            org.domi.furnace.server.plugin.ClientResync.hand(p, hand);
            return true;
        }
        var inv = p.inventory();
        if (p.vitals().isCreative() && cur.isEmpty() && !held.isEmpty()) {
            setItemSlot(slot, held.withCount(1));
            return true;
        }
        if (held.isEmpty() || held.count() <= 1) {
            setItemSlot(slot, held);
            inv.set(windowSlot, cur);
            return true;
        }
        if (!cur.isEmpty()) return false;
        setItemSlot(slot, held.withCount(1));
        inv.update(windowSlot, held, held.withCount(held.count() - 1));
        return true;
    }

    // ------------------------------------------------------------------ 피해

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isRemoved()) return false;
        if (source.bypassesInvulnerability()) {
            if (nonLivingDamageCancelled(source, amount, attacker, true, false)) return false;   // Paper 피해 이벤트(BASE 하나)
            kill(source, attacker);
            return false;
        }
        if (isInvulnerableTo(source) || isMarker()) return false;
        // Paper: 보이지 않는 거치대는 처음부터 취소된 이벤트로 부른다 — 플러그인이 취소를 풀면 부서진다(아무도 안 풀면 바닐라처럼 무시)
        if (nonLivingDamageCancelled(source, amount, attacker, true, isInvisible())) return false;
        if (source.explosion()) {
            if (brokenByAnything(source, attacker, null)) finishKill();
            return false;
        }
        if (DamageType.keyHasTag(source.type(), "ignites_armor_stands")) {
            if (isOnFire()) causeDamage(source, 0.15F, attacker);
            else igniteForSeconds(5.0F);
            return false;
        }
        if (DamageType.keyHasTag(source.type(), "burns_armor_stands") && health() > 0.5F) {
            causeDamage(source, 4.0F, attacker);
            return false;
        }
        Entity direct = directCause();
        boolean arrow = direct instanceof AbstractArrow;
        boolean piercing = arrow && ((AbstractArrow) direct).getPierceLevel() > 0;
        if (!arrow && !"player".equals(org.domi.furnace.server.entity.damage.DamageType.byKey(source.type()).msgId())) return false;
        // 바닐라·Paper 는 source.getEntity()(원인 엔티티 — 창조 모드 플레이어가 쏜 화살도 창조 모드 파괴)로 본다
        if (attacker instanceof Player pl && !pl.vitals().mayBuild()) return false;
        if (attacker instanceof Player pl && pl.vitals().isCreative()) {
            playBrokenSound();
            showBreakingParticles();
            kill(source, attacker);
            return piercing;
        }
        long now = level.gameTime();
        if (now - lastHit > 5L && !arrow) {
            broadcastEntityEvent((byte) 32);
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE, attacker);   // ciw:301 source.getEntity()
            lastHit = now;
        } else {
            boolean broken = brokenByPlayer(source, attacker);
            showBreakingParticles();
            if (broken) finishKill();
        }
        return true;
    }

    private void causeDamage(Damage source, float amount, Targetable attacker) {
        float h = health() - amount;
        if (h <= 0.5F) {
            if (brokenByAnything(source, attacker, null)) finishKill();
        } else {
            setHealth(h);
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE, attacker);   // ciw:41 source.getEntity()
        }
    }

    private boolean brokenByPlayer(Damage source, Targetable attacker) {
        return brokenByAnything(source, attacker, namedItem("minecraft:armor_stand"));
    }

    /**
     * brokenByAnything: 부서지는 소리 → 든 것·입은 것(과 self = 거치대 아이템)을 드롭으로 모아 EntityDeathEvent → 떨군다. 막히면 false(거치대는 남는다).
     * Paper 는 이벤트 앞에 칸을 비워 막히면 든 것이 사라지지만, 여기서는 막히면 그대로 들고 있는다.
     */
    private boolean brokenByAnything(Damage source, Targetable attacker, ItemStack self) {
        playBrokenSound();
        java.util.List<ItemStack> drops = new java.util.ArrayList<>();
        if (self != null) drops.add(self);
        for (ItemStack s : handItems) if (!s.isEmpty()) drops.add(s);
        for (ItemStack s : armorItems) if (!s.isEmpty()) drops.add(s);
        var mine = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<ItemStack, Boolean>());
        mine.addAll(drops);
        var out = killEvent(source, attacker, drops, false);
        if (out.cancelled()) return false;
        java.util.Arrays.fill(handItems, ItemStack.EMPTY);
        java.util.Arrays.fill(armorItems, ItemStack.EMPTY);
        Pos at = blockPosition(), above = at.above();
        for (ItemStack s : out.drops()) {
            if (mine.contains(s)) {
                level.popResource(s == self ? at : above, s);
            } else {   // 처리기가 바꾸거나 넣은 것: CraftWorld.dropItem(몸 위치)
                ItemEntity ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), s);
                ie.setDefaultPickUpDelay();
                level.addFreshEntity(ie);
            }
        }
        if (out.droppedExp() > 0) ExperienceOrb.award(level, x(), y(), z(), out.droppedExp(), ExperienceOrb.ENTITY_DEATH, ExperienceOrb.uuidOf(attacker), uuid());
        return true;
    }

    /** showBreakingParticles: 참나무 널빤지 블록 입자 10개(몸 높이 2/3 지점, 퍼짐 너비/4·높이/4). */
    private void showBreakingParticles() {
        level.sendParticles(new org.domi.furnace.server.net.protocol.play.ParticleOptions.Block("minecraft:block",
                org.domi.furnace.server.block.B.defaultState("oak_planks")), x(), y() + bbHeight() * 0.6666666666666666, z(), 10,
                bbWidth() / 4.0F, bbHeight() / 4.0F, bbWidth() / 4.0F, 0.05);
    }

    @Override protected String getHurtSound(Damage source) { return "entity.armor_stand.hit"; }

    /** 부서질 때 Paper 는 부서지는 소리와 별개로 사망 이벤트의 소리로 한 번 더 낸다. */
    @Override protected String getDeathSound() { return "entity.armor_stand.break"; }

    private void playBrokenSound() { level.playSound(null, x(), y(), z(), "minecraft:entity.armor_stand.break", soundSource(), 1.0F, 1.0F); }

    @Override
    public void kill() { kill(Damage.GENERIC_KILL, null); }

    /** CraftBukkit ArmorStand.kill(source): 드롭 없는 EntityDeathEvent 를 묻고 막히지 않으면 사라진다(든 것은 떨구지 않는다). */
    private void kill(Damage source, Targetable attacker) {
        if (!killEvent(source, attacker, java.util.List.of(), false).cancelled()) finishKill();
    }

    private void finishKill() {
        remove(RemovalReason.KILLED, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DIE);
    }

    // ------------------------------------------------------------------ 저장

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        NbtList armor = new NbtList(NbtIo.TAG_COMPOUND), hands = new NbtList(NbtIo.TAG_COMPOUND);
        for (ItemStack s : armorItems) armor.add(ItemStackNbt.write(s));
        for (ItemStack s : handItems) hands.add(ItemStackNbt.write(s));
        tag.putList("ArmorItems", armor);
        tag.putList("HandItems", hands);
        tag.putBoolean("Invisible", isInvisible());
        tag.putBoolean("Small", isSmall());
        tag.putBoolean("ShowArms", showArms());
        tag.putInt("DisabledSlots", disabledSlots);
        tag.putBoolean("NoBasePlate", noBasePlate());
        if (isMarker()) tag.putBoolean("Marker", true);
        NbtCompound pose = new NbtCompound();
        for (int i = 0; i < 6; i++) {
            float[] v = pose(i);
            if (!java.util.Arrays.equals(v, POSE_DEFAULTS[i])) {
                NbtList l = new NbtList(NbtIo.TAG_FLOAT);
                for (float f : v) l.add(f);
                pose.putList(POSE_NAMES[i], l);
            }
        }
        tag.putCompound("Pose", pose);
        if (canTickSetByApi) tag.putBoolean("Paper.CanTickOverride", canTick);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("ArmorItems") instanceof NbtList l) {
            for (int i = 0; i < armorItems.length; i++) armorItems[i] = i < l.size() && l.get(i) instanceof NbtCompound c ? ItemStackNbt.read(c) : ItemStack.EMPTY;
        }
        if (tag.tags().get("HandItems") instanceof NbtList l) {
            for (int i = 0; i < handItems.length; i++) handItems[i] = i < l.size() && l.get(i) instanceof NbtCompound c ? ItemStackNbt.read(c) : ItemStack.EMPTY;
        }
        setInvisible(tag.getBoolean("Invisible"));
        setSmall(tag.getBoolean("Small"));
        setShowArms(tag.getBoolean("ShowArms"));
        disabledSlots = tag.getIntOr0("DisabledSlots");
        if (tag.tags().containsKey("Paper.CanTickOverride")) {
            canTick = tag.getBoolean("Paper.CanTickOverride");
            canTickSetByApi = true;
        }
        setNoBasePlate(tag.getBoolean("NoBasePlate"));
        setMarker(tag.getBoolean("Marker"));
        // readPose: 없는 자세·빈 목록·실수(float) 목록이 아닌 것은 기본 자세, 목록이 짧으면 모자란 칸은 0
        NbtCompound pose = tag.tags().get("Pose") instanceof NbtCompound c ? c : new NbtCompound();
        for (int i = 0; i < 6; i++) {
            setPose(i, pose.tags().get(POSE_NAMES[i]) instanceof NbtList l && l.size() > 0 && l.elementType() == NbtIo.TAG_FLOAT
                    ? rotations(floatAt(l, 0), floatAt(l, 1), floatAt(l, 2)) : POSE_DEFAULTS[i].clone());
        }
    }

    private static float floatAt(NbtList l, int i) { return i < l.size() && l.get(i) instanceof Float f ? f : 0.0F; }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return d.height() * (isBaby() ? 0.5F : 0.9F); }

    @Override
    public double getMyRidingOffset() { return isMarker() ? 0.0 : 0.1F; }
}

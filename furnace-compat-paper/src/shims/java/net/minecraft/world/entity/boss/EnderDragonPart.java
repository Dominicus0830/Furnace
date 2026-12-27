package net.minecraft.world.entity.boss;

/**
 * 엔더 드래곤 부위 shim 조각(2026-12-20). {@code EnderDragon#getSubEntities} 가 서버 부위 하나에 묶어 만든다 — 위치·상자·번호는 부위 핸들
 * ({@link org.domi.furnace.compat.paper.DragonPartHandle}, 본체 상태에서 읽는다), 이름·크기는 바닐라 EnderDragon 생성자의 부위 표.
 * 나머지 멤버(hurt·is·isPickable 등)는 전체 껍데기의 Paper 몸통이다.
 */
class EnderDragonPart {

    /** 바닐라 EnderDragon 생성자의 부위 순서(subEntities): 머리·목·몸통·꼬리 셋·날개 둘 — 이름과 너비·높이. */
    private static final String[] FURNACE_NAMES = {"head", "neck", "body", "tail", "tail", "tail", "wing", "wing"};
    private static final float[][] FURNACE_SIZES = {{1.0F, 1.0F}, {3.0F, 3.0F}, {5.0F, 3.0F}, {2.0F, 2.0F}, {2.0F, 2.0F}, {2.0F, 2.0F}, {4.0F, 2.0F}, {4.0F, 2.0F}};

    @org.domi.furnace.compat.nms.NmsLinkedField
    public final String name;
    @org.domi.furnace.compat.nms.NmsLinkedField
    public final net.minecraft.world.entity.boss.enderdragon.EnderDragon parentMob;
    @org.domi.furnace.compat.nms.NmsLinkedField
    private final net.minecraft.world.entity.EntityDimensions size;

    /** 생성기 전용: 재료는 그 부위의 Bukkit 객체(CraftEnderDragonPart). */
    protected EnderDragonPart(org.domi.furnace.compat.nms.ShimCtor tag) {
        super(tag);
        var craft = (org.bukkit.craftbukkit.entity.CraftEnderDragonPart) tag.payload();
        var handle = (org.domi.furnace.compat.paper.DragonPartHandle) craft.furnaceHandle();
        int i = handle.index();
        this.parentMob = (net.minecraft.world.entity.boss.enderdragon.EnderDragon) ((org.bukkit.craftbukkit.entity.CraftEntity) craft.getParent()).getHandle();
        this.name = FURNACE_NAMES[i];
        this.size = net.minecraft.world.entity.EntityDimensions.scalable(FURNACE_SIZES[i][0], FURNACE_SIZES[i][1]);
    }

    /** 바닐라 생성자(플러그인이 만든 드래곤의 부위): 본체와 같은 종류·레벨의 월드 밖 엔티티. 서버에 넣을 수 없는 것은 Paper 와 같다(저장도 안 된다). */
    public EnderDragonPart(net.minecraft.world.entity.boss.enderdragon.EnderDragon owner, String name, float width, float height) {
        super(owner.getType(), owner.level());
        this.size = net.minecraft.world.entity.EntityDimensions.scalable(width, height);
        this.parentMob = owner;
        this.name = name;
        org.domi.furnace.compat.nms.NmsMenuCalls.call(this, "refreshDimensions");
    }

    // Paper 몸통과 같은 일(부위 필드를 읽는 몸통은 감싸는 손 shim 이라 합쳐지지 않는다)

    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) { return size; }

    /** 부위는 자기 자신이자 본체다. */
    public boolean is(net.minecraft.world.entity.Entity entity) { return this == entity || parentMob == entity; }
}

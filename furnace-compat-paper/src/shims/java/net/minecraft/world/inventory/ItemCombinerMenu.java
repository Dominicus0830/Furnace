package net.minecraft.world.inventory;

/**
 * 입력 칸 + 결과 칸 창의 상위(모루·대장장이 작업대). 두 가지 객체가 있다(docs/roadmap/plugin-menus-2026-12-19.md).
 * <ul>
 *   <li><b>서버가 연 창의 보기</b>(생성기 전용 생성자) — 칸은 서버 창을 비추고, 창 동작은 서버 창의 것(이식 줄).</li>
 *   <li><b>플러그인이 만든 창</b>(Paper 생성자 — AnvilGUI 꼴) — 만들 때 그 플레이어 연결의 서버 창(짝)을 함께 만든다. 칸·데이터·동기화는 그 서버 창이고,
 *       서버 창이 부르는 재정의 가능한 멤버는 플러그인 재정의(갈고리)에 닿는다. 이 클래스의 몸통은 서버 몸통(super)으로 간다 — 갈고리를 다시 타지 않는다.</li>
 * </ul>
 * {@code resultSlots} 는 그 창의 결과 칸을 읽고 쓰는 ResultContainer 다(칸 객체의 {@code container} 와는 다른 객체지만 같은 칸이다).
 * 서버가 연 창의 보기는 {@code access} 를 모른다(null).
 * 재정의 멤버(createResult·slotsChanged·removed 등)는 이 클래스가 아니라 {@link AnvilMenu} 조각에 둔다 — 여기 두면 전체 껍데기 생성기가 하위 클래스
 * {@code SmithingMenu} 에 Paper 재정의(이식 줄)를 넣지 않는다("상위가 이미 가짐").
 */
class ItemCombinerMenu {

    protected final ContainerLevelAccess access;
    protected final net.minecraft.world.entity.player.Player player;
    @org.domi.furnace.compat.nms.NmsLinkedField
    protected final net.minecraft.world.Container inputSlots;

    @org.domi.furnace.compat.nms.NmsLinkedField
    protected final ResultContainer resultSlots;

    /** 바닐라: 입력이 비었으면 0, 아니면 첫 입력 칸 — 두 창(모루·대장장이) 모두 첫 입력 칸이 0 이다. */
    public int getSlotToQuickMoveTo(net.minecraft.world.item.ItemStack stack) { return 0; }

    /** Paper createContainer(비공개, 생성자 안에서만 부른다): 바뀌면 slotsChanged 를 부르는 새 컨테이너. */
    private net.minecraft.world.SimpleContainer createContainer(int size) { return new org.domi.furnace.compat.nms.NmsCombinerContainer(this, size); }

    /** 생성기 전용: 서버가 연 창의 보기(바닐라 종류 클래스 AnvilMenu·SmithingMenu 의 객체). */
    protected ItemCombinerMenu(org.domi.furnace.compat.nms.ShimCtor tag) {
        super(tag);
        this.access = null;
        this.player = tag.payload() instanceof org.domi.furnace.compat.nms.NmsMenus.Mirror m ? m.inventory().player : null;
        this.inputSlots = slots.isEmpty() ? null : slots.get(0).container;
        this.resultSlots = org.domi.furnace.compat.nms.NmsResultSlots.of(slots);
    }

    /** Paper 생성자(플러그인이 만든 창): 그 인벤토리 주인의 서버 창을 짝으로 만든다(모루만 — 그 밖은 UnsupportedNmsCall). */
    public ItemCombinerMenu(MenuType<?> type, int containerId, net.minecraft.world.entity.player.Inventory playerInventory, ContainerLevelAccess context) {
        this(org.domi.furnace.compat.nms.NmsPluginMenus.pair(type, containerId, playerInventory, context), playerInventory, context);
    }

    private ItemCombinerMenu(org.domi.furnace.compat.nms.NmsPluginMenus.Pairing pairing, net.minecraft.world.entity.player.Inventory playerInventory,
                             ContainerLevelAccess context) {
        super(pairing.tag());
        this.access = context;
        this.player = playerInventory.player;
        this.inputSlots = slots.get(0).container;
        this.resultSlots = org.domi.furnace.compat.nms.NmsResultSlots.of(slots);
        this.furnaceToken = pairing.bind(this);
    }

    /** 짝의 서버 창 객체(강한 참조 — 서버 등록부는 약하게 쥔다). 서버가 연 창의 보기는 null. */
    private Object furnaceToken;

    /** 호환 모듈 전용 — 짝의 서버 창 객체(Bukkit 창 같음 판정). */
    public final Object furnaceToken() { return furnaceToken; }

    /** 갈고리·clearContainer 의 컨테이너 번호 → 이 창의 컨테이너 거울(입력 칸·결과 칸, 그 밖은 플레이어 인벤토리). */
    public final net.minecraft.world.Container furnaceContainer(int no) {
        return switch (no) {
            case org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_INPUT -> inputSlots;
            case org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_RESULT -> getSlot(furnaceResultSlot()).container;
            default -> getSlot(slots.size() - 1).container;
        };
    }

    final int furnaceResultSlot() { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.ItemCombinerMenu$getResultSlot(this); }

    final int furnaceContainerNo(net.minecraft.world.Container c) {
        if (c == inputSlots) return org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_INPUT;
        if (c == getSlot(furnaceResultSlot()).container) return org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_RESULT;
        return org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_OTHER;
    }
}

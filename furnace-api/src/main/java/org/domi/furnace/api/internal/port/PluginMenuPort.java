// 플러그인이 NMS 로 만든 창을 서버 창에 붙이는 손 다리(docs/roadmap/plugin-menus-2026-12-19.md). 호환 계층이 PortBridges 로 서버 구현을 얻는다.
package org.domi.furnace.api.internal.port;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.World;

/**
 * 플러그인 창 다리. 창은 (그 창 주인 플레이어, 번호)로 찾는다 — 번호는 서버가 연 창의 번호이거나 {@link #newAnvil} 이 준 음수 열쇠(짝, 붙이기 전·닫힌 뒤에도
 * 찾는다). 모든 멤버는 이식 줄의 창 검사(PortGuards.onMenu — 블록 매인 창은 그 칸 region, 아니면 지금 스레드의 메뉴 잠금)를 거친다. 거절은 {@link PortRefused}.
 * <p>{@code super*} 멤버는 서버 몸통이다 — 플러그인 재정의(갈고리)를 다시 타지 않는다(플러그인의 {@code super.x()}·재정의 없는 호출). 그 몸통 안의 다른
 * 가상 호출은 갈고리를 탄다(바닐라와 같다). {@code who} 는 플러그인이 넘긴 플레이어 — 지금은 그 창 주인만 받는다.
 */
public interface PluginMenuPort {

    /** {@link #anvilInt} 필드: 비용 칸(DataSlot cost). */
    int ANVIL_COST = 0;
    /** {@link #anvilInt} 필드: repairItemCountCost. */
    int ANVIL_REPAIR_ITEM_COUNT_COST = 1;
    /** {@link #anvilInt} 필드: Paper maximumRepairCost. */
    int ANVIL_MAXIMUM_REPAIR_COST = 2;
    /** {@link #anvilInt} 필드: Paper bypassEnchantmentLevelRestriction(0·1). */
    int ANVIL_BYPASS_LEVEL_RESTRICTION = 3;

    /** 재정의 비트(플러그인 하위 클래스가 선언한 멤버) — 켜진 멤버만 서버가 갈고리로 부른다. */
    int H_CREATE_RESULT = 1, H_SLOTS_CHANGED = 1 << 1, H_REMOVED = 1 << 2, H_CLEAR_CONTAINER = 1 << 3, H_STILL_VALID = 1 << 4,
            H_MAY_PICKUP = 1 << 5, H_ON_TAKE = 1 << 6, H_QUICK_MOVE_STACK = 1 << 7, H_SET_ITEM_NAME = 1 << 8, H_CLICKED = 1 << 9,
            H_IS_VALID_BLOCK = 1 << 10, H_BROADCAST_CHANGES = 1 << 11, H_CAN_TAKE_FOR_PICK_ALL = 1 << 12, H_CAN_DRAG_TO = 1 << 13,
            H_CLICK_MENU_BUTTON = 1 << 14;

    /** 갈고리·{@code clearContainer} 의 컨테이너 번호: 입력 칸. */
    int CONTAINER_INPUT = 0;
    /** 결과 칸. */
    int CONTAINER_RESULT = 1;
    /** 그 밖(플레이어 인벤토리 등). */
    int CONTAINER_OTHER = -1;

    /**
     * 만든 짝. key: 이 짝을 찾는 음수 번호. token: 서버 창 객체 — 호출한 쪽이 강하게 쥐어야 한다(서버 등록부는 약한 참조).
     */
    record Paired(int key, Object token) {}

    /**
     * 플러그인 모루(NMS {@code new AnvilMenu(id, inventory, access)}): 그 플레이어 연결의 서버 모루를 만든다(아직 열지 않음).
     * world·pos 는 접근 자리(없으면 null).
     */
    Paired newAnvil(Player player, int containerId, World world, int[] pos, Hooks hooks);

    /** 서버 창이 플러그인 재정의를 부르는 길. 서버가 그 창의 메뉴 잠금을 쥔 스레드(블록 매인 창은 그 칸 region)에서 부른다. */
    interface Hooks {
        /** 재정의 비트(H_*) — 플러그인 객체가 다 만들어지기 전(생성자 안)에는 0(서버 몸통). 서버가 갈고리 자리마다 본다. */
        int overrides();

        void createResult();

        void slotsChanged(int container);

        void removed(Player who);

        void clearContainer(Player who, int container);

        boolean stillValid(Player who);

        boolean mayPickup(Player who, boolean hasStack);

        void onTake(Player who, ItemStack stack);

        ItemStack quickMoveStack(Player who, int slot);

        boolean setItemName(String name);

        /** clickType: 바닐라 ClickType 상수 이름. */
        void clicked(int slot, int button, String clickType, Player who);

        /** 블록 매인 창에서 그 칸의 블록 상태 번호. */
        boolean isValidBlock(int stateId);

        void broadcastChanges();

        boolean canTakeItemForPickAll(ItemStack stack, int slot);

        boolean canDragTo(int slot);
    }

    void superCreateResult(Player owner, int id);

    void superSlotsChanged(Player owner, int id, int container);

    void superRemoved(Player owner, int id, Player who);

    void superClearContainer(Player owner, int id, Player who, int container);

    boolean superStillValid(Player owner, int id, Player who);

    boolean superMayPickup(Player owner, int id, Player who, boolean hasStack);

    void superOnTake(Player owner, int id, Player who, ItemStack stack);

    ItemStack superQuickMoveStack(Player owner, int id, Player who, int slot);

    boolean superSetItemName(Player owner, int id, String name);

    void superClicked(Player owner, int id, int slot, int button, String clickType, Player who);

    /** 블록 매인 창이면 그 칸 블록이 모루인가, 아니면 stateId 가 모루인가. */
    boolean superIsValidBlock(Player owner, int id, int stateId);

    void superBroadcastChanges(Player owner, int id);

    boolean superCanTakeItemForPickAll(Player owner, int id, ItemStack stack, int slot);

    boolean superCanDragTo(Player owner, int id, int slot);

    /** 모루 정수 필드({@link #ANVIL_COST} …). 모루가 아니면 PortRefused. */
    int anvilInt(Player owner, int id, int field);

    void setAnvilInt(Player owner, int id, int field, int value);

    String anvilItemName(Player owner, int id);

    void setAnvilItemName(Player owner, int id, String name);

    /** CraftBukkit {@code checkReachable}. */
    boolean checkReachable(Player owner, int id);

    void setCheckReachable(Player owner, int id, boolean value);

    /** NMS {@code player.containerMenu = 그 창}: 서버 열린 창을 그 창으로(닫기·이벤트·패킷 없음 — Paper 도 필드 대입뿐). 짝이면 이때 블록 매임을 정한다. */
    void attach(Player owner, int id);

    /** NMS {@code player.inventoryMenu} 를 열린 창으로(containerMenu = inventoryMenu). */
    void attachInventoryMenu(Player owner);

    /** Paper {@code ServerPlayer#initMenu}: 그 창에 이 연결의 슬롯 리스너·동기화기(첫 container_set_content). */
    void initMenu(Player owner, int id);

    /** 서버 창 객체가 짝이면 그 열쇠, 아니면 0. */
    /**
     * 서버가 연 창의 안쪽 값·동작. what: {@code loomPatterns}(무늬 이름 목록) · {@code loomPatternsFor}(a=무늬 아이템) · {@code loomResult}(a=무늬 이름)
     * · {@code enchantments}(a=아이템, b={칸, 비용} → {@code {이름, 단계}} 목록) · {@code updateListener}(a=Runnable)
     * · {@code receiveRemote}(a={@code Optional<PacketStruct>} 해시 아이템, b=칸 번호, -1 이면 커서).
     */
    Object menuInner(Player owner, int id, String what, Object a, Object b);

    int keyOf(Object token);

    /** 플러그인의 {@code ContainerListener}(menuInner {@code addListener}·{@code removeListener}). equals 는 플러그인 객체의 것이다. */
    interface ListenerHook {
        void slotChanged(int slot, ItemStack before, ItemStack after);

        void dataChanged(int id, int value);
    }

    /** 플러그인의 {@code ContainerSynchronizer}(menuInner {@code setSynchronizer}). */
    interface SyncHook {
        void initial(ItemStack[] items, ItemStack carried, int[] data);

        void slot(int slot, ItemStack stack);

        void carried(ItemStack stack);

        void data(int id, int value);
    }

    // ------------------------------------------------------------------ 플러그인이 직접 만든 창(2단계)

    /**
     * 플러그인이 {@code AbstractContainerMenu} 를 직접 상속해 만든 창을 그 플레이어의 서버 창(짝)으로 만든다({@code containerMenu} 쓰기 때). 칸·컨테이너는
     * 호환 객체(플러그인 Slot·Container)가 진실이고, 서버는 바닐라 클릭·빠른 이동 루프·동기화를 그 칸에 묻으며 돌린다. 커서·상태 번호는 서버 창의 것.
     * slotContainers[i] = 칸 i 의 컨테이너 번호(같은 객체면 같은 번호), slotIndexes[i] = 그 컨테이너 안 번호, containerSizes[n] = 컨테이너 n 의 칸 수.
     * menuType 은 minecraft:menu 레지스트리 이름(없으면 null — 종류 없는 창).
     */
    Paired newDriven(Player player, int containerId, String menuType, int[] slotContainers, int[] slotIndexes, int[] containerSizes, DrivenHooks hooks);

    /** 서버 창의 상태 번호(getStateId). */
    int stateId(Player owner, int id);

    /**
     * 플러그인 창의 갈고리: 창 멤버는 {@link #H_CLICKED} 등 재정의 비트가 켜졌을 때만(같은 멤버를 다시 부르면 — 플러그인의 {@code super.x()} — 서버 몸통),
     * {@code stillValid}·{@code quickMoveStack} 은 바닐라에서 추상이라 늘. 칸·컨테이너 멤버는 늘 플러그인 객체의 가상 호출(재정의가 없으면 바닐라 몸통).
     * 칸 번호는 창 안 번호, 컨테이너 번호는 {@link #newDriven} 의 번호. 스택 null 은 칸이 없음({@code tryRemove} 의 빈 Optional).
     */
    interface DrivenHooks {
        int overrides();

        boolean stillValid(Player who);

        ItemStack quickMoveStack(Player who, int slot);

        void clicked(int slot, int button, String clickType, Player who);

        void removed(Player who);

        void slotsChanged(int container);

        boolean clickMenuButton(Player who, int id);

        boolean canTakeItemForPickAll(ItemStack stack, int slot);

        boolean canDragTo(int slot);

        void broadcastChanges();

        ItemStack slotItem(int slot);

        void slotSet(int slot, ItemStack stack);

        void slotSetByPlayer(int slot, ItemStack stack, ItemStack old);

        /** 바닐라의 제자리 개수 바꾸기(그 칸 스택 객체의 setCount — 서버 스택은 불변이라 따로). */
        void slotSetCount(int slot, int count);

        void slotSetChanged(int slot);

        ItemStack slotRemove(int slot, int amount);

        boolean slotMayPlace(int slot, ItemStack stack);

        boolean slotMayPickup(int slot, Player who);

        boolean slotAllowModification(int slot, Player who);

        boolean slotIsActive(int slot);

        int slotMaxStackSize(int slot);

        int slotMaxStackSize(int slot, ItemStack stack);

        void slotOnTake(int slot, Player who, ItemStack stack);

        ItemStack slotTryRemove(int slot, int amount, int max, Player who);

        ItemStack slotSafeTake(int slot, int amount, int max, Player who);

        ItemStack slotSafeInsert(int slot, ItemStack stack, int amount);

        void slotOnQuickCraft(int slot, ItemStack picked, ItemStack original);

        void slotOnSwapCraft(int slot, int count);

        ItemStack containerItem(int container, int index);

        void containerSet(int container, int index, ItemStack stack);

        ItemStack containerRemove(int container, int index, int amount);

        ItemStack containerRemoveNoUpdate(int container, int index);

        void containerChanged(int container);

        int containerMaxStackSize(int container);

        boolean containerStillValid(int container, Player who);

        /**
         * 플러그인 창의 데이터 칸 수(2026-12-21) — Paper 생성자의 {@code addDataSlot(s)}(화로 진행도·마법 부여 비용 등). 서버 창이 만들 때 한 번 묻고, 칸마다
         * 바닐라처럼 매 틱 값을 물어 바뀌면 클라이언트에 보낸다. 창을 연 뒤에 더한 칸은 없다(호환 쪽이 막는다).
         */
        default int dataSlotCount() { return 0; }

        /** 데이터 칸 i 의 지금 값(플러그인 DataSlot.get). */
        default int dataGet(int i) { throw new IndexOutOfBoundsException(i); }

        /** 데이터 칸 i 에 값을 쓴다(플러그인 DataSlot.set — 바닐라 setData·클라이언트가 보낸 값). */
        default void dataSet(int i, int value) { throw new IndexOutOfBoundsException(i); }
    }
}

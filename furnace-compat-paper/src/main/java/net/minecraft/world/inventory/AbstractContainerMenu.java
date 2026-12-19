package net.minecraft.world.inventory;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 창(Mojang 이름 shim). 두 가지 객체가 있다.
 * <ul>
 *   <li><b>서버가 연 창의 보기</b> — {@code ServerPlayer.containerMenu}·{@code inventoryMenu} 가 가리킨다. 번호·종류·칸 수는 서버 창과 같고, 칸은 서버 창의 칸을 비춘다:
 *       플레이어 인벤토리 칸은 지금 값(고치면 그 칸에 되쓴다), 창이 가진 컨테이너 칸(상자·제작 결과 …)은 클라이언트에 마지막으로 알린 값의 사본이며 고치면
 *       {@code UnsupportedNmsCall}(그 컨테이너를 쥔 스레드만 바꿀 수 있다 — Bukkit {@code InventoryView} 로 바꾼다). 이 객체에 칸 클릭·시동 같은 서버 창의 동작은 없다.</li>
 *   <li><b>플러그인이 만든 창</b> — 하위 클래스가 {@code addSlot} 으로 칸을 채운다. 서버의 창이 아니므로 {@code player.containerMenu} 에 넣어도 서버는 모른다.</li>
 * </ul>
 */
@org.domi.furnace.compat.nms.NmsInheritable
public abstract class AbstractContainerMenu implements org.domi.furnace.compat.nms.port.PortMenuPeer {

    public static final int SLOT_CLICKED_OUTSIDE = -999;
    public static final int QUICKCRAFT_TYPE_CHARITABLE = 0;
    public static final int QUICKCRAFT_TYPE_GREEDY = 1;
    public static final int QUICKCRAFT_TYPE_CLONE = 2;
    public static final int QUICKCRAFT_HEADER_START = 0;
    public static final int QUICKCRAFT_HEADER_CONTINUE = 1;
    public static final int QUICKCRAFT_HEADER_END = 2;
    public static final int CARRIED_SLOT_SIZE = Integer.MAX_VALUE;

    public final NonNullList<Slot> slots = NonNullList.create();
    public final int containerId;
    private final MenuType<?> menuType;
    private ItemStack carried = ItemStack.EMPTY;
    private int stateId;
    /** 서버가 연 창의 보기면 그 끈(번호 0 인벤토리 창은 하위 클래스가 따로 쥔다), 아니면 null. 플러그인이 NMS 로 만든 모루는 짝(음수 열쇠)의 끈. */
    private final org.domi.furnace.compat.nms.NmsMenus.Mirror mirror;
    /** CraftBukkit {@code checkReachable} 필드 리다이렉트 거울(값은 늘 NmsPluginMenus.checkReachable — 서버 창이 있으면 그 값). */
    public boolean checkReachable;
    /** 서버 창이 없는 플러그인 창의 checkReachable(CraftBukkit 처음 값 참). */
    private boolean furnaceCheckReachable = true;
    /** Paper {@code title}: 한 번만 정한다. */
    private net.minecraft.network.chat.Component title;

    protected AbstractContainerMenu(MenuType<?> menuType, int containerId) {
        this.menuType = menuType;
        this.containerId = containerId;
        this.mirror = null;
    }

    /**
     * 생성기 전용 생성자: 생성 하위 클래스(RecipeBookMenu·ChestMenu 등)가 부른다. 표지에 {@code NmsMenus.Mirror} 가 실려 있으면 서버가 연 창의 보기다 —
     * 번호·종류·칸 수가 서버 창과 같고, 바닐라 종류 클래스(상자 창은 ChestMenu)의 객체라 {@code instanceof} 가 바닐라와 같다.
     */
    protected AbstractContainerMenu(org.domi.furnace.compat.nms.ShimCtor tag) {
        if (tag.payload() instanceof org.domi.furnace.compat.nms.NmsMenus.Mirror m) {
            this.mirror = m;
            this.menuType = MenuType.furnaceOf(m.look().type());
            this.containerId = m.look().containerId();
            for (Slot s : org.domi.furnace.compat.nms.NmsMenus.slots(m.live(), m.inventory(), m.look())) addSlot(s);
        } else {
            this.mirror = null;
            this.menuType = null;
            this.containerId = 0;
        }
    }

    @Override
    public org.domi.furnace.api.entity.Player furnacePortPlayer() { return mirror == null ? null : mirror.live().handle(); }

    @Override
    public int furnacePortContainerId() { return mirror == null ? containerId : mirror.live().containerId(); }

    /** 호환 모듈 전용 — 플러그인이 NMS 로 만든 창의 짝(서버 창이 있고 음수 열쇠로 찾는다)인가. */
    public final boolean furnacePaired() { return mirror != null && mirror.live().containerId() < -1; }

    /** 호환 모듈 전용 — 서버 창이 없는 플러그인 창의 checkReachable(필드 리다이렉트 대상이 쓴다). */
    public final boolean furnaceCheckReachableRaw() { return furnaceCheckReachable; }

    public final void furnaceSetCheckReachableRaw(boolean value) { this.furnaceCheckReachable = value; }

    /** Paper: 창 제목(정하지 않았으면 빈 글). */
    public final net.minecraft.network.chat.Component getTitle() {
        return title == null ? net.minecraft.network.chat.Component.literal("") : title;
    }

    /** Paper: 한 번만 정할 수 있다(두 번째는 IllegalStateException "Title already set"). */
    public final void setTitle(net.minecraft.network.chat.Component title) {
        if (this.title != null) throw new IllegalStateException("Title already set");
        this.title = title;
    }

    protected Slot addSlot(Slot slot) {
        slot.index = slots.size();
        slots.add(slot);
        return slot;
    }

    public MenuType<?> getType() {
        if (menuType == null) throw new UnsupportedOperationException("Unable to construct this menu by type");
        return menuType;
    }

    public Slot getSlot(int index) { return slots.get(index); }

    public NonNullList<ItemStack> getItems() {
        NonNullList<ItemStack> out = NonNullList.create();
        for (Slot s : slots) out.add(s.getItem());
        return out;
    }

    public ItemStack getCarried() {
        // 서버가 연 창: 커서 칸에 묶인 스택(바닐라처럼 고치면 그 칸이 바뀐다 — 이식 줄 live=setCarried)
        return mirror != null ? org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$getCarried(this) : carried;
    }

    public void setCarried(ItemStack stack) {
        if (mirror != null) {   // 서버가 연 창: 서버 창의 커서 칸에 둔다(바닐라처럼 다음 broadcastChanges 가 알림)
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$setCarried(this, java.util.Objects.requireNonNull(stack, "stack"));
            stack.furnaceBindLive((e, n) -> org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$getCarried$replace(this, e, n));   // 바닐라는 넘긴 객체를 그대로 든다
            return;
        }
        this.carried = java.util.Objects.requireNonNull(stack, "stack");
    }

    public int getStateId() { return mirror != null ? mirror.live().look().stateId() : stateId; }

    public int incrementStateId() {
        if (mirror != null) return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$incrementStateId(this);
        stateId = stateId + 1 & 32767;
        return stateId;
    }

    public boolean isValidSlotIndex(int slot) { return slot == -1 || slot == SLOT_CLICKED_OUTSIDE || slot >= 0 && slot < slots.size(); }

    /**
     * CraftBukkit·Paper 가 창에 더한 메서드: 이 창의 Bukkit {@code InventoryView}. 서버가 연 창의 보기는 그 플레이어가 지금 보는 Bukkit 창이다. 플러그인이 만든
     * 창은 {@code UnsupportedNmsCall}(서버의 창이 아니라 Bukkit 창이 없다).
     */
    public org.bukkit.inventory.InventoryView getBukkitView() {
        if (mirror != null) return org.domi.furnace.compat.nms.NmsMenus.bukkitView(mirror.inventory().player, mirror.live());
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#getBukkitView", "a menu object a plugin created is not a window of the server");
    }

    /**
     * CraftBukkit·Paper: 보는 사람 장부를 이 창에서 other 로 옮긴다 — Paper 는 두 창의 Bukkit 보기({@link #getBukkitView})를 만들고 그 위·아래 인벤토리의 NMS
     * 컨테이너에 {@code onClose}·{@code onOpen} 을 부른다. Furnace 에서 서버 창의 보는 사람은 서버가 실제로 창을 열고 닫을 때 정하므로(보기의
     * {@code getViewers} 는 서버 장부를 읽는다) 두 보기를 만든 뒤 따로 옮길 것이 없다. 플러그인이 만든 창은 Bukkit 보기가 없어 {@code UnsupportedNmsCall}.
     */
    public void transferTo(AbstractContainerMenu other, org.bukkit.craftbukkit.entity.CraftHumanEntity player) {
        this.getBukkitView();
        other.getBukkitView();
    }

    /**
     * 바닐라에서는 추상이다. 서버가 연 창을 바닐라 창 클래스(ChestMenu 등)의 객체로 만들 때 그 생성 하위 클래스가 이 메서드를 그대로 물려받을 수 있게
     * (생성기는 손 shim 상위의 추상 메서드를 모른다) 몸통을 둔다 — 서버가 연 창이면 서버 창의 판정(이식 줄, 표지 hand)을 부르고, 플러그인이 만든 창은
     * 바닐라처럼 하위 클래스가 재정의해야 한다(안 했으면 던짐).
     */
    public boolean stillValid(Player player) {
        if (mirror != null) return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$stillValid(this, player);
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#stillValid", "a menu object a plugin created must override stillValid (abstract in vanilla)");
    }

    /** {@link #stillValid} 와 같은 까닭의 몸통: 서버가 연 창이면 서버 창의 시프트 클릭 규칙(돌려주는 스택은 복사본). */
    public ItemStack quickMoveStack(Player player, int slot) {
        if (mirror != null) return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$quickMoveStack(this, player, slot);
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#quickMoveStack", "a menu object a plugin created must override quickMoveStack (abstract in vanilla)");
    }

    /** {@link #stillValid} 와 같은 까닭의 몸통: 서버가 연 창이면 서버 창의 바뀐 칸 알리기(메뉴 잠금 안), 플러그인이 만든 창은 바닐라처럼 하위 클래스의 몫이라 던진다. */
    public void broadcastChanges() {
        if (mirror != null) {
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$broadcastChanges(this);
            return;
        }
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#broadcastChanges", "a menu object a plugin created is not a window of the server");
    }
}

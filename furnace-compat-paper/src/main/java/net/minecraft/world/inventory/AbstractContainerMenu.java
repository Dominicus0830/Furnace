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

    @org.domi.furnace.compat.nms.NmsLinkedField
    public final NonNullList<Slot> slots = NonNullList.create();
    @org.domi.furnace.compat.nms.NmsLinkedField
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
    /** 플러그인이 직접 만든 창이 서버 창에 붙었으면 그 끈(docs/roadmap/plugin-menus-2026-12-19.md 6장) — 커서·상태 번호·동기화·클릭은 그 서버 창. */
    private volatile org.domi.furnace.compat.nms.NmsPluginMenus.Driven furnaceDriven;

    /** 듣는 이·보내는 이(처음 쓸 때 만든다). */
    private volatile org.domi.furnace.compat.nms.NmsMenuSync furnaceSync;
    private boolean furnaceSuppressRemote;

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
    public org.domi.furnace.api.entity.Player furnacePortPlayer() {
        if (mirror != null) return mirror.live().handle();
        var d = furnaceDriven;
        return d == null ? null : d.owner();
    }

    @Override
    public int furnacePortContainerId() {
        if (mirror != null) return mirror.live().containerId();
        var d = furnaceDriven;
        return d == null ? containerId : d.key();
    }

    /** 호환 모듈 전용 — 플러그인이 직접 만든 창이 서버 창에 붙은 끈(안 붙었거나 서버 창 보기면 null). */
    public final org.domi.furnace.compat.nms.NmsPluginMenus.Driven furnaceDrivenLink() { return furnaceDriven; }

    /** 호환 모듈 전용 — 붙이기(NmsPluginMenus.drive 가 한 번). 그때 든 커서는 서버 창으로 옮긴다. */
    public final void furnaceBindDriven(org.domi.furnace.compat.nms.NmsPluginMenus.Driven link) {
        ItemStack held = carried;
        this.furnaceDriven = link;
        this.carried = ItemStack.EMPTY;
        if (!held.isEmpty()) setCarried(held);
        if (furnaceSync != null) furnaceSync.adopt(this, stateId, furnaceSuppressRemote);
    }

    /**
     * 호환 모듈 전용 — 서버가 연 창의 보기인가(플러그인이 NMS 로 만든 모루의 짝 포함). 몸통 복사가 명세 창 클래스(ChestMenu 등)의 Paper 필드를 쓰는
     * 메서드 앞에 부른다: 보기 객체는 Paper 필드가 비어 있어 껍데기처럼 던지고, 플러그인이 Paper 생성자로 만든 창만 Paper 몸통으로 돈다(ServerViewMenus).
     */
    public final boolean furnaceServerView() { return mirror != null; }

    /** 서버 창이 있는가(서버가 연 창의 보기, 접속한 플레이어의 인벤토리 창, 서버 창에 붙은 플러그인 창). */
    private boolean furnaceServerWindow() { return furnacePortPlayer() != null; }

    /** 호환 모듈 전용 — 이 창의 minecraft:menu 이름(종류 없는 창은 null). */
    public final String furnaceMenuTypeKey() { return menuType == null ? null : menuType.furnaceKey(); }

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

    /** 플러그인이 만든 창의 데이터 칸(Paper {@code dataSlots} 자리, 2026-12-21). 서버 창에 붙일 때 서버 창이 이 칸을 물어 클라이언트에 보낸다. */
    private final java.util.List<DataSlot> furnaceDataSlots = new java.util.ArrayList<>();

    /**
     * Paper addDataSlot: 플러그인이 만든 창의 데이터 칸을 단다(바닐라 창 생성자의 {@code addDataSlot(s)}). 값 보내기·바뀜 알리기는 서버 창에 붙은 뒤 서버 몸통이
     * 맡는다. 서버가 연 창의 보기는 서버 창의 칸이 이미 있고, 서버 창에 붙은 뒤 더한 칸은 서버 창에 닿지 않아 {@code UnsupportedNmsCall}(바닐라는 생성자에서만 단다).
     */
    protected DataSlot addDataSlot(DataSlot slot) {
        if (mirror != null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#addDataSlot", "a server window view already has its data slots");
        synchronized (slots) {
            if (furnaceDriven != null) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#addDataSlot", "data slots added after the window is open are not sent to the client");
            }
            furnaceDataSlots.add(java.util.Objects.requireNonNull(slot, "slot"));
        }
        return slot;
    }

    /** 호환 모듈 전용 — 플러그인이 만든 창의 데이터 칸(붙일 때 서버 창이 센다). */
    public final java.util.List<DataSlot> furnaceDataSlots() { return furnaceDataSlots; }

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
        return furnaceServerWindow() ? org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$getCarried(this) : carried;
    }

    public void setCarried(ItemStack stack) {
        if (furnaceServerWindow()) {   // 서버 창: 서버 창의 커서 칸에 둔다(바닐라처럼 다음 broadcastChanges 가 알림)
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$setCarried(this, java.util.Objects.requireNonNull(stack, "stack"));
            stack.furnaceBindLive((e, n) -> org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$getCarried$replace(this, e, n));   // 바닐라는 넘긴 객체를 그대로 든다
            return;
        }
        this.carried = java.util.Objects.requireNonNull(stack, "stack");
    }

    public int getStateId() {
        if (mirror != null) return mirror.live().look().stateId();
        var d = furnaceDriven;
        return d != null ? org.domi.furnace.compat.nms.NmsPluginMenus.port().stateId(d.owner(), d.key()) : stateId;
    }

    public int incrementStateId() {
        if (furnaceServerWindow()) return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$incrementStateId(this);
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
     * 호환 모듈 전용 — 서버가 연 창의 보기가 덮어쓴 Paper {@code getBukkitView()}(공변 반환형)의 몫: 그 플레이어가 지금 보는 Bukkit 창.
     * 열린 창이 그 종류의 보기가 아니면(Bukkit 이 만든 인벤토리를 연 창) {@code UnsupportedNmsCall}.
     */
    public final Object furnaceServerBukkitView(Class<?> type) {
        var view = org.domi.furnace.compat.nms.NmsMenus.bukkitView(mirror.inventory().player, mirror.live());
        if (!type.isInstance(view)) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#getBukkitView", "the open window has no " + type.getSimpleName());
        }
        return view;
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

    /**
     * 서버 창이 있으면 서버 창의 바뀐 칸 알리기(메뉴 잠금 안). 아직 붙지 않은 플러그인 창은 바닐라에서도 알릴 상대(동기화 상대·듣는 이)가 없어 데이터 칸의
     * "바뀜" 표시만 지워진다 — 서버 창에 붙을 때 서버가 칸 전부를 새로 보낸다.
     */
    public void broadcastChanges() {
        if (furnaceServerWindow()) {
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$broadcastChanges(this);
            return;
        }
        if (furnaceSync == null) {
            for (DataSlot d : furnaceDataSlots) d.checkAndClearUpdateFlag();
            return;
        }
        for (int i = 0; i < slots.size(); i++) {
            ItemStack now = slots.get(i).getItem();
            furnaceSync.triggerSlot(this, i, now, now::copy);
            furnaceSync.syncSlot(this, i, now, now::copy, furnaceSuppressRemote);
        }
        furnaceSync.syncCarried(this, furnaceSuppressRemote);
        for (int i = 0; i < furnaceDataSlots.size(); i++) {
            DataSlot d = furnaceDataSlots.get(i);
            int value = d.get();
            if (d.checkAndClearUpdateFlag()) furnaceSync.dataListeners(this, i, value);
            furnaceSync.syncData(this, i, value, furnaceSuppressRemote);
        }
    }

    /** 바닐라 sendAllDataToRemote: 칸·커서·데이터 칸 전부를 동기화 상대에 보낸다. 아직 붙지 않은 플러그인 창은 동기화 상대가 없어 보낼 곳이 없다. */
    public void sendAllDataToRemote() {
        if (furnaceServerWindow()) org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$sendAllDataToRemote(this);
        else if (furnaceSync != null) furnaceSync.sendAllData(this);
    }

    /**
     * 바닐라 setRemoteSlot: 클라이언트가 이 칸을 stack 으로 안다고 적는다 — 칸 값이 그것과 같으면 다시 보내지 않는다. 서버 창이면 서버 창의 기억을 바꾼다.
     * 아직 붙지 않은 플러그인 창은 알릴 상대가 없어(붙을 때 칸 전부를 새로 보낸다) 칸 번호만 확인한다.
     */
    public void setRemoteSlot(int slot, ItemStack stack) {
        if (furnaceServerWindow()) org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$setRemoteSlot(this, slot, stack.copy());
        else java.util.Objects.checkIndex(slot, slots.size());
    }

    /**
     * 바닐라 setRemoteSlotUnsafe: 클라이언트가 이 칸을 해시 값으로 안다고 적는다. 없는 칸 번호는 버린다.
     * 아직 붙지 않은 플러그인 창은 알릴 상대가 없다.
     */
    public void setRemoteSlotUnsafe(int slot, net.minecraft.network.HashedStack stack) {
        if (slot >= 0 && slot < slots.size() && furnaceServerWindow()) org.domi.furnace.compat.nms.NmsMenuSync.receiveRemote(this, slot, stack);
    }

    /** 바닐라 setRemoteCarried: 클라이언트가 알려 준 커서(해시). */
    public void setRemoteCarried(net.minecraft.network.HashedStack stack) {
        if (furnaceServerWindow()) org.domi.furnace.compat.nms.NmsMenuSync.receiveRemote(this, -1, stack);
    }

    /** 바닐라 broadcastFullState: 듣는 이에게 칸 전부를 다시 알리고 {@link #sendAllDataToRemote}. */
    public void broadcastFullState() {
        if (furnaceServerWindow()) {
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$broadcastFullState(this);
            return;
        }
        if (furnaceSync == null) {
            for (DataSlot d : furnaceDataSlots) d.checkAndClearUpdateFlag();
        } else {
            for (int i = 0; i < slots.size(); i++) {
                ItemStack now = slots.get(i).getItem();
                furnaceSync.triggerSlot(this, i, now, now::copy);
            }
            for (int i = 0; i < furnaceDataSlots.size(); i++) {
                DataSlot d = furnaceDataSlots.get(i);
                if (d.checkAndClearUpdateFlag()) furnaceSync.dataListeners(this, i, d.get());
            }
        }
        sendAllDataToRemote();
    }

    // ------------------------------------------------------------------ 듣는 이·보내는 이(Paper)

    /** 호환 모듈 전용 — 동기 상태(없으면 만든다). */
    public final org.domi.furnace.compat.nms.NmsMenuSync furnaceSync() {
        synchronized (slots) {
            if (furnaceSync == null) furnaceSync = new org.domi.furnace.compat.nms.NmsMenuSync();
            return furnaceSync;
        }
    }

    public void addSlotListener(ContainerListener listener) { furnaceSync().addListener(this, listener); }

    public void removeSlotListener(ContainerListener listener) { furnaceSync().removeListener(this, listener); }

    public void setSynchronizer(ContainerSynchronizer handler) { furnaceSync().setSynchronizer(this, handler); }

    private void triggerSlotListeners(int slot, ItemStack stack, java.util.function.Supplier<ItemStack> copy) {
        furnaceSync().triggerSlot(this, slot, stack, copy);
    }

    private void synchronizeSlotToRemote(int slot, ItemStack stack, java.util.function.Supplier<ItemStack> copy) {
        furnaceSync().syncSlot(this, slot, stack, copy, furnaceSuppressRemote);
    }

    private void synchronizeDataSlotToRemote(int id, int value) { furnaceSync().syncData(this, id, value, furnaceSuppressRemote); }

    private void updateDataSlotListeners(int id, int value) { furnaceSync().dataListeners(this, id, value); }

    private void synchronizeCarriedToRemote() { furnaceSync().syncCarried(this, furnaceSuppressRemote); }

    /** Paper: 플레이어의 느슨한 비교 설정은 Furnace 에 없어 보통 비교와 같다. */
    private boolean matchesRemote(ItemStack a, ItemStack b) { return ItemStack.matches(a, b); }

    public void transferState(AbstractContainerMenu handler) { org.domi.furnace.compat.nms.NmsMenuSync.transfer(this, handler); }

    public void initializeContents(int revision, java.util.List<ItemStack> stacks, ItemStack cursorStack) {
        Runnable fill = () -> {
            for (int i = 0; i < stacks.size(); i++) getSlot(i).set(stacks.get(i));
            setCarried(cursorStack);
            if (furnaceServerWindow()) {
                org.domi.furnace.compat.nms.NmsPluginMenus.port().menuInner(furnacePortPlayer(), furnacePortContainerId(), "setStateId", revision, null);
            }
            stateId = revision;
        };
        if (furnaceServerWindow()) {   // 매 틱 동기화가 반쯤 바뀐 창을 보내지 않게 메뉴 잠금 한 번 안에서
            org.domi.furnace.compat.nms.NmsPluginMenus.port().menuInner(furnacePortPlayer(), furnacePortContainerId(), "locked", fill, null);
        } else {
            fill.run();
        }
    }

    private void doClick(int slotIndex, int button, ClickType type, Player player) {
        if (!furnaceServerWindow() && player instanceof net.minecraft.server.level.ServerPlayer sp && !sp.furnaceDetached()) {
            org.domi.furnace.compat.nms.NmsPluginMenus.drive(sp, this);
        }
        furnaceServerClick(slotIndex, button, type, player);
    }

    /** 바닐라 slotsChanged: 바뀐 칸 알리기. 창 종류의 하위 클래스가 결과 셈을 얹고 여기로 올라온다. */
    public void slotsChanged(net.minecraft.world.Container container) {
        if (furnaceServerWindow()) org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$slotsChanged(this, container);
        else broadcastChanges();
    }

    /**
     * 바닐라 클릭 처리. 서버 창(서버가 연 창의 보기·서버 창에 붙은 플러그인 창)이면 서버 창의 클릭 몸통 — 칸 동작은 플러그인 Slot 의 가상 호출로 돌아온다.
     * 붙지 않은 플러그인 창은 서버 창이 없어 {@code UnsupportedNmsCall}.
     */
    public void clicked(int slotIndex, int button, ClickType type, Player player) { furnaceServerClick(slotIndex, button, type, player); }

    /** 서버 창의 클릭 몸통(플러그인의 {@code clicked} 재정의를 다시 타지 않는다). */
    private void furnaceServerClick(int slotIndex, int button, ClickType type, Player player) {
        if (!furnaceServerWindow()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#clicked", "a menu object a plugin created is not a window of the server until it is a player's containerMenu");
        }
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp) || sp.furnaceDetached()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#clicked", "a window click needs a connected player");
        }
        try {
            org.domi.furnace.compat.nms.NmsPluginMenus.port().superClicked(furnacePortPlayer(), furnacePortContainerId(), slotIndex, button, type.name(),
                    sp.getBukkitEntity().furnaceHandle());
        } catch (org.domi.furnace.api.internal.port.PortRefused e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#clicked", e.getMessage());
        }
    }

    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean fromLast) {
        return moveItemStackTo(stack, startIndex, endIndex, fromLast, false);
    }

    /** 바닐라(Paper) moveItemStackTo: 같은 아이템 칸에 먼저 합치고 빈 칸에 넣는다. 스택은 그 자리에서 바뀐다(isCheck 면 사본으로 셈만). */
    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean fromLast, boolean isCheck) {
        if (isCheck) stack = stack.copy();
        boolean moved = false;
        int k = fromLast ? endIndex - 1 : startIndex;
        // isStackable 은 이식 줄(서버 아이템 도구) — 손 ItemStack 에 선언하면 전체 껍데기의 연결 줄이 안 쓰인다
        if (org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.ItemStack$isStackable(stack)) {
            while (!stack.isEmpty() && (fromLast ? k >= startIndex : k < endIndex)) {
                Slot slot = slots.get(k);
                ItemStack target = slot.getItem();
                if (isCheck) target = target.copy();
                if (!target.isEmpty() && ItemStack.isSameItemSameComponents(stack, target)) {
                    int sum = target.getCount() + stack.getCount();
                    int max = slot.getMaxStackSize(target);
                    if (sum <= max) {
                        stack.setCount(0);
                        target.setCount(sum);
                        if (!isCheck) slot.setChanged();
                        moved = true;
                    } else if (target.getCount() < max) {
                        stack.shrink(max - target.getCount());
                        target.setCount(max);
                        if (!isCheck) slot.setChanged();
                        moved = true;
                    }
                }
                k += fromLast ? -1 : 1;
            }
        }
        if (!stack.isEmpty()) {
            k = fromLast ? endIndex - 1 : startIndex;
            while (fromLast ? k >= startIndex : k < endIndex) {
                Slot slot = slots.get(k);
                ItemStack target = slot.getItem();
                if (isCheck) target = target.copy();
                if (target.isEmpty() && slot.mayPlace(stack)) {
                    int max = slot.getMaxStackSize(stack);
                    if (isCheck) {
                        stack.shrink(Math.min(stack.getCount(), max));
                    } else {
                        slot.setByPlayer(stack.split(Math.min(stack.getCount(), max)));
                        slot.setChanged();
                    }
                    moved = true;
                    break;
                }
                k += fromLast ? -1 : 1;
            }
        }
        return moved;
    }
}

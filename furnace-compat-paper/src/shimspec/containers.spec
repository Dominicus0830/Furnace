# 컨테이너(칸 저장소)·인벤토리 창(2026-11-23, 서명표 잠금 재생성). 바닐라(Paper)에서 추상인 메서드는 이름만 적어 추상으로 둔다 —
# 상자 수레·상자 배 같은 생성 클래스는 던지는 몸통과 색인 한 줄을 받고(링크 때 "없음"), 손 구현(Inventory 등)은 모두 직접 채운다.
# default 메서드(바닐라 규칙)는 조각 src/shims/java/net/minecraft/world/Container.java 에 있다.
class net.minecraft.world.Container
  DEFAULT_DISTANCE_BUFFER = 4.0F
  MAX_STACK = 99
  getContainerSize
  isEmpty
  getItem
  removeItem
  removeItemNoUpdate
  setItem
  setChanged
  stillValid
  getContents
  getMaxStackSize()I
  setMaxStackSize
  getLocation
  getOwner
  getViewers
  onOpen
  onClose
# 인벤토리 창의 상위(레시피 책 창). 바닐라처럼 추상 메서드는 이름만, 손 shim InventoryMenu 가 구현한다
class net.minecraft.world.inventory.RecipeBookMenu
  getRecipeBookType
  fillCraftSlotsStackedContents
  handlePlacement
class net.minecraft.world.inventory.AbstractCraftingMenu
  <init> -> @hand
  craftSlots:Lnet/minecraft/world/inventory/TransientCraftingContainer; => org.domi.furnace.compat.nms.NmsCraftSlots.craftSlots port
  resultSlots:Lnet/minecraft/world/inventory/ResultContainer; => org.domi.furnace.compat.nms.NmsCraftSlots.resultSlots port
# 제작 격자·결과 컨테이너: 서버가 연 창의 보기에서는 창 칸을 비추는 하위 클래스를 준다
ref net.minecraft.world.inventory.TransientCraftingContainer
  <init>(Lnet/minecraft/world/inventory/AbstractContainerMenu;IILnet/minecraft/world/entity/player/Player;)V
  getItems
  resultInventory
ref net.minecraft.world.inventory.RecipeBookMenu$PostPlaceAction
# 위 메서드의 서술자에 나오는 형식(선언만)
ref net.minecraft.world.item.crafting.CustomRecipe
ref net.minecraft.world.entity.player.StackedContents
  <init>()V
  amounts
  account
ref net.minecraft.world.entity.player.StackedItemContents
  <init>()V
  accountSimpleStack
  accountStack(Lnet/minecraft/world/item/ItemStack;)V
  accountStack(Lnet/minecraft/world/item/ItemStack;I)V
class net.minecraft.world.inventory.RecipeBookType
  CRAFTING
  FURNACE
  BLAST_FURNACE
  SMOKER
class net.minecraft.world.item.crafting.RecipeInput
class net.minecraft.world.item.crafting.Recipe
  placementInfo
class net.minecraft.world.item.crafting.CraftingInput
class net.minecraft.world.item.crafting.CraftingRecipe
# 플러그인이 NMS 로 만든 창(docs/roadmap/plugin-menus-2026-12-19.md, 2026-12-19): 창 필드를 그 서버 창(서버가 연 창의 보기·플러그인 모루의 짝) 값에 잇는다
class net.minecraft.world.inventory.AbstractContainerMenu
  checkReachable:Z => org.domi.furnace.compat.nms.NmsPluginMenus.checkReachable port write
class net.minecraft.world.inventory.AnvilMenu
  itemName:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsPluginMenus.itemName port write
  repairItemCountCost:I => org.domi.furnace.compat.nms.NmsPluginMenus.repairItemCountCost port write
  maximumRepairCost:I => org.domi.furnace.compat.nms.NmsPluginMenus.maximumRepairCost port write
  bypassEnchantmentLevelRestriction:Z => org.domi.furnace.compat.nms.NmsPluginMenus.bypassEnchantmentLevelRestriction port write
  cost:Lnet/minecraft/world/inventory/DataSlot; => org.domi.furnace.compat.nms.NmsPluginMenus.cost port
# 모루 비용 칸(Paper DataSlot) — 플러그인 모루의 cost 필드가 서버 비용 칸에 묶인 하위 클래스를 준다
ref net.minecraft.world.inventory.DataSlot
  <init>()V
  get
  set
  checkAndClearUpdateFlag
# 플레이어 엔더 상자 칸(Paper PlayerEnderChestContainer, 2026-12-19): 접속한 플레이어의 getEnderChestInventory 는 서버 엔더 상자 칸에 묶인 하위 클래스를 준다
ref net.minecraft.world.inventory.PlayerEnderChestContainer
  <init>(Lnet/minecraft/world/entity/player/Player;)V
# 거래 창 칸(Paper MerchantContainer, 2026-12-22): 거래 창 Bukkit 인벤토리의 getInventory 는 그 칸에 묶인 하위 클래스를 준다
ref net.minecraft.world.inventory.MerchantContainer
  # 서버 거래 창의 보기(NmsHandleMerchantContainer)면 그 창에서 고른 거래 번호, 플러그인이 만든 것은 자기 필드
  selectionHint:I => bound port write
  getActiveOffer
  <init>(Lnet/minecraft/world/item/trading/Merchant;)V
# 창 듣는 이·보내는 이(docs/compat/menu-listeners-and-sync-2026-12-23.md): 손 AbstractContainerMenu 가 플러그인 객체를 받아 부른다
ref net.minecraft.world.inventory.ContainerSynchronizer
  sendInitialData
  sendSlotChange
  sendCarriedChange
  sendDataChange
  createSlot
ref net.minecraft.world.inventory.RemoteSlot
  force
  receive
  matches
class net.minecraft.world.inventory.ContainerListener
  slotChanged(Lnet/minecraft/world/inventory/AbstractContainerMenu;ILnet/minecraft/world/item/ItemStack;)V
  slotChanged(Lnet/minecraft/world/inventory/AbstractContainerMenu;ILnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V -> @hand pure
  dataChanged(Lnet/minecraft/world/inventory/AbstractContainerMenu;II)V
class net.minecraft.world.inventory.StackedContentsCompatible
  fillStackedContents
ref net.minecraft.world.CompoundContainer
ref net.minecraft.world.item.component.ItemAttributeModifiers
# 모루·대장장이 창 생성자가 받는 칸 배치(1.21.2)
ref net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition
# 큰 상자를 여는 쪽(CraftInventoryDoubleChest 의 Paper 생성자, 12-27)
ref net.minecraft.world.level.block.ChestBlock$DoubleInventory
  container
# 제작대 창의 자리(12-23): 플러그인이 만든 창은 생성자 값, 서버 창 보기는 창이 매인 블록 자리
class net.minecraft.world.inventory.CraftingMenu
  access:Lnet/minecraft/world/inventory/ContainerLevelAccess; => org.domi.furnace.compat.nms.NmsMenuAccess.access port write-final
# Paper 에서는 추상 메서드다(구현은 상인 클래스가 가진다)
class net.minecraft.world.item.trading.Merchant
  getCraftMerchant()Lorg/bukkit/craftbukkit/inventory/CraftMerchant;
  getOffers
# 레드스톤 가루 우클릭·쇠뇌 장전 소리가 읽는 Paper 필드(12-23)
class net.minecraft.world.level.block.RedStoneWireBlock
  crossState:Lnet/minecraft/world/level/block/state/BlockState; => org.domi.furnace.compat.nms.NmsRedstoneCross.crossState pure
  shouldSignal:Z => org.domi.furnace.compat.nms.NmsRedstoneCross.shouldSignal port write
  turbo:Lio/papermc/paper/redstone/RedstoneWireTurbo; => org.domi.furnace.compat.nms.NmsRedstoneWire.turbo pure
ref io.papermc.paper.redstone.RedstoneWireTurbo
  <init>(Lnet/minecraft/world/level/block/RedStoneWireBlock;)V
  updateNeighborShapes
  updateSurroundingRedstone
class net.minecraft.world.item.CrossbowItem
  startSoundPlayed:Z => org.domi.furnace.compat.nms.NmsCrossbowSounds.startSoundPlayed port write
  midLoadSoundPlayed:Z => org.domi.furnace.compat.nms.NmsCrossbowSounds.midLoadSoundPlayed port write
# 결과 칸이 있는 창의 결과 컨테이너(CraftResultInventory#getResultInventory, 2026-12-27): 껍데기의 Paper 몸통 위에 칸만 창의 칸으로 잇는다
ref net.minecraft.world.inventory.ResultContainer
  <init>()V
  getContainerSize
  isEmpty
  getItem
  removeItem
  removeItemNoUpdate
  setItem
  clearContent
  getContents
  setRecipeUsed
  getRecipeUsed

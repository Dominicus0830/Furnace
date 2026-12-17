# Paper·Craft 도우미(2026-12-17): 손 도우미 클래스(io.papermc·org.bukkit.craftbukkit)가 이름으로 쓰는 NMS 형식의 컴파일용 틀.
# 몸통은 전체 껍데기(Paper 몸통 복사)가 정한다 — 여기엔 손 코드가 부르는 멤버만 적는다.
ref net.minecraft.advancements.AdvancementType
  TASK
  CHALLENGE
  GOAL
ref net.minecraft.advancements.DisplayInfo
  getTitle
  getDescription
  getIcon
  getType
  getBackground
  getX
  getY
  isHidden
  shouldShowToast
  shouldAnnounceChat

# 바닐라 명령 감싸개 생성자가 받는 형식(몸통은 안 부른다)
ref net.minecraft.commands.Commands

# RCON 발신자(CraftRemoteConsoleCommandSender 생성자·getListener 가 받는 형식)
ref net.minecraft.server.rcon.RconConsoleSource
  sendSystemMessage

# CraftRecipe.getCategory 가 이름으로 옮기는 레시피 책 갈래
ref net.minecraft.world.item.crafting.CraftingBookCategory
  BUILDING
  REDSTONE
  EQUIPMENT
  MISC
ref net.minecraft.world.item.crafting.CookingBookCategory
  FOOD
  BLOCKS
  MISC

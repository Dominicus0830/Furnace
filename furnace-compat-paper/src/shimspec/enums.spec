# 생성자 인자가 있는 열거형(T-230): 상수 줄을 `이름 = (인자)` 로 적는다. 생성자·필드·메서드는 src/shims/java 조각이 쓴다. 상수는 전부 바닐라 순서로.
class net.minecraft.network.protocol.PacketFlow
  SERVERBOUND = ("serverbound")
  CLIENTBOUND = ("clientbound")


# 직소 블록 엔티티: 바깥은 src/shims/java 조각, 안쪽 열거형 JointType 은 조각 안의 손 열거형(바닐라처럼 StringRepresentable 구현·이름 값 보유)
class net.minecraft.world.level.block.entity.JigsawBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  placementPriority:I => server port write
  selectionPriority:I => server port write
  name:Lnet/minecraft/resources/ResourceLocation; => org.domi.furnace.compat.nms.NmsJigsaws.name port write   # 서버 직소의 값(12-22)
  target:Lnet/minecraft/resources/ResourceLocation; => org.domi.furnace.compat.nms.NmsJigsaws.target port write
  pool:Lnet/minecraft/resources/ResourceKey; => org.domi.furnace.compat.nms.NmsJigsaws.pool port write
  joint:Lnet/minecraft/world/level/block/entity/JigsawBlockEntity$JointType; => org.domi.furnace.compat.nms.NmsJigsaws.joint port write
  finalState:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsJigsaws.finalState port write

class net.minecraft.network.ConnectionProtocol
  HANDSHAKING = ("handshake")
  PLAY = ("play")
  STATUS = ("status")
  LOGIN = ("login")
  CONFIGURATION = ("configuration")

# 구조 블록 모드(패킷이 쓰는 열거형): 상수·인자는 명세, 생성자·필드·메서드는 src/shims/java 조각
class net.minecraft.world.level.block.state.properties.StructureMode
  SAVE = ("save")
  LOAD = ("load")
  CORNER = ("corner")
  DATA = ("data")

# 금고 상태: 상수마다 몸통이 있는 열거형(바닐라의 VaultState$1~4) — 상수 줄을 `= (인자) { 몸통 }` 로 적는다
class net.minecraft.world.level.block.entity.vault.VaultState
  INACTIVE = ("inactive") {}
  ACTIVE = ("active") {}
  UNLOCKING = ("unlocking") {}
  EJECTING = ("ejecting") {}

# 선반이 옆 선반과 이어진 모양(1.21.9)
class net.minecraft.world.level.block.state.properties.SideChainPart
  UNCONNECTED = ("unconnected")
  RIGHT = ("right")
  CENTER = ("center")
  LEFT = ("left")

# 구리 골렘 조각상 자세(1.21.9): 상수·몸통은 src/shims/java 조각
class net.minecraft.world.level.block.CopperGolemStatueBlock
class net.minecraft.world.level.block.CopperGolemStatueBlock$Pose

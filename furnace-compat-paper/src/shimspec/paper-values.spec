# Paper 코드를 통째로 쓰는 값·데이터 클래스(2026-12-16): 서버 상태를 감싸지 않으므로 손 shim·빈 틀 대신 껍데기(Paper 생성자·몸통 복사)가 실제 클래스다.
# 여기 적는 것은 컴파일용 틀뿐이다 — 손 코드가 이름으로 쓰는 멤버만 적는다(몸통은 전체 껍데기가 정한다).
# 패킷 필드 형식으로만 있던 빈 틀이었던 값 클래스(패킷 생성기는 ref 줄이 있는 클래스의 빈 stub 을 만들지 않는다). 설계 메모: docs/feature-parity/context-notes/2026-12-16-paper-values-takeover.md
ref net.minecraft.core.RegistrySynchronization
ref net.minecraft.core.RegistrySynchronization$PackedRegistryEntry
ref net.minecraft.network.chat.ChatType
ref net.minecraft.network.chat.ChatType$Bound
ref net.minecraft.network.protocol.status.ServerStatus
ref net.minecraft.server.ServerLinks
ref net.minecraft.server.ServerLinks$UntrustedEntry
ref net.minecraft.stats.RecipeBookSettings
  <init>()V
  isOpen(Lnet/minecraft/world/inventory/RecipeBookType;)Z
  setOpen(Lnet/minecraft/world/inventory/RecipeBookType;Z)V
  isFiltering(Lnet/minecraft/world/inventory/RecipeBookType;)Z
  setFiltering(Lnet/minecraft/world/inventory/RecipeBookType;Z)V
ref net.minecraft.world.item.crafting.RecipeManager
ref net.minecraft.tags.TagNetworkSerialization
ref net.minecraft.tags.TagNetworkSerialization$NetworkPayload
ref net.minecraft.world.level.Explosion
ref net.minecraft.world.level.Explosion$BlockInteraction
  KEEP
  DESTROY
  DESTROY_WITH_DECAY
  TRIGGER_BLOCK
ref net.minecraft.network.chat.ChatTypeDecoration
ref net.minecraft.network.chat.FilterMask

# 손 shim(상수만 있던 값)을 걷어낸 것
ref net.minecraft.world.level.WorldDataConfiguration
  DEFAULT
ref net.minecraft.world.level.DataPackConfig
ref net.minecraft.core.RegistrationInfo
  BUILT_IN

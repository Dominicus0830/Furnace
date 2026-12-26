# Paper 코드를 통째로 쓰는 값·데이터 클래스(2026-12-16): 서버 상태를 감싸지 않으므로 손 shim·빈 틀 대신 껍데기(Paper 생성자·몸통 복사)가 실제 클래스다.
# 여기 적는 것은 컴파일용 틀뿐이다 — 손 코드가 이름으로 쓰는 멤버만 적는다(몸통은 전체 껍데기가 정한다).
# 패킷 필드 형식으로만 있던 빈 틀이었던 값 클래스(패킷 생성기는 ref 줄이 있는 클래스의 빈 stub 을 만들지 않는다). 설계 메모: docs/feature-parity/context-notes/2026-12-16-paper-values-takeover.md
ref net.minecraft.core.RegistrySynchronization
ref net.minecraft.core.RegistrySynchronization$PackedRegistryEntry
ref net.minecraft.network.chat.ChatType
ref net.minecraft.network.chat.ChatType$Bound
ref net.minecraft.network.chat.ChatTypeDecoration$Parameter
ref net.minecraft.network.protocol.status.ServerStatus$Players
ref net.minecraft.network.protocol.status.ServerStatus$Version
ref net.minecraft.network.protocol.status.ServerStatus$Favicon
ref net.minecraft.network.protocol.status.ServerStatus
ref net.minecraft.server.ServerLinks
  <init>(Ljava/util/List;)V
ref net.minecraft.server.ServerLinks$Entry
  knownType
  custom
ref net.minecraft.server.ServerLinks$KnownLinkType
  values
ref net.minecraft.server.ServerLinks$UntrustedEntry
ref net.minecraft.world.item.alchemy.PotionBrewing
  bootstrap
  addPotionMix
  removePotionMix
ref net.minecraft.stats.RecipeBookSettings
  <init>()V
  isOpen(Lnet/minecraft/world/inventory/RecipeBookType;)Z
  setOpen(Lnet/minecraft/world/inventory/RecipeBookType;Z)V
  isFiltering(Lnet/minecraft/world/inventory/RecipeBookType;)Z
  setFiltering(Lnet/minecraft/world/inventory/RecipeBookType;Z)V
  read(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/stats/RecipeBookSettings;
  write(Lnet/minecraft/nbt/CompoundTag;)V
# 레시피 관리자(2026-12-20): 서버 레시피 표를 비추는 하위 클래스(NmsRecipeManager)가 부르는 생성자와 서버로 보내는 쓰기
ref net.minecraft.world.item.crafting.RecipeManager
  <init>
  createCheck
  addRecipe
  removeRecipe
  clearRecipes
  finalizeRecipeLoading(Lnet/minecraft/world/flag/FeatureFlagSet;)V
  getSynchronizedItemProperties
  getSynchronizedStonecutterRecipes
  propertySet
  stonecutterRecipes()Lnet/minecraft/world/item/crafting/SelectableRecipe$SingleInputSet;
  getRecipeFromDisplay
  listDisplaysForRecipe
ref net.minecraft.world.item.crafting.RecipeMap
ref net.minecraft.world.item.crafting.RecipePropertySet
ref net.minecraft.world.item.crafting.RecipeManager$ServerDisplayInfo
ref net.minecraft.world.item.crafting.display.RecipeDisplayId
ref net.minecraft.world.item.crafting.display.RecipeDisplayEntry
ref net.minecraft.tags.TagNetworkSerialization
ref net.minecraft.tags.TagNetworkSerialization$NetworkPayload
# 폭발(2026-12-20 폭발 결과 다리): 손 ServerLevel#explode0 이 Paper 생성자로 폭발 객체를 만들고 서버 결과(맞은 플레이어·취소)를 채운다
ref net.minecraft.world.level.Explosion
  getDefaultDamageSource
  getDirectSourceEntity
  getIndirectSourceEntity()Lnet/minecraft/world/entity/LivingEntity;
ref net.minecraft.world.level.ServerExplosion
  <init>
  getHitPlayers
  wasCanceled
  excludeSourceFromDamage
ref net.minecraft.world.level.Explosion$BlockInteraction
  KEEP
  DESTROY
  DESTROY_WITH_DECAY
  TRIGGER_BLOCK
# 플러그인이 넘긴 폭발 계산기: 손 폭발 다리가 덮어쓴 메서드만 서버 폭발에서 되부른다
ref net.minecraft.world.level.ExplosionDamageCalculator
  <init>()V
  getBlockExplosionResistance
  shouldBlockExplode
  shouldDamageEntity
  getKnockbackMultiplier
  getEntityDamageAmount
ref net.minecraft.network.chat.ChatTypeDecoration
ref net.minecraft.network.chat.FilterMask
  <init>(I)V
  setFiltered
  FULLY_FILTERED
  PASS_THROUGH
  isEmpty
  isFullyFiltered
  write

# 손 shim(상수만 있던 값)을 걷어낸 것
ref net.minecraft.world.level.WorldDataConfiguration
  DEFAULT
  CODEC
  <init>(Lnet/minecraft/world/level/DataPackConfig;Lnet/minecraft/world/flag/FeatureFlagSet;)V
ref net.minecraft.world.level.DataPackConfig
  <init>(Ljava/util/List;Ljava/util/List;)V
ref net.minecraft.core.RegistrationInfo
  BUILT_IN

# 발전 과제 진행(2026-12-18): Paper 값 클래스 그대로 — 손 PlayerAdvancements.getOrStartProgress 의 NmsAdvancementProgress 가 하위 클래스로 서버 진행을 비춘다.
# 하위 클래스가 덮는 멤버(Comparable.compareTo 포함 — 틀이 인터페이스 추상 메서드를 갖춰야 컴파일된다)를 적는다.
ref net.minecraft.advancements.AdvancementProgress
  CODEC
  <init>()V
  update(Lnet/minecraft/advancements/AdvancementRequirements;)V
  isDone()Z
  hasProgress()Z
  grantProgress(Ljava/lang/String;)Z
  revokeProgress(Ljava/lang/String;)Z
  serializeToNetwork(Lnet/minecraft/network/FriendlyByteBuf;)V
  getCriterion(Ljava/lang/String;)Lnet/minecraft/advancements/CriterionProgress;
  getPercent()F
  getProgressText()Lnet/minecraft/network/chat/Component;
  getRemainingCriteria()Ljava/lang/Iterable;
  getCompletedCriteria()Ljava/lang/Iterable;
  getFirstProgressDate()Ljava/time/Instant;
  compareTo(Lnet/minecraft/advancements/AdvancementProgress;)I
ref net.minecraft.advancements.CriterionProgress
  <init>()V
  <init>(Ljava/time/Instant;)V
  isDone()Z
  getObtained()Ljava/time/Instant;
  serializeToNetwork(Lnet/minecraft/network/FriendlyByteBuf;)V
# PlayerAdvancements.reload 의 인자 형식(과제 표는 서버 것이라 손 몸통은 인자를 쓰지 않는다). 2026-12-20: 서버 과제 표를 비추는 하위 클래스(NmsAdvancementManager)가 덮는 것
# 발전 과제 비공개 메서드(2026-12-23): 진행 묶음 코덱과 보임 판정 몸통
ref net.minecraft.server.PlayerAdvancements$Data
  CODEC
ref net.minecraft.server.advancements.AdvancementVisibilityEvaluator
  evaluateVisibility(Lnet/minecraft/advancements/AdvancementNode;Ljava/util/function/Predicate;Lnet/minecraft/server/advancements/AdvancementVisibilityEvaluator$Output;)V
ref net.minecraft.server.advancements.AdvancementVisibilityEvaluator$Output
  accept(Lnet/minecraft/advancements/AdvancementNode;Z)V
ref net.minecraft.server.ServerAdvancementManager
  <init>
  get
  tree()Lnet/minecraft/advancements/AdvancementTree;
  getAllAdvancements

# 채팅 꾸밈·측정 기록·등록표와 태그를 따로 읽는 도구(2026-12-22): 손 클래스(ImprovedChatDecorator·NmsMetrics·PaperRegistryListenerManager·PaperTagListenerManager)의 서술자에 든 형
ref net.minecraft.network.chat.ChatDecorator
  decorate(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;)Ljava/util/concurrent/CompletableFuture;
  decorate(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/network/chat/Component;)Ljava/util/concurrent/CompletableFuture;
ref net.minecraft.util.profiling.metrics.profiling.MetricsRecorder
ref net.minecraft.util.profiling.metrics.profiling.InactiveMetricsRecorder
  INSTANCE
ref io.papermc.paper.registry.data.util.Conversions
ref io.papermc.paper.plugin.lifecycle.event.types.AbstractLifecycleEventType
ref io.papermc.paper.tag.TagEventConfig
ref net.minecraft.tags.TagEntry
ref net.minecraft.tags.TagLoader
ref net.minecraft.tags.TagLoader$EntryWithSource
ref net.minecraft.tags.TagLoader$LoadResult

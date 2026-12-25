# 클라이언트에서만 바뀌는 엔티티 필드 — 자기 필드로 둔다(설계 docs/compat/entity-kind-fields-2026-12-22.md).
# 고른 기준: Paper 1.21.1 바이트코드에서 그 필드를 쓰는 자리가 모두 isClientSide 안이거나, 서버가 부르지 않는 메서드(lerpTo·handleEntityEvent·setInput …) 안이다.
# 그래서 Paper 서버에서도 플러그인이 직접 쓰기 전까지 늘 처음 값이고, 여기서도 그렇다. 서버 틱이 바꾸는 필드는 여기 두지 않는다.
ref net.minecraft.world.item.ItemDisplayContext
ref net.minecraft.world.entity.SlotAccess
  of
ref com.mojang.math.Transformation
ref net.minecraft.world.entity.Display$RenderState
ref net.minecraft.world.entity.Display$GenericInterpolator
ref net.minecraft.world.entity.Display$BillboardConstraints
ref net.minecraft.world.entity.Display$FloatInterpolator
ref net.minecraft.world.entity.Display$IntInterpolator
ref net.minecraft.world.entity.Display$PosRotInterpolationTarget
ref net.minecraft.world.entity.Display$BlockDisplay$BlockRenderState
ref net.minecraft.world.entity.Display$ItemDisplay$ItemRenderState
ref net.minecraft.world.entity.Display$TextDisplay$TextRenderState
ref net.minecraft.world.entity.Display$TextDisplay$CachedInfo
class net.minecraft.world.entity.Display$BlockDisplay  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  blockRenderState:Lnet/minecraft/world/entity/Display$BlockDisplay$BlockRenderState; => client
class net.minecraft.world.entity.Display$ItemDisplay  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  slot => org.domi.furnace.compat.nms.NmsDisplays.slot read=any
  itemRenderState:Lnet/minecraft/world/entity/Display$ItemDisplay$ItemRenderState; => client
class net.minecraft.world.entity.ambient.Bat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  flyAnimationState => client = new net.minecraft.world.entity.AnimationState()
  restAnimationState => client = new net.minecraft.world.entity.AnimationState()
class net.minecraft.world.entity.monster.breeze.Breeze  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  jumpTrailStartedTick:I => client
  idle => client = new net.minecraft.world.entity.AnimationState()
  slide => client = new net.minecraft.world.entity.AnimationState()
  slideBack => client = new net.minecraft.world.entity.AnimationState()
  longJump => client = new net.minecraft.world.entity.AnimationState()
  shoot => client = new net.minecraft.world.entity.AnimationState()
  inhale => client = new net.minecraft.world.entity.AnimationState()
class net.minecraft.world.entity.monster.Guardian  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  guardianAttackGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.guardianAttackGoal read=owner write
  clientSideTailAnimation:F => client = java.util.concurrent.ThreadLocalRandom.current().nextFloat()
  clientSideTailAnimationO:F => client
  clientSideTailAnimationSpeed:F => client
  clientSideSpikesAnimation:F => client
  clientSideSpikesAnimationO:F => client
  clientSideCachedAttackTarget => client
  clientSideAttackTime:I => client
  clientSideTouchedGround:Z => client
  randomStrollGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.guardianRandomStrollGoal read=owner write
class net.minecraft.world.entity.monster.Illusioner  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  clientSideIllusionTicks:I => client
  clientSideIllusionOffsets => client = org.domi.furnace.compat.nms.NmsMobGoalFields.illusionOffsets()
class net.minecraft.world.entity.animal.axolotl.Axolotl  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  playingDeadAnimator => client = new net.minecraft.util.BinaryAnimator(10, net.minecraft.util.Mth::easeInOutSine)
  inWaterAnimator => client = new net.minecraft.util.BinaryAnimator(10, net.minecraft.util.Mth::easeInOutSine)
  onGroundAnimator => client = new net.minecraft.util.BinaryAnimator(10, net.minecraft.util.Mth::easeInOutSine)
  movingAnimator => client = new net.minecraft.util.BinaryAnimator(10, net.minecraft.util.Mth::easeInOutSine)
class net.minecraft.world.entity.npc.WanderingTrader  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  wanderTarget => org.domi.furnace.compat.nms.NmsEntityServerFields.wanderingTraderWanderTarget read=owner write
  canDrinkMilk => org.domi.furnace.compat.nms.NmsEntityServerFields.wanderingTraderCanDrinkMilk read=owner write
  canDrinkPotion => org.domi.furnace.compat.nms.NmsEntityServerFields.wanderingTraderCanDrinkPotion read=owner write
class net.minecraft.world.entity.animal.Ocelot  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  temptGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.ocelotTemptGoal read=owner write
  ocelotAvoidPlayersGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.ocelotAvoidPlayersGoal read=owner write
class net.minecraft.world.entity.monster.Silverfish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  friendsGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.silverfishFriendsGoal read=owner write
ref net.minecraft.util.BinaryAnimator
  <init>(ILnet/minecraft/util/BinaryAnimator$EasingFunction;)V
ref net.minecraft.util.BinaryAnimator$EasingFunction
  apply

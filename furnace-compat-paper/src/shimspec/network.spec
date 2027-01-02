# 네트워크 영역(영역 7) 손 shim 의 명세 이전(2026-11-24). 바닐라(Paper)에서 추상인 메서드는 이름만 적어 추상으로 둔다.
class net.minecraft.network.codec.StreamDecoder
  decode
class net.minecraft.network.codec.StreamEncoder
  encode
class net.minecraft.network.codec.StreamMemberEncoder
  encode
class net.minecraft.network.syncher.SyncedDataHolder
  onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V
  onSyncedDataUpdated(Ljava/util/List;)V
class net.minecraft.network.ProtocolInfo
  id
  flow
  codec
  bundlerInfo
class net.minecraft.network.ProtocolInfo$Details
  id
  flow
  listPackets
class net.minecraft.network.ProtocolInfo$Details$PacketVisitor
  accept
class net.minecraft.network.ProtocolInfo$DetailsProvider
  details
class net.minecraft.network.protocol.SimpleUnboundProtocol
  bind
class net.minecraft.network.protocol.UnboundProtocol
  bind
class net.minecraft.network.VarInt
  <init> -> @hand
  getByteSize -> @hand pure
  getByteSizeOld -> @hand pure
  hasContinuationBit -> @hand pure
  read -> @hand pure
  write -> @hand pure
  writeOld -> @hand pure
class net.minecraft.network.chat.ClickEvent
class net.minecraft.locale.Language
class net.minecraft.network.chat.HoverEvent
class net.minecraft.network.chat.Style
class net.minecraft.network.chat.TextColor
class net.minecraft.network.chat.CommonComponents
class net.minecraft.network.chat.ComponentUtils
class net.minecraft.network.chat.ComponentSerialization
class net.minecraft.network.chat.numbers.NumberFormat
class net.minecraft.network.chat.numbers.BlankFormat
class net.minecraft.network.chat.numbers.FixedFormat
class net.minecraft.network.chat.numbers.StyledFormat
class net.minecraft.network.Utf8String
class net.minecraft.network.codec.StreamCodec
class net.minecraft.network.codec.IdDispatchCodec
class net.minecraft.network.protocol.BundlerInfo
class net.minecraft.network.protocol.BundlePacket
class net.minecraft.network.PacketListener
class net.minecraft.network.protocol.common.custom.CustomPacketPayload
class net.minecraft.network.RegistryFriendlyByteBuf
class net.minecraft.network.syncher.EntityDataSerializer
class net.minecraft.network.syncher.EntityDataSerializers
class net.minecraft.network.syncher.SynchedEntityData
class net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
class net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket
class net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket
class net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
class net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket
class net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket
class net.minecraft.network.protocol.game.ClientboundClearTitlesPacket
class net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket
class net.minecraft.network.protocol.game.ClientboundLightUpdatePacket
class net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket
class net.minecraft.network.protocol.game.ClientboundSystemChatPacket
class net.minecraft.network.protocol.game.ClientboundSetTimePacket
class net.minecraft.network.protocol.common.ClientboundDisconnectPacket
class net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
# 진동 입자 목적지 형식(2026-12-22 패킷 코덱) — Paper 껍데기가 이긴다
ref net.minecraft.world.level.gameevent.PositionSource
  getPosition
  getType
ref net.minecraft.network.chat.PlayerChatMessage
  signedContent
# 채팅 서명(2026-12-23): 서버 값을 보는 하위 클래스(NmsChatSigning)의 상위
ref net.minecraft.network.chat.SignedMessageChain
ref net.minecraft.network.chat.SignedMessageChain$Decoder
  unpack
  setChainBroken
ref net.minecraft.network.chat.SignedMessageChain$DecodeException
  <init>(Lnet/minecraft/network/chat/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V
ref net.minecraft.network.chat.LastSeenMessagesValidator$ValidationException
  <init>(Ljava/lang/String;)V
ref net.minecraft.network.chat.LastSeenMessagesValidator
  <init>
  addPending
  trackedMessagesCount
  applyOffset
  applyUpdate
ref net.minecraft.network.chat.MessageSignatureCache
  <init>
  pack
  unpack
  push(Lnet/minecraft/network/chat/SignedMessageBody;Lnet/minecraft/network/chat/MessageSignature;)V
ref net.minecraft.util.FutureChain
  <init>
  append
  close

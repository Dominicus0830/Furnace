# 접속 처리기의 끊기·보내기(2026-12-20): ServerCommonPacketListenerImpl 손 조각의 disconnect(DisconnectionDetails, 원인)·disconnectAsync 셋·
# send(패킷, 보내기 알림)와 Connection 의 send(패킷, 보내기 알림[, flush]) 가 쓰는 형식.
ref net.minecraft.network.PacketSendListener
  onSuccess
  onFailure
# 표지판 글(2026-12-23): ServerGamePacketListenerImpl#updateSignText 의 인자
ref net.minecraft.server.network.FilteredText
  raw()Ljava/lang/String;
# Connection#setupEncryption 이 던지는 예외(2026-12-27)
ref net.minecraft.util.CryptException
  <init>(Ljava/lang/Throwable;)V
# Connection#tick 이 처리자를 한 번 돌린다
class net.minecraft.network.TickablePacketListener
  tick

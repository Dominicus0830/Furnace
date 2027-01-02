# 접속 처리기의 끊기·보내기(2026-12-20): ServerCommonPacketListenerImpl 손 조각의 disconnect(DisconnectionDetails, 원인)·disconnectAsync 셋·
# send(패킷, 보내기 알림)와 Connection 의 send(패킷, 보내기 알림[, flush]) 가 쓰는 형식.
ref io.papermc.paper.connection.DisconnectionReason
ref net.minecraft.network.DisconnectionDetails
  <init>(Lnet/minecraft/network/chat/Component;Ljava/util/Optional;Ljava/util/Optional;)V
  reason()Lnet/minecraft/network/chat/Component;
ref net.minecraft.network.PacketSendListener
  thenRun
  exceptionallySend
# 표지판 글(2026-12-23): ServerGamePacketListenerImpl#updateSignText 의 인자
ref net.minecraft.server.network.FilteredText
  raw()Ljava/lang/String;

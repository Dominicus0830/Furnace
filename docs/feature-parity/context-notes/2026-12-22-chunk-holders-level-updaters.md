# 청크 자리·이웃 갱신기·구조물 묶음을 이으며 걸린 것 (2026-12-22)

- **채워진 것으로 세어도 부르면 터지는 몸통**: 껍데기가 뺀 `ca/spottedleaf` 인터페이스로 바꿔 부르는 Paper 몸통이 있었다. 컴파일도 적재 시험도 통과하고 부를 때만
  `IncompatibleClassChangeError` 가 난다. 이제 생성기가 쓰이는 것만 되돌린다(`InternalInterfaces`). 풀린 몸통은 probe 로 실제로 불러 볼 것.
- **future 를 부른 스레드에서 이으면**: 앞 단계가 먼저 끝났을 때 뒤 단계가 부른 스레드에서 돈다. 거기서 방금 올라온 청크를 `getChunkNow` 로 물으면 공개본이 아직 없어 null 이다.
  `NmsChunkLoads` 가 이 때문에 청크를 가끔 null 로 넘겼다(청크 둘을 같이 불러오면 하나만 옴). 주인 스레드에서 청크를 꺼내야 한다.
- **보낸 청크 묻기**: `sentChunkKeys` 가 플레이어 주인에게 넘겨 기다렸다. region 스레드에서 다른 region 의 플레이어를 물으면 예외가 나고, 시험 스레드에서는 틱이 멈춰 시간 초과였다.
  월드의 청크 구독(`World#chunkReceived`)이 같은 것을 아므로 그것을 읽는다.
- **구조물 묶음의 이름**: Paper 는 spigot.yml 의 씨앗 숫자를 넣은 묶음을 이름 없는 `Holder.direct` 로 바꾼다. `possibleStructureSets()` 를 이름으로 찾지 말 것.
- **`PoiManager.isVillageCenter`** 는 누가 자리를 잡은 관심 지점만 센다. 놓기만 한 종은 마을 중심이 아니다.
- 시험에서 "없는 NMS 클래스" 예로 진짜 클래스 이름을 쓰지 말 것. 그 클래스가 채워지면 시험이 깨진다.

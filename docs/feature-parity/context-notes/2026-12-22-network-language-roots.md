# 연결 도구·언어·패킷 칸·비공개 안쪽 멤버 뿌리에서 배운 것 (network-language-roots) — 2026-12-22

- **손 shim 과 합쳐진 바깥·안쪽 클래스도 nest 로 묶을 수 있다.** 전에는 손 조각이 하나라도 섞이면 비공개 접근 몸통을 모두 버렸다. javac 가 붙인 `NestMembers` 는 남기고 빠진 구성원만 더한다. 손 쪽이 Paper 와 다른 바깥을 적은 경우만 거른다.
- **패킷 필드 이름은 Mojang 이름이어야 한다.** 스키마가 API 이름을 따로 쓰는 칸(`overrideLimit`)은 `PacketShimGenerator.mojangNames` 가 `overrideLimiter` 로 바꾼다. Paper 가 더한 칸(`timestamp`·`sanitize`·`ready`·`extraPackets`)은 덧붙임 파일이나 손 조각에 둔다.
- **`GameProfile` 은 지우지 않는다.** authlib 대역이 컴파일 경로에 있어 바닐라 서술자 그대로 쓴다. 서명 기준선에서 어긋남 두 줄이 사라졌다.
- **`Scoreboard.forAllObjectives` 는 final 이라 재정의할 수 없다.** 묶인 점수판(`NmsLinkedScoreboard`)은 `objectivesByCriteria` 자리에 서버 목표를 비추는 표를 넣는다. 그 필드는 전체 껍데기에만 있어 반사로 넣고, 없으면 넘어간다.
- **`OctahedralGroup.rotatedDirections` 는 Paper 가 미리 채운다.** 바닐라는 처음 부를 때 채우는 캐시라 상수 대조에서 바닐라 쪽은 null 이다. Paper 를 따르고, 대조 시험은 이 칸만 "바닐라는 비고 우리는 차 있다" 로 확인한다.
- **패킷 생성자가 필드 넣기 말고 더 하는 일이 있다.** `ClientboundGameEventPacket$Type` 은 만들 때 번호 표에 스스로 들어간다. 덧붙임 파일의 `//@ctor 문장` 줄이 생성자 끝에 들어간다.

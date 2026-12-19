# 용기 블록 엔티티 items 필드 리다이렉트 (2026-12-19)

- 상자·통·셜커·깔때기·발사기(·떨구개)·화로류·양조대·제작기·책장의 바닐라 `items`(셜커는 `itemStacks`) 필드를 칸 목록 보기(`NmsBlockItems`)로 잇는다. 읽고 쓰기는 `NmsBlockContainer`(칸 주인 스레드, 살아 있는 스택)로 가고, 블록 엔티티마다 같은 목록을 준다.
- 읽기 전용: `setItems`·필드 대입은 목록 자체를 바꾸는 일이라 거절한다. 모닥불은 칸 수 표(`NmsBlockContainer.SIZES`)에 없어 뺐다.
- 시험: `PortBridgeLevelTest.containerItemsFieldIsALiveSlotList`.

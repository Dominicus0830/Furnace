# 거래 창(MerchantInventory·openMerchant·createMerchant·TradeSelectEvent)

- 서버 PluginMerchant(제목+거래 목록, 거래 때 사용 횟수+1과 경험치 구슬은 Paper MinecraftMerchant 와 같다), API CustomMerchant·MerchantLink, 스냅숏이 MerchantLink 를 실어 호환 쪽이 CraftMerchantView 를 만든다.
- 거래 창 열기는 InventoryOpenEvent 를 부른다(주민 우클릭 포함, Paper 와 같다). 취소되면 거래 중 표시를 푼다.
- TradeSelectEvent 는 setSelectionHint 앞에서 부르고, 취소하면 창을 다시 보낸다.
- openMerchant 의 거래 중 검사는 동기, 열기는 연결 스레드. 반환 창의 선택 번호는 열린 뒤 지금 값을 읽는다.
- CraftMerchant 는 Paper 처럼 Merchant 를 상속(CraftMerchantCustom·CraftAbstractVillager 가 구현).

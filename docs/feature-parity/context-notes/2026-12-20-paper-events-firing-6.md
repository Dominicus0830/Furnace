# 2026-12-20 Paper 이벤트 발사 6: 활 쏘기·가위질

- EntityShootBowEvent: Paper 는 shootProjectile 뒤 addFreshEntity 앞에서 부르고, 취소하면 발사체를 없애고 쏜 화살은 이미 소비된 채다. 플레이어 활(RangedWeapons.shoot)·해골류(AbstractSkeleton.performRangedAttack, 소리는 추가 뒤)만. 쇠뇌는 consumeItem 설계가 필요해 아직 안 함.
- PlayerShearEntityEvent: Paper 4곳(양·버섯소·눈사람·보그드) 모두 readyForShearing 뒤 shear 앞에서 부름(javap 확인). 취소는 PASS 라 가위도 안 닳는다. 깎기 전리품 목록(drops) 바꾸기는 서버가 안 읽어 호환 이벤트에는 빈 목록을 넘긴다.
- EntitiesLoadEventTest 는 청크 로드·엔티티 이벤트가 다른 스레드에서 와 간헐 실패 — containsAll 로 완화했고, 느린 러너에서 60초 안에 청크가 안 뜨는 드문 경우는 재실행으로 지나간다.

- EntityResurrectEvent: Paper 는 토템이 없어도(손 null) 불리고 그때는 처음부터 취소된다 — 처리기가 풀면 토템 없이 되살아난다(통계·발전과제·게임 이벤트는 토템 있을 때만). 토템 shrink 는 이벤트 뒤. Furnace 이벤트도 hand==null 이면 취소 상태로 만들어 다리의 showCancel 이 Bukkit 쪽에 보인다.
- HangingPlaceEvent: Paper HangingEntityItem.useOn 은 survives 뒤, 소리·gameEvent·addFreshEntity 앞에서 부르고 취소는 FAIL. 그림·액자만(끈 매듭은 이 이벤트 없음). TestLevel 은 y=-61 이하가 땅이라 시험 블록은 y=-60.
- EntityAirChangeEvent 는 미룸: Paper 는 Entity.setAirSupply 매번(valid 일 때) 부르는데 플레이어 공기는 PlayerVitals 잠금 안에서 바뀌어 잠금 밖 호출 설계가 필요하다.

- InventoryPickupItemEvent: Paper 는 HopperBlockEntity.addItem(container, itemEntity) 맨 앞에서 부르고(구독자 있을 때만) 취소하면 false — 블록 깔때기·깔때기 수레 모두 이 길이다. Furnace 도 addItem(Inv, ItemEntity, x, y, z) 맨 앞(좌표는 깔때기 기준 좌표, 호환이 용기 위치로 씀). 취소해도 suckInItems 는 다음 아이템을 본다(Paper 와 같다).

- EntityInteractEvent·PlayerInteractEvent(PHYSICAL): Paper PressurePlateBlock/WeightedPressurePlateBlock.getSignalStrength 는 꺼진 판(getSignalForState==0)일 때만 엔티티마다 플레이어는 PHYSICAL(방향·아이템·손 null → 방향 SELF), 그 밖은 EntityInteractEvent 를 부르고 취소된 것은 건너뛴다. 일반 판은 첫 취소 안 된 엔티티에서 15 로 끝(이후 엔티티엔 안 부름), 무게 판은 전부 부른다. Furnace 는 BlockLevel.countTriggeringEntities 오버로드로 옮겼다. 순서는 엔티티 목록 → 플레이어(Paper 는 한 목록, 플레이어와 섞인 순서는 다를 수 있다). 덫줄(전이 때만)·버튼(화살)·밭·거북 알·큰 점적잎·붉은돌 광석·문 목표는 아직 — 각각 시점이 달라 다음 묶음.

## PlayerBucketFillEvent·PlayerBucketEmptyEvent (Paper 1.21.1 javap)
- Fill: BucketItem.use 가 뜰 수 있는 블록이면 pickupBlock 을 월드에 대지 않고 먼저 결과 아이템만 얻고(DummyGeneratorAccess), 그 결과 아이템 한 개짜리 스택을 event.getItemStack 으로 준다. block 과 blockClicked 는 둘 다 시선이 맞은 칸. 취소=updateInventory+FAIL. 이벤트가 바꾼 아이템이 createFilledResult 에 들어간다. Furnace 는 `BucketPickup.pickupItem`(순수)을 나눠 같은 순서로 맞췄다.
- Empty: emptyContents 가 놓을 수 있는 칸(공기·교체 가능·액체 담는 블록)을 정한 뒤 플레이어일 때만 부른다(발사기·player==null 은 안 부름). block=붓는 칸, blockClicked=시선이 맞은 칸(되돌이 칸에서도 그대로). event.getItemStack 기본은 빈 양동이 1개, 그게 같으면 바닐라 결과(크리에이티브는 그대로 둠), 다르면 그 아이템이 손에 남고(null 이면 빈 칸) 취소=updateInventory+false.
- 안 한 것: canBuild(보호 플러그인용 영역 검사)는 서버에 없다. Paper 는 불리는 시점이 같다.
- 함정: 한 Furnace 이벤트가 Bukkit 이벤트 둘(밀림 Bukkit·Paper)로 갈리면, 두 처리기가 이어지는 순서는 플러그인 클래스의 @EventHandler 메서드 순서(JVM)를 따른다. RecorderPlugin 에 처리기를 더하자 순서가 뒤집혀 ProtectionEventsTest 의 "원래 벡터 그대로" 단언이 깨졌다(Paper 는 Bukkit 이벤트가 먼저). 시험은 순서에 안 기대게 고쳤고, 호환 계층이 Bukkit→Paper 순서를 보장하게 하는 건 별도 일.

## PlayerLocaleChangeEvent (Paper 1.21.1 javap)
- ServerPlayer.updateOptions 가 ClientOptionsChange → (주 손 바뀌면) PlayerChangedMainHand → (언어 문자열이 다르면) PlayerLocaleChange 순으로 부르고 그 뒤에야 updateOptionsNoEvents 로 새 값을 적용한다. Furnace 는 ConnectionHandler.readClientInformation 의 같은 자리(Player.locale 적용 앞)에서 언어만 부른다(IO 스레드, 리소스 팩 상태 이벤트와 같음). 접속 때 처음 받는 언어(플레이어 없음)엔 안 부름. ClientOptionsChange·ChangedMainHand 는 아직 안 부른다.

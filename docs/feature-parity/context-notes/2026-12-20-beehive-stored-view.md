# 벌집 담긴 벌 보기(2026-12-20)

- NMS `BeehiveBlockEntity.stored` 는 서버 벌 목록의 살아 있는 보기(`NmsBeehive.Stored`). 원소는 서버 `BeeData` 하나에 묶인 Paper `BeeData` 할당 보기이고, 같은 서버 벌이면 같은 객체다.
- 목록을 바꾸면(add·set·remove·clear) 새 내용을 통째로 서버에 넣는다. 벌은 많아야 몇 마리라 스냅숏 교체가 싸다. 플러그인·Paper 몸통이 new 로 만든 BeeData 는 넣은 뒤 새 서버 벌에 묶는다.
- `stored = 목록` 대입(Paper loadAdditional·applyImplicitComponents 첫 줄)은 내용만 옮긴다. 필드는 계속 같은 보기라, 대입한 목록 객체를 나중에 고쳐도 벌집에 닿지 않는다. Paper 몸통은 대입 뒤 늘 필드로 다시 읽어서 결과가 같다.
- `savedFlowerPos`·`maxBees` 는 서버 값. maxBees 는 Paper 추가 칸(Bukkit.MaxEntities)이고 서버에도 있다. 서버는 Bukkit API 설정 메서드 maxBees(int)로도 써서
  러너 필드 짝 증명이 "서버만 쓰는 곳"으로 거부한다 → `=> server` 대신 손 대상 NmsBlockEntityInts.beehiveMaxBees(떨어진 것은 Bukkit.MaxEntities 태그, 없으면 3).
- 함정: Paper `BeeData` 는 공개가 아닌 안쪽 클래스다. 생성 접근자(FieldRedirects)가 그 형을 소스에 못 써서 리다이렉트를 막았었다. 이제 `=> bound` 줄만 허용하고, 접근자의 self 를 Object 로 받는다. 색인 열한째 칸 `object-self` 가 표시이고, 연결기·몸통 복사·리플렉션 거울이 그 칸을 보고 서술자를 맞춘다.
- 함정: 바깥 클래스(BeehiveBlockEntity.tickOccupants)가 BeeData 의 비공개 필드를 읽는 자리는 껍데기에 nest 속성이 없어 죽었었다. `=> bound` 리다이렉트 필드면 공개 접근자로 가므로 살린다(BodyCopies.fieldDirect).
- 남은 벌집 뿌리: BlockEntity.loadAdditional, IGNORED_BEE_TAGS(다른 클래스가 건드림), AgeableMob.ageLocked, Occupant.of.

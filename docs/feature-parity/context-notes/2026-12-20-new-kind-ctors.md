# 새 아이템·블록 종류 생성자 — 늘 던지는 상위 생성자에서 몸통 자르기 (2026-12-20)

- Paper 1.21.1 의 `Item(Item.Properties)` 는 맨 처음 `BuiltInRegistries.ITEM.createIntrusiveHolder(this)` 를 부른다. 서버가 뜬 뒤 ITEM 레지스트리는
  얼어 있어(`unregisteredIntrusiveHolders == null`) "This registry can't create intrusive holders" 로 던진다. 속성은 그 뒤에 읽으므로 null 이어도 같은 예외다.
  블록(`Block(Properties)`)도 같은 길(앞서 손 생성자로 맞춤).
- 손 `Item` 을 `src/main` 에서 조각(`src/shims/java/net/minecraft/world/item/Item.java`)으로 옮겼다 — 안쪽 형식 `Item$Properties` 를 `ref` 줄로 쓰려면
  바깥이 조각이어야 한다. 리다이렉트 거울 필드(`builtInRegistryHolder`·`craftingRemainingItem`)는 이제 생성기가 선언한다(조각에서 지움).
- 몸통 복사(`BodyCopies.alwaysThrowCut`): 생성자의 첫 this·상위 생성자 부름이 늘 던지는 생성자(`ALWAYS_THROW_CTORS` 또는 같은 꼴의 사슬)면 분석을 그
  부름에서 멈추고, 옮길 때도 그 부름 뒤를 "닿지 않음" 던지기로 바꾼다(`emitCut`). 꼬리는 Paper 에서도 돌지 않으므로 껍데기에 없는 하위 아이템 필드
  (`BoatItem.type`, `SmithingTemplateItem.*` 등)를 적어도 상관없다. 그 클래스의 생성자 필드 값에 기대는 읽기는 여전히 막는다(객체는 서버 표가 만든다).
- 시험: `NewKindCtorShellTest`(전체 껍데기) — 아이템·블록 하위 생성자가 얼린 레지스트리 예외를 내는지, 아이템·블록 하위 클래스 전부가 검증을 지나는지.
- 던지는 메서드(T-263 기준) 5,561 → 5,403(−158), 로컬 재측정.

# 속성·효과·끈 (2026-12-22)

- 손 클래스의 비공개 생성자가 Paper 의 다른 생성자와 지워진 형이 같으면(`Map<String,Double>` 과 `Map<Holder,AttributeInstance>`) Paper 몸통이 그 생성자를 그대로 부른다.
  컴파일도 링크도 되고, 값을 읽을 때에야 틀린다. 손 클래스가 더 넣는 생성자·메서드는 Paper 의 지워진 서술자와 겹치지 않게 한다.
- `WeakHashMap` 의 값이 열쇠를 (돌아서라도) 세게 쥐면 아무것도 안 버려진다. `NmsBoundCalls.bind` 에 넘기는 손잡이가 주인 엔티티를 들고, 주인이 보기를 들 때가 그렇다.
  끈은 `WeakReference` 로 풀었다. `NmsBlockEntityParts.Handle` 은 블록 엔티티를 세게 쥔다 — 확인할 것.
- 손 메서드가 사본 맵을 돌려주면 그것을 쓰는 Paper 몸통(`forceAddEffect` 의 `activeEffects.put`)이 조용히 헛돈다. 막힌 몸통 수에는 안 잡힌다. 사본은 바꿀 수 없는 맵으로 준다.
- 월드 밖 엔티티의 임시 서버에서는 다른 엔티티를 UUID 로 찾지 못한다. 가리키는 값은 객체가 들고 있다가 월드에 들어간 직후에 잇는다(`Entity.furnaceAttached`).
- Paper 이벤트가 하위 클래스로만 갈리고 처리기 목록을 같이 쓰면(`PlayerUnleashEntityEvent` 는 `EntityUnleashEvent` 의 하위) Furnace 이벤트 하나를 두 Bukkit 클래스에
  각각 `EventBridge.reg` 하고, 맞지 않는 쪽의 만드는 함수가 null 을 돌려주게 한다. 두 클래스 모두 "이어짐"으로 보이고 처리기는 한 번만 불린다.

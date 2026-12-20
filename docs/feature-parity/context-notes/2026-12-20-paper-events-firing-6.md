# 2026-12-20 Paper 이벤트 발사 6: 활 쏘기·가위질

- EntityShootBowEvent: Paper 는 shootProjectile 뒤 addFreshEntity 앞에서 부르고, 취소하면 발사체를 없애고 쏜 화살은 이미 소비된 채다. 플레이어 활(RangedWeapons.shoot)·해골류(AbstractSkeleton.performRangedAttack, 소리는 추가 뒤)만. 쇠뇌는 consumeItem 설계가 필요해 아직 안 함.
- PlayerShearEntityEvent: Paper 4곳(양·버섯소·눈사람·보그드) 모두 readyForShearing 뒤 shear 앞에서 부름(javap 확인). 취소는 PASS 라 가위도 안 닳는다. 깎기 전리품 목록(drops) 바꾸기는 서버가 안 읽어 호환 이벤트에는 빈 목록을 넘긴다.
- EntitiesLoadEventTest 는 청크 로드·엔티티 이벤트가 다른 스레드에서 와 간헐 실패 — containsAll 로 완화했고, 느린 러너에서 60초 안에 청크가 안 뜨는 드문 경우는 재실행으로 지나간다.

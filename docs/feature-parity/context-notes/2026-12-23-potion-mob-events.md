# 빠졌던 이벤트 19개: 물약·구름·스포너·동물·주민 (2026-12-23)

앞서 "부르지 않는 이벤트"를 뽑을 때 `CraftEventFactory` 안에서만 만들어지는 이벤트를 "불린다"로 셌다. 생성자 호출이 `CraftEventFactory` 와
craftbukkit 껍데기에만 있으면 서버가 부르는 것이 아니다. 다시 뽑으니 61개가 더 나왔고 이것은 그 첫 묶음이다.

Paper 바이트코드와 견주다 고친 것:

- **물병이 불붙은 플레이어를 끄지 않았다.** `applyWater` 는 `LivingEntity` 를 모두 보는데 서버의 `getEntities` 에는 플레이어가 없다(플레이어는 `Entity` 하위가 아니다).
- **즉시 피해의 원인이 없었다.** 플레이어에게 걸린 투척 물약과, 모두에게 걸린 효과 구름의 즉시 피해가 `magic` 이었다. 바닐라는 `indirect_magic`(물약이나 구름, 주인)이다.
  던진 플레이어가 처치자로 남고 pvp 설정도 먹는다.
- **pvp 를 꺼도 해로운 투척 물약이 걸렸다.** Paper 는 둔화·채굴 피로·즉시 피해·실명·허기·나약함·독을 다른 플레이어에게 걸지 않는다. 효과 구름에는 이 검사가 없다.
- **갑옷 거치대와 죽어 가는 것**은 투척 물약을 받지 않는다(`isAffectedByPotions`).
- **무한 지속 효과**에 세기를 곱해 0틱이 됐다. `mapDuration` 은 무한을 그대로 둔다.
- **빈 지속 물약**(어색한 물약 등)도 구름을 만들고 이벤트를 부르지만, 처리기가 허락하거나 효과를 넣지 않으면 월드에 넣지 않는다.
- **번개 맞은 돼지**는 바닐라가 `convertTo` 를 쓰지 않는다: 탄 것을 넘기지 않는다. Paper 는 돼지에서 `EntityTransformEvent` 를 부르지 않는다(Furnace 이벤트는 부르고 호환 계층이 거른다).
  주민은 `EntityZapEvent` 다음에 `EntityTransformEvent` 도 부른다(서버에 없었다).
- **거북 짝짓기**에 `animals_bred` 통계와 `bred_animals` 발전 과제가 없었다.
- **`refreshEntityData`** 가 박힌 화살 수와 벌침 수를 0 으로 지웠다. 리스폰의 지우기와 "다시 보내기"를 한 표시로 했기 때문이다.
  Paper 는 죽은 뒤에만 화살을 0 으로 하고(`ArrowBodyCountChangeEvent` reset), 벌침과 엔드에서 돌아올 때의 화살은 남긴다.

처리기가 없으면 난수 순서는 바닐라 그대로다. Paper 는 `EntityFertilizeEggEvent` 의 경험치를 짝짓기 앞에서 뽑지만, 처리기가 있을 때만 앞당긴다(`EntityBreedEvent` 와 같은 방식).
`HorseJumpEvent` 의 힘은 Paper 도 쓰지 않는다. 취소만 뜻이 있다.

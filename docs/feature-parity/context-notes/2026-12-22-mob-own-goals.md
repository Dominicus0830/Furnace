# 몹 안쪽 목표를 이으며 안 것 (2026-12-22)

- javac 는 안쪽 클래스가 바깥을 안 쓰면 `this$0` 을 만들지 않는다(대상 19 이상, 끌 수 없음). 생성한 클래스에 Paper 몸통을 넣으려면 필드를 따로 되살려야 한다.
- 안쪽 클래스(static 아님)의 보기 생성자는 `(바깥, ShimCtor)` 다. `getDeclaredConstructor(ShimCtor.class)` 로는 못 찾는다.
- 생성기가 만든 필드 이름은 비공개 클래스면 `get$Bee_BeePollinateGoal$pollinating(Object)` 처럼 인자가 `Object` 다. 안쪽 클래스 이름의 `$` 는 `_` 가 된다.
- 손 조각에서 열거형 `switch` 를 쓰면 `X$1` 이 생겨 Paper 의 `X$1` 을 가린다. `name()` 으로 가르거나 if 를 쓴다.
- 손 코드에서 `animal.breedItem` 처럼 연결 필드를 바로 읽으면 늘 null 이다(거울 필드). `NmsEntityFields` 접근자를 부른다.
- 필드 짝 증명(`FieldProof`)은 메서드 이름과 쓰는 횟수를 견준다. 서버로 옮길 때 바닐라 메서드를 그대로 나누고 if/else 도 그대로 두면 증명이 통과한다.
- 채움 기준선(`fills-baseline`)은 채운 수가 줄면 실패한다. 채움이 연결로 바뀐 것이면 그 클래스 줄을 손으로 고친다.

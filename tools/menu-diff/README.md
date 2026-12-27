# menu-diff — 창 클릭을 바닐라와 한 단계씩 견주기

같은 씨앗으로 만든 무작위 클릭열을 바닐라 1.20.1 창과 Furnace 창에 똑같이 넣고, 클릭 하나마다 모든 칸·커서·격자·떨어뜨린 아이템을 견준다.
아이템이 늘거나 줄거나 다른 칸으로 가면 첫 차이에서 멈추고 그 판의 클릭열을 보여 준다.

```
python3 tools/menu-diff/run.py all --cases 200 --steps 50 --seed 1
python3 tools/menu-diff/run.py merchant,anvil --cases 500 --show 1     # 창을 골라서, 첫 차이 하나만 자세히
```

- 바닐라 jar 준비와 두 쪽 부팅은 `tools/mob-diff` 의 것을 쓴다(`tools/mob-diff/README.md` 의 준비를 먼저 한다).
- Gradle 명령을 바꾸려면 `MOB_DIFF_GRADLE`, 결과는 `/tmp/menu-diff`(커밋하지 않는다).
- `common/Script.java` 는 클릭열(양쪽이 함께 읽는다), `vanilla/VMenu.java`·`furnace/FMenu.java` 는 각 쪽의 창을 만들고 찍는 코드다.
- 최대 개수를 넘긴 스택, 닳은 아이템, 태그가 붙은 아이템, 꾸러미도 섞는다.

## 까닭을 아는 차이

| 창 | 차이 | 까닭 |
|---|---|---|
| 숫돌 | 겹칠 수 없는 같은 아이템 둘을 넣으면 Furnace 는 결과가 없다 | Paper 를 따른다 |
| 지도 제작대 | 인벤토리가 꽉 찬 채 shift 클릭하면 바닐라는 옮기지 않고도 새 지도 번호를 하나 만들어 둔다 | 아이템에는 영향이 없어 따르지 않는다 |
| 베틀 | 염료 칸에 염료가 아닌 것이 들어가면 바닐라는 예외를 낸다 | 보통 클릭으로는 못 넣는다 |

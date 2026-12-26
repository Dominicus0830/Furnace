# 몹 장면 대조 (mob-diff)

바닐라 서버와 Furnace 의 몹을 같은 땅·같은 씨앗으로 한 틱씩 돌려 자리·속도·머리 방향·도는 목표·난수 상태를 한 줄씩 견준다. 난수 상태까지 같아야 "같음"이라, 난수를 한 번 더 뽑은 것도 잡힌다.
`tools/scene-diff` 는 서버 전체를 켜고 저장본을 견주고, 이것은 몹만 빠르게(장면 묶음 하나 약 40초) 본다.

## 쓰는 법
```
python3 tools/mcup/mcup.py prepare 1.20.1        # 한 번만: 바닐라 jar·디컴파일을 ~/.cache 에
python3 tools/mob-diff/run.py scenes solo        # 몹 78종 × 평지·장애물 300틱
python3 tools/mob-diff/run.py scenes night       # 밤  ·  water 물속  ·  pair 싸움·번식 64쌍 400틱
python3 tools/mob-diff/run.py scenes wolf:sheep/1/600/18000   # 이름/지형/틱/시각 (지형 0 평지 1 장애물 2 물)
python3 tools/mob-diff/run.py scenes solo --show wither       # 첫 차이와 그 틱에 난수를 뽑은 수
python3 tools/mob-diff/run.py paths              # 난수 지형 길 찾기 2,400개 (PathIdentityTest 와 같은 땅)
python3 tools/mob-diff/run.py mobs               # 몹마다 목표·크기·조종기·속성·뇌 구성표
```
- `--furnace-only`: 바닐라 결과를 다시 쓴다. 같은 묶음을 바로 앞에 돌렸을 때만.
- `MOB_DIFF_GRADLE="…"`: gradle 에 더 줄 인자.
- 결과·기록은 `/tmp/mob-diff`(`--work`). 바닐라 소스에서 만든 파일도 거기에만 두고 저장소에 넣지 않는다.

## 다른 자리 찾기 (환경 변수, 기록은 `vanilla.log`·`furnace.log`)
- `EX=<장면>`: 장면 도중 생긴 엔티티(투사체·아이템)를 틱마다 적는다. `BL=<틱>` 을 함께 주면 그 틱의 블록도.
- `TR="<장면>@<틱> …"`: 그 틱에 난수를 뽑은 자리를 스택과 함께 적는다. 두 기록의 `TR` 줄을 견주면 갈린 곳이 바로 나온다.
- `MEM=<장면>`: 첫 몹의 시선 기억과 도는 행동.

## 1.20.1 에서 남은 차이 (모두 까닭을 앎, 2026-12-26)
| 장면 | 까닭 |
|---|---|
| `enderman/water@1` | Paper: 순간이동하면 속도를 0 으로 한다 |
| `wither/rough@250`·`wither:cow@33` | Paper: 폭발이 부순 블록을 거꾸로 훑고, 세기 1 폭발은 전리품 난수를 쓰지 않는다 |
| `blaze:snow_golem@195` | 시험 땅의 끝(8청크)이라 생긴 것 |
| `mobs` 의 `ctl` 다섯 줄 | 서버 클래스 이름만 다름 |

## 다른 판에서
`vanilla/` 는 1.20.1 의 Mojang 이름으로 컴파일된다. 다른 판은 `Entity.create`·`ResourceLocation`·`RandomSequences` 자리부터 고친다.

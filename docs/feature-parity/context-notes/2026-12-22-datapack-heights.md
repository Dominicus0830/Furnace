# 데이터 팩이 바꾸는 월드 높이(dimension_type) — 2026-12-22

`2026-12-22-datapack-worldgen.md`(바이옴·지형) 뒤를 잇는다. 팩의 `dimension_type/*.json` 과 `dimension/<기본 차원>.json` 의 `type` 을 서버·생성기·저장·클라이언트가 모두 따른다.

## 구조
- `PackDimensionTypes`: 팩의 차원 타입을 읽고(`parse`), 기본 월드가 쓰는 타입을 정하고(`level`), 클라이언트로 보내는 레지스트리에 싣는다(`register`). 못 읽는 타입은 `WorldgenPacks` 가 그 항목만 빼고 콘솔에 알린다.
- 기본 월드의 타입은 상수(`DimensionType.OVERWORLD`)가 아니라 **`DimensionType.byLevelKey(차원 이름)`** 으로 얻는다. "오버월드인가" 는 `==` 가 아니라 `sameLevel` 로 견준다(팩이 있으면 다른 객체다).
- 빛(`ChunkLight` 등)은 24구역 고정 배열에서 월드 높이만큼의 배열로 바뀌었다. 패킷의 섹션 표시는 `LightMarks`(long 배열) — 바닐라 최대 높이 4064 는 256구역이라 long 하나로는 모자란다. 기본 높이에서는 배열 크기와 계산 차례가 전과 같다.

## 높이가 넷이다(섞으면 틀린다)
| 값 | 바닐라 | 여기 |
|---|---|---|
| 월드 높이 | `LevelHeightAccessor` | `levelMinY()`, `LevelHeight`, `FeatureWorldView.min/maxBuildHeight` |
| 생성기가 적은 값(안 자름) | `ChunkGenerator.getMinY/getGenDepth` | `NoiseWorldSource.minY()/genDepth()`, `NoiseSettings.ownMinY/ownHeight` |
| 높이 제공자가 쓰는 값 | `WorldGenerationContext`(바닥은 둘 중 큰 것, 깊이는 둘 중 작은 것) | `contextMinY()/contextDepth()` |
| 실제로 노이즈를 채우는 범위 | `NoiseSettings.clampToHeightAccessor` | `NoiseSettings.minY()/height()`(자른 뒤) |

## 바닐라 대조·함정
- **노이즈 범위 밖에도 바이옴이 있고, 장식 목록이 거기서도 나온다.** 바닐라는 월드 전체 구역의 바이옴을 채우고(`fillBiomesFromNoise`), 청크 장식은 모든 구역의 바이옴에서 고른다. 노이즈 청크의 기후 표는 노이즈 범위 것이라, 월드 바닥이 더 낮으면 표의 자리까지 밀려 점토·이끼·구리가 덜 놓였다(48청크에서 7,876칸 차이, 고친 뒤 1,343칸). 범위가 다르면 쿼트마다 직접 계산한다(`NoiseRouter.useExactClimate`).
- **구조물은 월드의 맨 아래·맨 위 층을 쓰지 않는다**(`ChunkGenerator.getWritableArea`: 바닥 + 1 부터 꼭대기 - 1 까지). 전에는 높이 제한이 없어, 바닥이 0 인 월드에서 폐광이 기반암을 뚫었다. 기본 높이에서도 같은 규칙이고, 구조물 27종 둘레 청크의 결과는 바뀌지 않았다.
- 저장된 빛은 높이가 완전히 같을 때만 쓴다. 하이트맵 값은 바닥에서 센 것이라 바닥이 달라졌으면 다시 센다(바닐라는 저장 값을 그대로 쓴다 — 여기서는 맞는 값을 쓴다).
- mineflayer 봇(prismarine-chunk)은 빛 배열을 8바이트마다 거꾸로 읽어 x 가 2칸쯤 밀려 보인다. 기본 높이도 같으니 서버 결함으로 오해하지 말 것.

## 바닐라 1.21.1 서버와 견준 결과
시드 987654321, ±900 청크 안 무작위 48청크, 구조물 켬. 같은 팩을 넣은 공식 서버의 `.mca` 와 블록 상태까지 견줌.

| 팩 | 똑같은 청크 | 다른 칸 / 공기 아닌 칸 |
|---|---|---|
| 오버월드 타입·노이즈 모두 -128..512 | 26 / 48 | 755 / 2,348,569 (0.03%) |
| 오버월드 타입만 -256..768 | 24 / 48 | 1,343 / 1,561,106 (0.09%) |
| 오버월드 타입만 0..256 | 28 / 48 | 766 / 827,753 (0.09%) |
| 네더 타입만 -64..256 | 34 / 48 | 5,564 / 1,057,500 (0.53%) |
| 네더, 팩 없음 | 34 / 48 | 7,697 / 1,057,708 (0.73%) |

팩이 없는 오버월드는 0.08% 였다(앞 문서). 남은 차이는 이웃 청크를 장식하는 순서와, 바닐라가 생성 뒤 돌린 물 흐름(용암이 흑요석이 됨)에서 온다. 네더는 팩이 없어도 이만큼 다르다(`netherrack_replace_blobs` 는 한 칸 차이가 크게 번진다).

실제 서버(-128..512 팩): 봇으로 접속해 y 500·-100·511 에 블록을 놓고 껐다 켜서 그대로 있는 것, 512 는 거절되는 것, 빛이 이어지는 것을 봤다. 진짜 클라이언트 화면은 보지 않았다.

## 속도(팩 없음, 기본 높이)
한 스레드 CPU 시간, JVM 을 7번씩 번갈아 띄운 최솟값: 청크 하나 빛 계산 799µs → 812µs, 가장자리 편집 400개와 빛 갱신 6.17ms → 6.00ms. JVM 마다의 흔들림(799~843, 812~844)보다 작은 차이다. 생성기는 기본 높이에서 같은 길을 탄다.

## 한계
- `monster_spawn_light_level` 은 고정값·constant·uniform 만 읽는다(다른 분포면 그 타입을 빼고 알린다).
- `dimension/*.json` 안에 타입을 바로 적은 것은 쓰지 않는다(이름만).
- 팩이 더하는 새 차원은 `2026-12-22-datapack-dimensions.md`.

시험: `DatapackHeightsTest`, `TallWorldLightTest`, `MultiWorldTest`.

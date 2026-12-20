# 화로 태우기·굽기 필드와 연료 표 (2026-12-20)

- NMS AbstractFurnaceBlockEntity 의 litTime·litDuration·cookingProgress·cookingTotalTime 은 서버 FurnaceBlockEntity 의 같은 이름 필드로 리다이렉트한다
  (손 대상 `NmsBlockEntityInts.furnace*` — 서버 틱이 태우기·굽기를 도우미 메서드로 나눠 러너 필드 짝 증명(FieldProof)의 "서버 짝이 그 필드를 안 씀"에
  걸리므로 `=> server` 줄을 못 쓴다. 신호기 levels 와 같은 꼴). 서버 틱·load 가 바닐라와 같은 자리에서 값을 바꾸고, litDuration 은 저장되지 않아
  load 때 연료 칸에서 다시 센다(Paper loadAdditional 바이트코드와 같음). 월드 밖 화로는 저장 태그 BurnTime·CookTime·CookTimeTotal 로 읽고 쓰고,
  litDuration 만 담을 곳이 없어 UnsupportedNmsCall.
- dataAccess(창 숫자 4칸)는 NmsFurnaceData 보기 — Paper 익명 클래스 $1 과 같은 번호(0 litTime, 1 litDuration, 2 cookingProgress, 3 cookingTotalTime),
  범위 밖 get 은 0, set 은 무시, 개수 4. 블록 엔티티마다 같은 객체.
- fuelCache 는 Paper 도 처음 null 인 늦은 캐시라 명세 값 `null` 로 두면 Paper getFuel 몸통이 바닐라 연료 표를 짠다. 손 조각 클래스의 정적 늦은 캐시는
  BodyCopies.defaultInitialized 가 "쓰는 메서드가 모두 Paper 안에서 불림"을 요구해(invalidateCache 는 아무도 안 부름) 죽은 것으로 보므로 명세 값이 필요하다.
- 남김: recipesUsed(공개 final Object2IntOpenHashMap — fastutil 내부 배열을 바로 쓰는 반복자 때문에 살아 있는 보기를 하위 클래스로 만들기 어렵다),
  quickCheck(요리법 캐시, getTotalCookTime 하나), 화로 창 생성자(창 갈래).
- 시험: FurnaceShellTest(ShimFurnaceProbe) — Bukkit Furnace 로 쓴 값이 NMS 보기에, NMS 창 숫자 칸으로 쓴 값이 Bukkit 에 보이는지, 연료 표 값.

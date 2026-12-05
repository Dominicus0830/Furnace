# 블록 감싸개 필드 3차·레코드 shim 완화 (2026-12-05)

## 레코드 shim 완화(BodyCopies)
- 손 shim 이 바닐라 레코드를 평범한 final 클래스(상위 Object)로 쓴 곳(DimensionType·ConfiguredFeature·PlacedFeature·Enchantment·
  Biome$ClimateSettings·WorldDataConfiguration·RegistrationInfo·ServerLinks)은 "상속 사슬이 Paper 와 다름"으로 그 클래스를 적는 몸통이 모두
  죽었다(뿌리 약 680). 검증기가 실제로 거절하는 것은 두 경우뿐이라 그것만 막는다:
  - 그 클래스 생성자의 `invokespecial java/lang/Record.<init>`(shim 상위가 Record 가 아니면 거절).
  - 한 몸통에 `java/lang/Record` 와 느슨한 레코드 이름이 함께 적힐 때(형식은 서술자·프레임·형 변환에서만 오므로 둘이 같이 적혀야 견준다).
- 결과: 몸통 복사 메서드 16,341 → 16,453, 정적 값 5,567 → 5,642, 껍데기 로드·초기화 오류 0, 레지스트리 정답기 완전 35 → 42.

## 블록 정의 인자 필드(block-core2.spec·kinds.spec 의 `=>` 줄)
- 색(깃발·침대·카펫·색유리·색유리판·셜커 상자 — 색 없는 셜커 상자는 null), 감염 블록 숙주, 콘크리트 가루, 죽은 산호 넷, 덫줄 갈고리, 후렴 꽃 줄기,
  솔질 블록, 계단 base(`base_state/Name` — blockParam 이 `/` 로 묶음 안을 본다), 버튼 누름 시간, 무게 압력판 최대 무게, 명령 블록 automatic,
  모닥불 입자·피해, 횃불 입자, 균류·거대 버섯 지형지물 열쇠, 줄기 열매·붙은 줄기·씨앗 열쇠.
- 생성자 상수(Paper 바이트코드로 확인): 레일 isStraight(rail 만 거짓), 불 피해(불 1·영혼 불 2), 자라는 덩굴 머리 확률(다시마 0.14·나머지 0.1),
  scheduleFluidTicks(다시마·다시마 줄기만 참), 상자 블록 엔티티 공급자(서버 블록 엔티티 종류).
- FireBlock.igniteOdds·burnOdds: 서버 fire 표(새 API `blockFireOdds`). 읽기 전용 맵 — 플러그인의 setFlammable 은 서버 불에 닿지 않아
  조용히 다른 맵에 적히지 않게 던진다.
- 남은 것: BlockSetType·WoodType·SkullBlock$Type·WeatheringCopper$WeatherState·Biome$Precipitation 형식 필드(호환 계층에 컴파일 형식이
  없어 `ref` 틀부터), DropExperienceBlock xpRange(IntProvider 묶음 값).

## 숫자(실측)
- 몸통 복사 메서드 16,453 → 16,491(필드 리다이렉트 1,620 → 1,679). 생성자 쓰기는 여전히 막힘(블록 생성은 Paper 도 플러그인 때 던진다).
- 정답기(블록 상태·모양·레지스트리·상태 정의·엔티티) 다름 0. NmsBlockFieldsTest 8개 통과.

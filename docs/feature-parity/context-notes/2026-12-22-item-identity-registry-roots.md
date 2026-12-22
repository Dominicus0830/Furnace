# 아이템 스택 정체·등록표 뿌리 채우기에서 배운 것 (2026-12-22)

- **"막힌 수" 만 보면 실행 때 던지는 것을 놓친다.** 몸통이 살아난 `ItemStack.getTooltipLines` 는 실제로 불러 보니 ① 손 `ItemEnchantments` 가 `TooltipProvider` 를 구현하지 않아 형 변환 실패, ② `Item.requiredFeatures` 가 던짐으로 두 번 막혔다. 새로 살린 큰 몸통은 전체 껍데기 시험(probe)에서 한 번은 부른다.
- **손 shim 에 빠진 인터페이스는 합치기(`ShellMerge.missingInterfaces`)가 더한다.** Paper 클래스가 직접 구현하는 `net.minecraft` 인터페이스가 껍데기 세계에 있고 추상 메서드가 모두 있을 때만. 제네릭 인터페이스는 안 넣는다(보고서 "interface not added"). 손으로 `implements` 를 적을 필요가 없다 — 얇은 껍데기에 없는 인터페이스를 손 코드에 적으면 컴파일도 안 된다.
- **1.21.1 의 가방 아이템은 요구 기능이 없다.** `Items` 등록 바이트코드에 `Item.Properties.requiredFeatures` 호출이 하나도 없고 `BundleItem` 도 플래그를 안 본다. 플래그 `minecraft:bundle` 은 내장 데이터팩(제작법)만 켠다. 서버 창·사용·설명 글의 검사를 지웠다.
- 플러그인이 만든 `MappedRegistry` 는 얼리기 전까지 손잡이에 값이 안 묶인다(`Holder.Reference.value()` 가 "Trying to access unbound value"). 바닐라 그대로다.
- `StructureTemplate.save` 는 만든이(author)를 저장하지 않는다(필드와 접근자만 있다).
- ref 줄로 쓴 열거형은 상수도 멤버로 적어야 손 코드에서 보인다.

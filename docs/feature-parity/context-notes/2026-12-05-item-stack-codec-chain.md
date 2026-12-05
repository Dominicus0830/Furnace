# 아이템 스택 CODEC — 필드 사슬(@NmsFieldChain) (12-05)

## 막힘
Paper ItemStack.CODEC·OPTIONAL_CODEC 의 components 읽기 람다(`s -> s.components.asPatch()`)가 손 ItemStack 에 없는 필드
`components:PatchedDataComponentMap` 을 읽어, CODEC 조각과 그것에 기대는 save·saveOptional·parse·parseOptional 이 막혀 있었다.
리다이렉트(스냅숏 PatchedDataComponentMap)는 asPatch 가 DataComponentPatch 손 shim(SNBT 지도) 때문에 복사되지 않고, 쓰기는 사라지므로 안 된다.

## 방법
`@NmsFieldChain("필드:서술자|이름서술자")` 를 단 손 메서드가 "그 필드를 읽고 곧바로 그 메서드 하나를 부르기"와 같은 값을 준다고 적는다.
BodyCopies 는 손 shim 에 없는 필드를 읽고 바로(프레임 없이) 그 메서드를 부르는 두 명령을 손 메서드 부름 하나로 바꾼다. 인자 없는 메서드·같은 반환형만,
그 필드를 다른 데 쓰는 몸통은 여전히 막힌다. 손 ItemStack.furnaceComponentsAsPatch(빈 스택도 들고 있는 패치 그대로 — getComponentsPatch 는 빈 스택이면 EMPTY 라 다름).

## 숫자·증명
사슬 4곳, 메서드 17,129 → 17,184. RegistryOracleTest: 돌 32·손상·수리 비용 단 다이아몬드 검·최대 묶음 수 지운 철 곡괭이·빈 스택의
saveOptional SNBT 가 바닐라와 같고, 바닐라 SNBT 를 parseOptional 해 다시 써도 같다.

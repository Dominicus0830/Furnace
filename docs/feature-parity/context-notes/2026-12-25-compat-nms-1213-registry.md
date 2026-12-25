# 1.21.3 레지스트리·높이 질의 모양(compat-nms 1단계)

1.21.2 에서 레지스트리 쪽 이름이 한꺼번에 바뀌었다. 이름은 같은데 뜻이 달라진 것이 있어 컴파일이 되어도 틀릴 수 있다.

| 1.21.1 | 1.21.3 | 조심할 것 |
|---|---|---|
| `Registry.get(key)` → 값 | `getValue(key)` | `get(key)` 는 이제 `Optional<Holder.Reference>` 다. `Object` 로 받거나 `==` 로 견주는 곳은 컴파일러가 못 잡는다 |
| `getHolder` | `get` | |
| `registryOrThrow`·`registry` | `lookupOrThrow`·`lookup` | `Registry` 자체가 `HolderLookup.RegistryLookup` 이라 `asLookup()` 이 없다 |
| `holders()`·`getTagNames()` | `listElements()`·`listTagIds()` | |
| `Provider.listRegistries()`(열쇠) | `listRegistryKeys()` | `listRegistries()` 는 이제 레지스트리 스트림이다 |
| `bindTags`·`resetTags` | `WritableRegistry.bindTag`, `Registry.prepareTagReload(...).apply()` | |
| `getMaxBuildHeight()`(끝 뺌) | `getMaxY()`(끝 포함) | 하나 작다 |
| `getMaxSection()`(끝 뺌) | `getMaxSectionY()`(끝 포함) | 하나 작다 |

- **문자열로 부르는 곳.** `"getHolder"` 처럼 이름을 문자열로 적은 반사 코드는 컴파일러가 못 잡는다. `NmsMenuInner` 한 곳을 고쳤다.
- **`moonrise$getMaxSection`.** Paper 1.21.1 도 끝을 포함한 값(보통 월드 19)인데 1.21.1 shim 은 20 을 돌려줬고 시험도 20 을 적어 뒀다. 1.21.3 에는 `CollisionLevel` 자체가 없어 지웠다. 1.21.1 은 기준 브랜치에서 따로 고친다.
- **일부러 다르게 둔 것.** 서버 레지스트리에서 받은 `HolderSet.Named` 는 언제나 지금 태그 내용을 보여 준다. 바닐라 1.21.3 은 `/reload` 뒤 새 `Named` 를 만들고, 붙들고 있던 옛 객체는 옛 내용으로 남기도 한다. 옛 내용을 붙들어야만 되는 플러그인은 없다고 보고 1.21.1 때 방식을 유지했다.
- **태그 다시 묶기는 바이옴만.** `bindTag` 는 늦게 등록하는 바이옴 레지스트리에서만 받는다. 다른 서버 레지스트리의 태그는 서버가 주인이다.

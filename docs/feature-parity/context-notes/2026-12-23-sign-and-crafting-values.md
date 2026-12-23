# 표지판 줄·제작 재료 세기 (2026-12-23)

- `CraftingInput.stackedContents()` 는 Paper 처럼 생성자에서 만들지 않고 처음 물을 때 만든다. 서버 제작 경로가 입력을 자주 만들어서다. `ShapelessRecipe.matches` 가 이 값을 쓴다.
- `CraftSign.sanitizeLines` 와 `CraftComplexRecipe(key, result, recipe)` 생성자를 더해 `SignBlockEntity.setMessages`·`CustomRecipe.toBukkitRecipe` 몸통이 살아났다.
- 남긴 것: `ChestMenu`·`MerchantMenu` 의 `getBukkitView` 는 `CraftInventoryDoubleChest(CompoundContainer)`·`CraftInventoryMerchant(Merchant, MerchantContainer)` 생성자가 필요한데 두 형이 생성되는 껍데기라 손 코드에서 이름을 적을 수 없다.

# org.bukkit.inventory.meta.trim.TrimPattern

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## description()Lnet/kyori/adventure/text/Component;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.trim.CraftTrimPattern`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/trim/CraftTrimPattern.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/armortrim/TrimPattern.description()Lnet/minecraft/network/chat/Component;` — 클래스 없음

```
0: aload_0
1: getfield      #122                // Field handle:Lnet/minecraft/world/item/armortrim/TrimPattern;
4: invokevirtual #163                // Method net/minecraft/world/item/armortrim/TrimPattern.description:()Lnet/minecraft/network/chat/Component;
7: invokestatic  #185                // Method io/papermc/paper/adventure/PaperAdventure.asAdventure:(Lnet/minecraft/network/chat/Component;)Lnet/kyori/adventure/text/Component;
10: areturn
```


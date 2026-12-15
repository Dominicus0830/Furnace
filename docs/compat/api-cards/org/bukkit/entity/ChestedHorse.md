# org.bukkit.entity.ChestedHorse

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isCarryingChest()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChestedHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChestedHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractChestedHorse.hasChest()Z` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractChestedHorse;
4: invokevirtual #32                 // Method net/minecraft/world/entity/animal/horse/AbstractChestedHorse.hasChest:()Z
7: ireturn
```

## setCarryingChest(Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChestedHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChestedHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractChestedHorse.setChest(Z)V` — 없음
  - `net/minecraft/world/entity/animal/horse/AbstractChestedHorse.createInventory()V` — 없음

```
0: iload_1
1: aload_0
2: invokevirtual #36                 // Method isCarryingChest:()Z
5: if_icmpne     9
8: return
9: aload_0
10: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractChestedHorse;
13: iload_1
14: invokevirtual #39                 // Method net/minecraft/world/entity/animal/horse/AbstractChestedHorse.setChest:(Z)V
17: aload_0
18: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractChestedHorse;
21: invokevirtual #43                 // Method net/minecraft/world/entity/animal/horse/AbstractChestedHorse.createInventory:()V
24: return
```


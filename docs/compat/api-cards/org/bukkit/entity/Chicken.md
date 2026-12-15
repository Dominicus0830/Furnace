# org.bukkit.entity.Chicken

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getEggLayTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChicken`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChicken.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Chicken;
4: getfield      #49                 // Field net/minecraft/world/entity/animal/Chicken.eggTime:I
7: ireturn
```

## isChickenJockey()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChicken`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChicken.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Chicken.isChickenJockey()Z` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Chicken;
4: invokevirtual #37                 // Method net/minecraft/world/entity/animal/Chicken.isChickenJockey:()Z
7: ireturn
```

## setEggLayTime(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChicken`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChicken.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Chicken;
4: iload_1
5: putfield      #49                 // Field net/minecraft/world/entity/animal/Chicken.eggTime:I
8: return
```

## setIsChickenJockey(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftChicken`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftChicken.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Chicken.setChickenJockey(Z)V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Chicken;
4: iload_1
5: invokevirtual #42                 // Method net/minecraft/world/entity/animal/Chicken.setChickenJockey:(Z)V
8: return
```


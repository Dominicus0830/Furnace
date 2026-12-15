# org.bukkit.entity.PiglinAbstract

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getConversionTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method isConverting:()Z
4: ldc           #41                 // String Entity not converting
6: invokestatic  #47                 // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
9: aload_0
10: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
13: getfield      #51                 // Field net/minecraft/world/entity/monster/piglin/AbstractPiglin.timeInOverworld:I
16: ireturn
```

## isBaby()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.isBaby()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
4: invokevirtual #58                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.isBaby:()Z
7: ireturn
```

## isConverting()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.isConverting()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
4: invokevirtual #55                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.isConverting:()Z
7: ireturn
```

## isImmuneToZombification()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.isImmuneToZombification()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
4: invokevirtual #28                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.isImmuneToZombification:()Z
7: ireturn
```

## setBaby(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.setBaby(Z)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
4: iload_1
5: invokevirtual #61                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.setBaby:(Z)V
8: return
```

## setConversionTime(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.setImmuneToZombification(Z)V` — 없음

```
0: iload_1
1: ifge          23
4: aload_0
5: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
8: iconst_m1
9: putfield      #51                 // Field net/minecraft/world/entity/monster/piglin/AbstractPiglin.timeInOverworld:I
12: aload_0
13: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
16: iconst_0
17: invokevirtual #32                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.setImmuneToZombification:(Z)V
20: goto          31
23: aload_0
24: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
27: iload_1
28: putfield      #51                 // Field net/minecraft/world/entity/monster/piglin/AbstractPiglin.timeInOverworld:I
31: return
```

## setImmuneToZombification(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglinAbstract`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglinAbstract.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/AbstractPiglin.setImmuneToZombification(Z)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;
4: iload_1
5: invokevirtual #32                 // Method net/minecraft/world/entity/monster/piglin/AbstractPiglin.setImmuneToZombification:(Z)V
8: return
```


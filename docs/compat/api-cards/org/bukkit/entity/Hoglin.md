# org.bukkit.entity.Hoglin

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getConversionTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #46                 // Method isConverting:()Z
4: ldc           #48                 // String Entity not converting
6: invokestatic  #54                 // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
9: aload_0
10: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
13: getfield      #58                 // Field net/minecraft/world/entity/monster/hoglin/Hoglin.timeInOverworld:I
16: ireturn
```

## isAbleToBeHunted()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
4: getfield      #40                 // Field net/minecraft/world/entity/monster/hoglin/Hoglin.cannotBeHunted:Z
7: ireturn
```

## isConverting()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/hoglin/Hoglin.isConverting()Z` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
4: invokevirtual #62                 // Method net/minecraft/world/entity/monster/hoglin/Hoglin.isConverting:()Z
7: ireturn
```

## isImmuneToZombification()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/hoglin/Hoglin.isImmuneToZombification()Z` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
4: invokevirtual #30                 // Method net/minecraft/world/entity/monster/hoglin/Hoglin.isImmuneToZombification:()Z
7: ireturn
```

## setConversionTime(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/hoglin/Hoglin.setImmuneToZombification(Z)V` — 없음

```
0: iload_1
1: ifge          23
4: aload_0
5: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
8: iconst_m1
9: putfield      #58                 // Field net/minecraft/world/entity/monster/hoglin/Hoglin.timeInOverworld:I
12: aload_0
13: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
16: iconst_0
17: invokevirtual #34                 // Method net/minecraft/world/entity/monster/hoglin/Hoglin.setImmuneToZombification:(Z)V
20: goto          31
23: aload_0
24: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
27: iload_1
28: putfield      #58                 // Field net/minecraft/world/entity/monster/hoglin/Hoglin.timeInOverworld:I
31: return
```

## setImmuneToZombification(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/hoglin/Hoglin.setImmuneToZombification(Z)V` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
4: iload_1
5: invokevirtual #34                 // Method net/minecraft/world/entity/monster/hoglin/Hoglin.setImmuneToZombification:(Z)V
8: return
```

## setIsAbleToBeHunted(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHoglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHoglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/hoglin/Hoglin;
4: iload_1
5: putfield      #40                 // Field net/minecraft/world/entity/monster/hoglin/Hoglin.cannotBeHunted:Z
8: return
```


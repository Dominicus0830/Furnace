# org.bukkit.entity.Bat

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getTargetLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/ambient/Bat.level()Lnet/minecraft/world/level/Level;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/ambient/Bat;
4: getfield      #51                 // Field net/minecraft/world/entity/ambient/Bat.targetPosition:Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_1
9: ifnonnull     14
12: aconst_null
13: areturn
14: aload_0
15: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/ambient/Bat;
18: invokevirtual #57                 // Method net/minecraft/world/entity/ambient/Bat.level:()Lnet/minecraft/world/level/Level;
21: aload_1
22: invokestatic  #63                 // Method io/papermc/paper/util/MCUtil.toLocation:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/Location;
25: areturn
```

## isAwake()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/ambient/Bat.isResting()Z` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/ambient/Bat;
4: invokevirtual #38                 // Method net/minecraft/world/entity/ambient/Bat.isResting:()Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ireturn
```

## setAwake(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/ambient/Bat.setResting(Z)V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/ambient/Bat;
4: iload_1
5: ifne          12
8: iconst_1
9: goto          13
12: iconst_0
13: invokevirtual #43                 // Method net/minecraft/world/entity/ambient/Bat.setResting:(Z)V
16: return
```

## setTargetLocation(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBat.java`
- 부르는 NMS 메서드: 없음

```
0: aconst_null
1: astore_2
2: aload_1
3: ifnull        11
6: aload_1
7: invokestatic  #70                 // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
10: astore_2
11: aload_0
12: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/ambient/Bat;
15: aload_2
16: putfield      #51                 // Field net/minecraft/world/entity/ambient/Bat.targetPosition:Lnet/minecraft/core/BlockPos;
19: return
```


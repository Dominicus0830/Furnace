# org.bukkit.entity.WanderingTrader

빠진 추상 멤버 8개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canDrinkMilk()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: getfield      #55                 // Field net/minecraft/world/entity/npc/WanderingTrader.canDrinkMilk:Z
7: ireturn
```

## canDrinkPotion()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: getfield      #49                 // Field net/minecraft/world/entity/npc/WanderingTrader.canDrinkPotion:Z
7: ireturn
```

## getDespawnDelay()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/WanderingTrader.getDespawnDelay()I` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: invokevirtual #37                 // Method net/minecraft/world/entity/npc/WanderingTrader.getDespawnDelay:()I
7: ireturn
```

## getWanderingTowards()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/WanderingTrader.getWanderTarget()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/entity/npc/WanderingTrader.level()Lnet/minecraft/world/level/Level;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: invokevirtual #61                 // Method net/minecraft/world/entity/npc/WanderingTrader.getWanderTarget:()Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_1
9: ifnonnull     14
12: aconst_null
13: areturn
14: aload_0
15: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
18: invokevirtual #67                 // Method net/minecraft/world/entity/npc/WanderingTrader.level:()Lnet/minecraft/world/level/Level;
21: aload_1
22: invokestatic  #73                 // Method io/papermc/paper/util/MCUtil.toLocation:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/Location;
25: areturn
```

## setCanDrinkMilk(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: iload_1
5: putfield      #55                 // Field net/minecraft/world/entity/npc/WanderingTrader.canDrinkMilk:Z
8: return
```

## setCanDrinkPotion(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: iload_1
5: putfield      #49                 // Field net/minecraft/world/entity/npc/WanderingTrader.canDrinkPotion:Z
8: return
```

## setDespawnDelay(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/WanderingTrader.setDespawnDelay(I)V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
4: iload_1
5: invokevirtual #41                 // Method net/minecraft/world/entity/npc/WanderingTrader.setDespawnDelay:(I)V
8: return
```

## setWanderingTowards(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWanderingTrader`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWanderingTrader.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/WanderingTrader.setWanderTarget(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aconst_null
1: astore_2
2: aload_1
3: ifnull        11
6: aload_1
7: invokestatic  #81                 // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
10: astore_2
11: aload_0
12: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/WanderingTrader;
15: aload_2
16: invokevirtual #85                 // Method net/minecraft/world/entity/npc/WanderingTrader.setWanderTarget:(Lnet/minecraft/core/BlockPos;)V
19: return
```


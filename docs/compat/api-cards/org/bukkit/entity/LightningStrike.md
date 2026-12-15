# org.bukkit.entity.LightningStrike

빠진 추상 멤버 11개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCausingEntity()Lorg/bukkit/entity/Entity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LightningBolt.getCause()Lnet/minecraft/server/level/ServerPlayer;` — 없음
  - `net/minecraft/server/level/ServerPlayer.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftPlayer;` — 구현

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: invokevirtual #69                 // Method net/minecraft/world/entity/LightningBolt.getCause:()Lnet/minecraft/server/level/ServerPlayer;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          20
16: aload_1
17: invokevirtual #75                 // Method net/minecraft/server/level/ServerPlayer.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftPlayer;
20: areturn
```

## getCausingPlayer()Lorg/bukkit/entity/Player;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LightningBolt.getCause()Lnet/minecraft/server/level/ServerPlayer;` — 없음
  - `net/minecraft/server/level/ServerPlayer.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftPlayer;` — 구현

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: invokevirtual #69                 // Method net/minecraft/world/entity/LightningBolt.getCause:()Lnet/minecraft/server/level/ServerPlayer;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: invokevirtual #75                 // Method net/minecraft/server/level/ServerPlayer.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftPlayer;
16: goto          20
19: aconst_null
20: areturn
```

## getFlashCount()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: getfield      #55                 // Field net/minecraft/world/entity/LightningBolt.flashes:I
7: ireturn
```

## getFlashes()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: getfield      #55                 // Field net/minecraft/world/entity/LightningBolt.flashes:I
7: ireturn
```

## getLifeTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: getfield      #61                 // Field net/minecraft/world/entity/LightningBolt.life:I
7: ireturn
```

## isEffect()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: getfield      #49                 // Field net/minecraft/world/entity/LightningBolt.isEffect:Z
7: ireturn
```

## setCausingPlayer(Lorg/bukkit/entity/Player;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LightningBolt.setCause(Lnet/minecraft/server/level/ServerPlayer;)V` — 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: aload_1
5: ifnull        18
8: aload_1
9: checkcast     #83                 // class org/bukkit/craftbukkit/entity/CraftPlayer
12: invokevirtual #85                 // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
15: goto          19
18: aconst_null
19: invokevirtual #89                 // Method net/minecraft/world/entity/LightningBolt.setCause:(Lnet/minecraft/server/level/ServerPlayer;)V
22: return
```

## setFlashCount(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #102                // String Flashes has to be a positive number!
11: invokestatic  #108                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
18: iload_1
19: putfield      #55                 // Field net/minecraft/world/entity/LightningBolt.flashes:I
22: return
```

## setFlashes(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: iload_1
5: putfield      #55                 // Field net/minecraft/world/entity/LightningBolt.flashes:I
8: return
```

## setLifeTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/LightningBolt;
4: iload_1
5: putfield      #61                 // Field net/minecraft/world/entity/LightningBolt.life:I
8: return
```

## spigot()Lorg/bukkit/entity/LightningStrike$Spigot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLightningStrike`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLightningStrike.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #32                 // Field spigot:Lorg/bukkit/entity/LightningStrike$Spigot;
4: areturn
```


# org.bukkit.entity.Wither

빠진 추상 멤버 10개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canTravelThroughPortals()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.canUsePortal(Z)Z` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: iconst_0
5: invokevirtual #130                // Method net/minecraft/world/entity/boss/wither/WitherBoss.canUsePortal:(Z)Z
8: ireturn
```

## enterInvulnerabilityPhase()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.makeInvulnerable()V` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: invokevirtual #141                // Method net/minecraft/world/entity/boss/wither/WitherBoss.makeInvulnerable:()V
7: return
```

## getInvulnerabilityTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.getInvulnerableTicks()I` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: invokevirtual #112                // Method net/minecraft/world/entity/boss/wither/WitherBoss.getInvulnerableTicks:()I
7: ireturn
```

## getInvulnerableTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.getInvulnerableTicks()I` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: invokevirtual #112                // Method net/minecraft/world/entity/boss/wither/WitherBoss.getInvulnerableTicks:()I
7: ireturn
```

## getTarget(Lorg/bukkit/entity/Wither$Head;)Lorg/bukkit/entity/LivingEntity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.getAlternativeTarget(I)I` — 없음
  - `net/minecraft/world/entity/boss/wither/WitherBoss.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.getEntity(I)Lnet/minecraft/world/entity/Entity;` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #58                 // String head cannot be null
11: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
18: aload_1
19: invokevirtual #75                 // Method org/bukkit/entity/Wither$Head.ordinal:()I
22: invokevirtual #91                 // Method net/minecraft/world/entity/boss/wither/WitherBoss.getAlternativeTarget:(I)I
25: istore_2
26: iload_2
27: ifne          32
30: aconst_null
31: areturn
32: aload_0
33: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
36: invokevirtual #95                 // Method net/minecraft/world/entity/boss/wither/WitherBoss.level:()Lnet/minecraft/world/level/Level;
39: iload_2
40: invokevirtual #101                // Method net/minecraft/world/level/Level.getEntity:(I)Lnet/minecraft/world/entity/Entity;
43: astore_3
44: aload_3
45: ifnull        58
48: aload_3
49: invokevirtual #107                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
52: checkcast     #66                 // class org/bukkit/entity/LivingEntity
55: goto          59
58: aconst_null
59: areturn
```

## isCharged()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.isPowered()Z` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: invokevirtual #125                // Method net/minecraft/world/entity/boss/wither/WitherBoss.isPowered:()Z
7: ireturn
```

## setCanTravelThroughPortals(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.setCanTravelThroughPortals(Z)V` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: iload_1
5: invokevirtual #134                // Method net/minecraft/world/entity/boss/wither/WitherBoss.setCanTravelThroughPortals:(Z)V
8: return
```

## setInvulnerabilityTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.setInvulnerableTicks(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #116                // String ticks must be >=0
11: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
18: iload_1
19: invokevirtual #119                // Method net/minecraft/world/entity/boss/wither/WitherBoss.setInvulnerableTicks:(I)V
22: return
```

## setInvulnerableTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.setInvulnerableTicks(I)V` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
4: iload_1
5: invokevirtual #119                // Method net/minecraft/world/entity/boss/wither/WitherBoss.setInvulnerableTicks:(I)V
8: return
```

## setTarget(Lorg/bukkit/entity/Wither$Head;Lorg/bukkit/entity/LivingEntity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWither`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWither.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/wither/WitherBoss.setAlternativeTarget(II)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #58                 // String head cannot be null
11: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_2
15: ifnull        27
18: aload_2
19: invokeinterface #70,  1           // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
24: goto          28
27: iconst_0
28: istore_3
29: aload_0
30: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/boss/wither/WitherBoss;
33: aload_1
34: invokevirtual #75                 // Method org/bukkit/entity/Wither$Head.ordinal:()I
37: iload_3
38: invokevirtual #79                 // Method net/minecraft/world/entity/boss/wither/WitherBoss.setAlternativeTarget:(II)V
41: return
```


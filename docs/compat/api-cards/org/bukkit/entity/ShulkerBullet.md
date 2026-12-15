# org.bukkit.entity.ShulkerBullet

빠진 추상 멤버 8개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCurrentMovementDirection()Lorg/bukkit/block/BlockFace;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: getfield      #98                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.currentMoveDirection:Lnet/minecraft/core/Direction;
7: astore_1
8: aload_1
9: ifnonnull     14
12: aconst_null
13: areturn
14: aload_1
15: invokestatic  #106                // Method org/bukkit/craftbukkit/block/CraftBlock.notchToBlockFace:(Lnet/minecraft/core/Direction;)Lorg/bukkit/block/BlockFace;
18: areturn
```

## getFlightSteps()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: getfield      #121                // Field net/minecraft/world/entity/projectile/ShulkerBullet.flightSteps:I
7: ireturn
```

## getTarget()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ShulkerBullet.getTarget()Lnet/minecraft/world/entity/Entity;` — 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: invokevirtual #29                 // Method net/minecraft/world/entity/projectile/ShulkerBullet.getTarget:()Lnet/minecraft/world/entity/Entity;
7: ifnull        23
10: aload_0
11: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
14: invokevirtual #29                 // Method net/minecraft/world/entity/projectile/ShulkerBullet.getTarget:()Lnet/minecraft/world/entity/Entity;
17: invokevirtual #35                 // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
20: goto          24
23: aconst_null
24: areturn
```

## getTargetDelta()Lorg/bukkit/util/Vector;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: astore_1
5: new           #64                 // class org/bukkit/util/Vector
8: dup
9: aload_1
10: getfield      #68                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaX:D
13: aload_1
14: getfield      #71                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaY:D
17: aload_1
18: getfield      #74                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaZ:D
21: invokespecial #77                 // Method org/bukkit/util/Vector."<init>":(DDD)V
24: areturn
```

## setCurrentMovementDirection(Lorg/bukkit/block/BlockFace;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: aload_1
5: invokestatic  #113                // Method org/bukkit/craftbukkit/block/CraftBlock.blockFaceToNotch:(Lorg/bukkit/block/BlockFace;)Lnet/minecraft/core/Direction;
8: putfield      #98                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.currentMoveDirection:Lnet/minecraft/core/Direction;
11: return
```

## setFlightSteps(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: iload_1
5: putfield      #121                // Field net/minecraft/world/entity/projectile/ShulkerBullet.flightSteps:I
8: return
```

## setTarget(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ShulkerBullet.setTarget(Lnet/minecraft/world/entity/Entity;)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: getfield      #43                 // Field net/minecraft/world/entity/Entity.generation:Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #45                 // String Cannot set target during world generation
17: invokestatic  #51                 // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
20: aload_0
21: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
24: aload_1
25: ifnonnull     32
28: aconst_null
29: goto          39
32: aload_1
33: checkcast     #53                 // class org/bukkit/craftbukkit/entity/CraftEntity
36: invokevirtual #55                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
39: invokevirtual #58                 // Method net/minecraft/world/entity/projectile/ShulkerBullet.setTarget:(Lnet/minecraft/world/entity/Entity;)V
42: return
```

## setTargetDelta(Lorg/bukkit/util/Vector;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulkerBullet`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulkerBullet.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ShulkerBullet;
4: astore_2
5: aload_2
6: aload_1
7: invokevirtual #84                 // Method org/bukkit/util/Vector.getX:()D
10: putfield      #68                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaX:D
13: aload_2
14: aload_1
15: invokevirtual #87                 // Method org/bukkit/util/Vector.getY:()D
18: putfield      #71                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaY:D
21: aload_2
22: aload_1
23: invokevirtual #90                 // Method org/bukkit/util/Vector.getZ:()D
26: putfield      #74                 // Field net/minecraft/world/entity/projectile/ShulkerBullet.targetDeltaZ:D
29: return
```


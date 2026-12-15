# org.bukkit.entity.Fireball

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAcceleration()Lorg/bukkit/util/Vector;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractHurtingProjectile.getDeltaMovement()Lnet/minecraft/world/phys/Vec3;` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractHurtingProjectile;
4: invokevirtual #115                // Method net/minecraft/world/entity/projectile/AbstractHurtingProjectile.getDeltaMovement:()Lnet/minecraft/world/phys/Vec3;
7: astore_1
8: new           #57                 // class org/bukkit/util/Vector
11: dup
12: aload_1
13: getfield      #119                // Field net/minecraft/world/phys/Vec3.x:D
16: aload_1
17: getfield      #122                // Field net/minecraft/world/phys/Vec3.y:D
20: aload_1
21: getfield      #125                // Field net/minecraft/world/phys/Vec3.z:D
24: invokespecial #126                // Method org/bukkit/util/Vector."<init>":(DDD)V
27: areturn
```

## getDirection()Lorg/bukkit/util/Vector;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getAcceleration:()Lorg/bukkit/util/Vector;
4: areturn
```

## getPower()Lorg/bukkit/util/Vector;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getAcceleration:()Lorg/bukkit/util/Vector;
4: areturn
```

## setAcceleration(Lorg/bukkit/util/Vector;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/Vec3.<init>(DDD)V` — 구현
  - `net/minecraft/world/entity/projectile/AbstractHurtingProjectile.assignDirectionalMovement(Lnet/minecraft/world/phys/Vec3;D)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #88                 // String Vector acceleration cannot be null
11: invokestatic  #55                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractHurtingProjectile;
18: new           #90                 // class net/minecraft/world/phys/Vec3
21: dup
22: aload_1
23: invokevirtual #93                 // Method org/bukkit/util/Vector.getX:()D
26: aload_1
27: invokevirtual #96                 // Method org/bukkit/util/Vector.getY:()D
30: aload_1
31: invokevirtual #99                 // Method org/bukkit/util/Vector.getZ:()D
34: invokespecial #102                // Method net/minecraft/world/phys/Vec3."<init>":(DDD)V
37: aload_1
38: invokevirtual #79                 // Method org/bukkit/util/Vector.length:()D
41: invokevirtual #106                // Method net/minecraft/world/entity/projectile/AbstractHurtingProjectile.assignDirectionalMovement:(Lnet/minecraft/world/phys/Vec3;D)V
44: aload_0
45: invokevirtual #110                // Method update:()V
48: return
```

## setDirection(Lorg/bukkit/util/Vector;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #49                 // String Vector direction cannot be null
11: invokestatic  #55                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #60                 // Method org/bukkit/util/Vector.isZero:()Z
18: ifeq          32
21: aload_0
22: aload_1
23: invokevirtual #63                 // Method setVelocity:(Lorg/bukkit/util/Vector;)V
26: aload_0
27: aload_1
28: invokevirtual #66                 // Method setAcceleration:(Lorg/bukkit/util/Vector;)V
31: return
32: aload_1
33: invokevirtual #69                 // Method org/bukkit/util/Vector.clone:()Lorg/bukkit/util/Vector;
36: invokevirtual #72                 // Method org/bukkit/util/Vector.normalize:()Lorg/bukkit/util/Vector;
39: astore_1
40: aload_0
41: aload_1
42: invokevirtual #69                 // Method org/bukkit/util/Vector.clone:()Lorg/bukkit/util/Vector;
45: aload_0
46: invokevirtual #75                 // Method getVelocity:()Lorg/bukkit/util/Vector;
49: invokevirtual #79                 // Method org/bukkit/util/Vector.length:()D
52: invokevirtual #83                 // Method org/bukkit/util/Vector.multiply:(D)Lorg/bukkit/util/Vector;
55: invokevirtual #63                 // Method setVelocity:(Lorg/bukkit/util/Vector;)V
58: aload_0
59: aload_1
60: aload_0
61: invokevirtual #45                 // Method getAcceleration:()Lorg/bukkit/util/Vector;
64: invokevirtual #79                 // Method org/bukkit/util/Vector.length:()D
67: invokevirtual #83                 // Method org/bukkit/util/Vector.multiply:(D)Lorg/bukkit/util/Vector;
70: invokevirtual #66                 // Method setAcceleration:(Lorg/bukkit/util/Vector;)V
73: return
```

## setPower(Lorg/bukkit/util/Vector;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFireball.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #66                 // Method setAcceleration:(Lorg/bukkit/util/Vector;)V
5: return
```


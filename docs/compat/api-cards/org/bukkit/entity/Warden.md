# org.bukkit.entity.Warden

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## clearAnger(Lorg/bukkit/entity/Entity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.clearAnger(Lnet/minecraft/world/entity/Entity;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #62                 // String Entity cannot be null
11: invokestatic  #68                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
18: aload_1
19: checkcast     #32                 // class org/bukkit/craftbukkit/entity/CraftEntity
22: invokevirtual #71                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
25: invokevirtual #85                 // Method net/minecraft/world/entity/monster/warden/Warden.clearAnger:(Lnet/minecraft/world/entity/Entity;)V
28: return
```

## getAnger()I

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerManagement()Lnet/minecraft/world/entity/monster/warden/AngerManagement;` — 없음
  - `net/minecraft/world/entity/monster/warden/Warden.getTarget()Lnet/minecraft/world/entity/LivingEntity;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger(Lnet/minecraft/world/entity/Entity;)I` — 클래스 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
4: invokevirtual #49                 // Method net/minecraft/world/entity/monster/warden/Warden.getAngerManagement:()Lnet/minecraft/world/entity/monster/warden/AngerManagement;
7: aload_0
8: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
11: invokevirtual #53                 // Method net/minecraft/world/entity/monster/warden/Warden.getTarget:()Lnet/minecraft/world/entity/LivingEntity;
14: invokevirtual #59                 // Method net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger:(Lnet/minecraft/world/entity/Entity;)I
17: ireturn
```

## getAnger(Lorg/bukkit/entity/Entity;)I

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerManagement()Lnet/minecraft/world/entity/monster/warden/AngerManagement;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger(Lnet/minecraft/world/entity/Entity;)I` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #62                 // String Entity cannot be null
11: invokestatic  #68                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
18: invokevirtual #49                 // Method net/minecraft/world/entity/monster/warden/Warden.getAngerManagement:()Lnet/minecraft/world/entity/monster/warden/AngerManagement;
21: aload_1
22: checkcast     #32                 // class org/bukkit/craftbukkit/entity/CraftEntity
25: invokevirtual #71                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
28: invokevirtual #59                 // Method net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger:(Lnet/minecraft/world/entity/Entity;)I
31: ireturn
```

## getAngerLevel()Lorg/bukkit/entity/Warden$AngerLevel;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerLevel()Lnet/minecraft/world/entity/monster/warden/AngerLevel;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerLevel.ordinal()I` — 클래스 없음

```
0: getstatic     #160                // Field org/bukkit/craftbukkit/entity/CraftWarden$1.$SwitchMap$net$minecraft$world$entity$monster$warden$AngerLevel:[I
3: aload_0
4: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
7: invokevirtual #163                // Method net/minecraft/world/entity/monster/warden/Warden.getAngerLevel:()Lnet/minecraft/world/entity/monster/warden/AngerLevel;
10: invokevirtual #168                // Method net/minecraft/world/entity/monster/warden/AngerLevel.ordinal:()I
13: iaload
14: tableswitch   { // 1 to 3
1: 50
2: 56
3: 62
40: new           #170                // class java/lang/MatchException
43: dup
44: aconst_null
45: aconst_null
46: invokespecial #173                // Method java/lang/MatchException."<init>":(Ljava/lang/String;Ljava/lang/Throwable;)V
49: athrow
50: getstatic     #177                // Field org/bukkit/entity/Warden$AngerLevel.CALM:Lorg/bukkit/entity/Warden$AngerLevel;
53: goto          65
56: getstatic     #180                // Field org/bukkit/entity/Warden$AngerLevel.AGITATED:Lorg/bukkit/entity/Warden$AngerLevel;
59: goto          65
62: getstatic     #183                // Field org/bukkit/entity/Warden$AngerLevel.ANGRY:Lorg/bukkit/entity/Warden$AngerLevel;
65: areturn
```

## getEntityAngryAt()Lorg/bukkit/entity/LivingEntity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getEntityAngryAt()Ljava/util/Optional;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
4: invokevirtual #92                 // Method net/minecraft/world/entity/monster/warden/Warden.getEntityAngryAt:()Ljava/util/Optional;
7: invokedynamic #114,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
12: invokevirtual #120                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
15: aconst_null
16: invokevirtual #123                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
19: checkcast     #125                // class org/bukkit/entity/LivingEntity
22: areturn
```

## getHighestAnger()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerManagement()Lnet/minecraft/world/entity/monster/warden/AngerManagement;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger(Lnet/minecraft/world/entity/Entity;)I` — 클래스 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
4: invokevirtual #49                 // Method net/minecraft/world/entity/monster/warden/Warden.getAngerManagement:()Lnet/minecraft/world/entity/monster/warden/AngerManagement;
7: aconst_null
8: invokevirtual #59                 // Method net/minecraft/world/entity/monster/warden/AngerManagement.getActiveAnger:(Lnet/minecraft/world/entity/Entity;)I
11: ireturn
```

## increaseAnger(Lorg/bukkit/entity/Entity;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerManagement()Lnet/minecraft/world/entity/monster/warden/AngerManagement;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerManagement.increaseAnger(Lnet/minecraft/world/entity/Entity;I)I` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #62                 // String Entity cannot be null
11: invokestatic  #68                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
18: invokevirtual #49                 // Method net/minecraft/world/entity/monster/warden/Warden.getAngerManagement:()Lnet/minecraft/world/entity/monster/warden/AngerManagement;
21: aload_1
22: checkcast     #32                 // class org/bukkit/craftbukkit/entity/CraftEntity
25: invokevirtual #71                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
28: iload_2
29: invokevirtual #78                 // Method net/minecraft/world/entity/monster/warden/AngerManagement.increaseAnger:(Lnet/minecraft/world/entity/Entity;I)I
32: pop
33: return
```

## setAnger(Lorg/bukkit/entity/Entity;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/warden/Warden.clearAnger(Lnet/minecraft/world/entity/Entity;)V` — 없음
  - `net/minecraft/world/entity/monster/warden/Warden.getAngerManagement()Lnet/minecraft/world/entity/monster/warden/AngerManagement;` — 없음
  - `net/minecraft/world/entity/monster/warden/AngerManagement.increaseAnger(Lnet/minecraft/world/entity/Entity;I)I` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #62                 // String Entity cannot be null
11: invokestatic  #68                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
18: aload_1
19: checkcast     #32                 // class org/bukkit/craftbukkit/entity/CraftEntity
22: invokevirtual #71                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
25: invokevirtual #85                 // Method net/minecraft/world/entity/monster/warden/Warden.clearAnger:(Lnet/minecraft/world/entity/Entity;)V
28: aload_0
29: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
32: invokevirtual #49                 // Method net/minecraft/world/entity/monster/warden/Warden.getAngerManagement:()Lnet/minecraft/world/entity/monster/warden/AngerManagement;
35: aload_1
36: checkcast     #32                 // class org/bukkit/craftbukkit/entity/CraftEntity
39: invokevirtual #71                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
42: iload_2
43: invokevirtual #78                 // Method net/minecraft/world/entity/monster/warden/AngerManagement.increaseAnger:(Lnet/minecraft/world/entity/Entity;I)I
46: pop
47: return
```

## setDisturbanceLocation(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWarden`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWarden.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.containing(DDD)Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/world/entity/monster/warden/WardenAi.setDisturbanceLocation(Lnet/minecraft/world/entity/monster/warden/Warden;Lnet/minecraft/core/BlockPos;)V` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #129                // String Location cannot be null
11: invokestatic  #68                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/warden/Warden;
18: aload_1
19: invokevirtual #135                // Method org/bukkit/Location.getX:()D
22: aload_1
23: invokevirtual #138                // Method org/bukkit/Location.getY:()D
26: aload_1
27: invokevirtual #141                // Method org/bukkit/Location.getZ:()D
30: invokestatic  #147                // Method net/minecraft/core/BlockPos.containing:(DDD)Lnet/minecraft/core/BlockPos;
33: invokestatic  #152                // Method net/minecraft/world/entity/monster/warden/WardenAi.setDisturbanceLocation:(Lnet/minecraft/world/entity/monster/warden/Warden;Lnet/minecraft/core/BlockPos;)V
36: return
```


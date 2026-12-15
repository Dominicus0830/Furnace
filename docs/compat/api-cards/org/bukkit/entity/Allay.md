# org.bukkit.entity.Allay

빠진 추상 멤버 11개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canDuplicate()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.canDuplicate()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: invokevirtual #47                 // Method net/minecraft/world/entity/animal/allay/Allay.canDuplicate:()Z
7: ireturn
```

## duplicateAllay()Lorg/bukkit/entity/Allay;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.duplicateAllay()Lnet/minecraft/world/entity/animal/allay/Allay;` — 없음
  - `net/minecraft/world/entity/animal/allay/Allay.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: invokevirtual #129                // Method net/minecraft/world/entity/animal/allay/Allay.duplicateAllay:()Lnet/minecraft/world/entity/animal/allay/Allay;
7: astore_1
8: aload_1
9: ifnull        22
12: aload_1
13: invokevirtual #133                // Method net/minecraft/world/entity/animal/allay/Allay.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
16: checkcast     #6                  // class org/bukkit/entity/Allay
19: goto          23
22: aconst_null
23: areturn
```

## getDuplicationCooldown()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: getfield      #58                 // Field net/minecraft/world/entity/animal/allay/Allay.duplicationCooldown:J
7: lreturn
```

## getJukebox()Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: getfield      #125                // Field net/minecraft/world/entity/animal/allay/Allay.jukeboxPos:Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_1
9: ifnull        23
12: aload_1
13: aload_0
14: invokevirtual #140                // Method getWorld:()Lorg/bukkit/World;
17: invokestatic  #144                // Method org/bukkit/craftbukkit/util/CraftLocation.toBukkit:(Lnet/minecraft/core/BlockPos;Lorg/bukkit/World;)Lorg/bukkit/Location;
20: goto          24
23: aconst_null
24: areturn
```

## isDancing()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.isDancing()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: invokevirtual #68                 // Method net/minecraft/world/entity/animal/allay/Allay.isDancing:()Z
7: ireturn
```

## resetDuplicationCooldown()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.resetDuplicationCooldown()V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: invokevirtual #65                 // Method net/minecraft/world/entity/animal/allay/Allay.resetDuplicationCooldown:()V
7: return
```

## setCanDuplicate(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.setCanDuplicate(Z)V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: iload_1
5: invokevirtual #51                 // Method net/minecraft/world/entity/animal/allay/Allay.setCanDuplicate:(Z)V
8: return
```

## setDuplicationCooldown(J)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: lload_1
5: putfield      #58                 // Field net/minecraft/world/entity/animal/allay/Allay.duplicationCooldown:J
8: return
```

## startDancing()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.setDancing(Z)V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: iconst_1
5: putfield      #117                // Field net/minecraft/world/entity/animal/allay/Allay.forceDancing:Z
8: aload_0
9: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
12: iconst_1
13: invokevirtual #120                // Method net/minecraft/world/entity/animal/allay/Allay.setDancing:(Z)V
16: return
```

## startDancing(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.setJukeboxPlaying(Lnet/minecraft/core/BlockPos;Z)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #72                 // String Location cannot be null
11: invokestatic  #78                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #84                 // Method org/bukkit/Location.getBlock:()Lorg/bukkit/block/Block;
18: invokeinterface #90,  1           // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
23: getstatic     #96                 // Field org/bukkit/Material.JUKEBOX:Lorg/bukkit/Material;
26: invokevirtual #100                // Method org/bukkit/Material.equals:(Ljava/lang/Object;)Z
29: ldc           #102                // String The Block in the Location need to be a JukeBox
31: invokestatic  #78                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
34: aload_0
35: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
38: aload_1
39: invokestatic  #108                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
42: iconst_1
43: invokevirtual #112                // Method net/minecraft/world/entity/animal/allay/Allay.setJukeboxPlaying:(Lnet/minecraft/core/BlockPos;Z)V
46: return
```

## stopDancing()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAllay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAllay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/allay/Allay.setDancing(Z)V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
4: iconst_0
5: putfield      #117                // Field net/minecraft/world/entity/animal/allay/Allay.forceDancing:Z
8: aload_0
9: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
12: aconst_null
13: putfield      #125                // Field net/minecraft/world/entity/animal/allay/Allay.jukeboxPos:Lnet/minecraft/core/BlockPos;
16: aload_0
17: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/animal/allay/Allay;
20: iconst_0
21: invokevirtual #120                // Method net/minecraft/world/entity/animal/allay/Allay.setDancing:(Z)V
24: return
```


# org.bukkit.entity.Goat

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## hasLeftHorn()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.hasLeftHorn()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: invokevirtual #35                 // Method net/minecraft/world/entity/animal/goat/Goat.hasLeftHorn:()Z
7: ireturn
```

## hasRightHorn()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.hasRightHorn()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: invokevirtual #62                 // Method net/minecraft/world/entity/animal/goat/Goat.hasRightHorn:()Z
7: ireturn
```

## isScreaming()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.isScreamingGoat()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: invokevirtual #70                 // Method net/minecraft/world/entity/animal/goat/Goat.isScreamingGoat:()Z
7: ireturn
```

## ram(Lorg/bukkit/entity/LivingEntity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.ram(Lnet/minecraft/world/entity/LivingEntity;)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: aload_1
5: checkcast     #80                 // class org/bukkit/craftbukkit/entity/CraftLivingEntity
8: invokevirtual #83                 // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
11: invokevirtual #86                 // Method net/minecraft/world/entity/animal/goat/Goat.ram:(Lnet/minecraft/world/entity/LivingEntity;)V
14: return
```

## setLeftHorn(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: invokevirtual #41                 // Method net/minecraft/world/entity/animal/goat/Goat.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #45                 // Field net/minecraft/world/entity/animal/goat/Goat.DATA_HAS_LEFT_HORN:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: iload_1
11: invokestatic  #51                 // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
14: invokevirtual #57                 // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
17: return
```

## setRightHorn(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: invokevirtual #41                 // Method net/minecraft/world/entity/animal/goat/Goat.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #66                 // Field net/minecraft/world/entity/animal/goat/Goat.DATA_HAS_RIGHT_HORN:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: iload_1
11: invokestatic  #51                 // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
14: invokevirtual #57                 // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
17: return
```

## setScreaming(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/goat/Goat.setScreamingGoat(Z)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/goat/Goat;
4: iload_1
5: invokevirtual #74                 // Method net/minecraft/world/entity/animal/goat/Goat.setScreamingGoat:(Z)V
8: return
```


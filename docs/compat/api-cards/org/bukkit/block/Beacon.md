# org.bukkit.block.Beacon

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getEffectRange()D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getEffectRange()D` — 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: invokevirtual #208                // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getEffectRange:()D
10: dreturn
```

## getEntitiesInRange()Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getLevel()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getBlockPos()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getHumansInRange(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/level/block/entity/BeaconBlockEntity;)Ljava/util/List;` — 없음
  - `net/minecraft/world/entity/player/Player.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftHumanEntity;` — 구현

```
0: aload_0
1: invokevirtual #33                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #37                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: astore_1
9: aload_1
10: instanceof    #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
13: ifeq          102
16: aload_1
17: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
20: astore_2
21: aload_2
22: invokevirtual #43                 // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getLevel:()Lnet/minecraft/world/level/Level;
25: aload_2
26: invokevirtual #47                 // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getBlockPos:()Lnet/minecraft/core/BlockPos;
29: aload_2
30: getfield      #51                 // Field net/minecraft/world/level/block/entity/BeaconBlockEntity.levels:I
33: aload_2
34: invokestatic  #55                 // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getHumansInRange:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/level/block/entity/BeaconBlockEntity;)Ljava/util/List;
37: astore_3
38: new           #57                 // class java/util/ArrayList
41: dup
42: aload_3
43: invokeinterface #63,  1           // InterfaceMethod java/util/Collection.size:()I
48: invokespecial #66                 // Method java/util/ArrayList."<init>":(I)V
51: astore        4
53: aload_3
54: invokeinterface #70,  1           // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
59: astore        5
61: aload         5
63: invokeinterface #78,  1           // InterfaceMethod java/util/Iterator.hasNext:()Z
68: ifeq          99
71: aload         5
73: invokeinterface #82,  1           // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
78: checkcast     #84                 // class net/minecraft/world/entity/player/Player
81: astore        6
83: aload         4
85: aload         6
87: invokevirtual #88                 // Method net/minecraft/world/entity/player/Player.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftHumanEntity;
90: invokeinterface #92,  2           // InterfaceMethod java/util/Collection.add:(Ljava/lang/Object;)Z
95: pop
96: goto          61
99: aload         4
101: areturn
102: new           #57                 // class java/util/ArrayList
105: dup
106: invokespecial #94                 // Method java/util/ArrayList."<init>":()V
109: areturn
```

## getPrimaryEffect()Lorg/bukkit/potion/PotionEffect;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getPrimaryEffect()Lorg/bukkit/potion/PotionEffect;` — 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: invokevirtual #111                // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getPrimaryEffect:()Lorg/bukkit/potion/PotionEffect;
10: areturn
```

## getSecondaryEffect()Lorg/bukkit/potion/PotionEffect;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.getSecondaryEffect()Lorg/bukkit/potion/PotionEffect;` — 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: invokevirtual #132                // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.getSecondaryEffect:()Lorg/bukkit/potion/PotionEffect;
10: areturn
```

## getTier()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: getfield      #51                 // Field net/minecraft/world/level/block/entity/BeaconBlockEntity.levels:I
10: ireturn
```

## resetEffectRange()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.resetEffectRange()V` — 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: invokevirtual #217                // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.resetEffectRange:()V
10: return
```

## setEffectRange(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeaconBlockEntity.setEffectRange(D)V` — 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: dload_1
8: invokevirtual #212                // Method net/minecraft/world/level/block/entity/BeaconBlockEntity.setEffectRange:(D)V
11: return
```

## setPrimaryEffect(Lorg/bukkit/potion/PotionEffectType;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: aload_1
8: ifnull        18
11: aload_1
12: invokestatic  #119                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
15: goto          19
18: aconst_null
19: putfield      #127                // Field net/minecraft/world/level/block/entity/BeaconBlockEntity.primaryPower:Lnet/minecraft/core/Holder;
22: return
```

## setSecondaryEffect(Lorg/bukkit/potion/PotionEffectType;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeacon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeacon.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #107                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/entity/BeaconBlockEntity
7: aload_1
8: ifnull        18
11: aload_1
12: invokestatic  #119                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
15: goto          19
18: aconst_null
19: putfield      #136                // Field net/minecraft/world/level/block/entity/BeaconBlockEntity.secondaryPower:Lnet/minecraft/core/Holder;
22: return
```


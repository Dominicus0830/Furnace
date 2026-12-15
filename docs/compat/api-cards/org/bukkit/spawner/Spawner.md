# org.bukkit.spawner.Spawner

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isActivated()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCreatureSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCreatureSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #565                // Method requirePlaced:()V
4: aload_0
5: invokespecial #567                // InterfaceMethod org/bukkit/craftbukkit/spawner/PaperSharedSpawnerLogic.isActivated:()Z
8: ireturn
```

## resetTimer()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCreatureSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCreatureSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #565                // Method requirePlaced:()V
4: aload_0
5: invokespecial #570                // InterfaceMethod org/bukkit/craftbukkit/spawner/PaperSharedSpawnerLogic.resetTimer:()V
8: return
```

## setSpawnedItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.spawner.PaperSharedSpawnerLogic`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/spawner/PaperSharedSpawnerLogic.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.<init>()V` — 구현
  - `net/minecraft/core/DefaultedRegistry.getKey(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;` — 없음
  - `net/minecraft/resources/ResourceLocation.toString()Ljava/lang/String;` — 구현
  - `net/minecraft/nbt/CompoundTag.putString(Ljava/lang/String;Ljava/lang/String;)V` — 구현
  - `net/minecraft/world/level/Level.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 구현
  - `net/minecraft/world/item/ItemStack.save(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/Tag;` — 없음
  - `net/minecraft/nbt/CompoundTag.put(Ljava/lang/String;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;` — 구현
  - `net/minecraft/world/level/SpawnData.<init>(Lnet/minecraft/nbt/CompoundTag;Ljava/util/Optional;Ljava/util/Optional;)V` — 클래스 없음

```
0: aload_1
1: ifnull        18
4: aload_1
5: invokevirtual #60                 // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
8: invokevirtual #65                 // Method org/bukkit/Material.isAir:()Z
11: ifne          18
14: iconst_1
15: goto          19
18: iconst_0
19: ldc           #67                 // String spawners cannot spawn air
21: invokestatic  #73                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
24: aload_1
25: invokestatic  #79                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
28: astore_2
29: new           #81                 // class net/minecraft/nbt/CompoundTag
32: dup
33: invokespecial #84                 // Method net/minecraft/nbt/CompoundTag."<init>":()V
36: astore_3
37: aload_3
38: ldc           #86                 // String id
40: getstatic     #92                 // Field net/minecraft/core/registries/BuiltInRegistries.ENTITY_TYPE:Lnet/minecraft/core/DefaultedRegistry;
43: getstatic     #98                 // Field net/minecraft/world/entity/EntityType.ITEM:Lnet/minecraft/world/entity/EntityType;
46: invokeinterface #104,  2          // InterfaceMethod net/minecraft/core/DefaultedRegistry.getKey:(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;
51: invokevirtual #110                // Method net/minecraft/resources/ResourceLocation.toString:()Ljava/lang/String;
54: invokevirtual #114                // Method net/minecraft/nbt/CompoundTag.putString:(Ljava/lang/String;Ljava/lang/String;)V
57: aload_3
58: ldc           #116                // String Item
60: aload_2
61: aload_0
62: invokeinterface #29,  1           // InterfaceMethod getInternalWorld:()Lnet/minecraft/world/level/Level;
67: invokevirtual #122                // Method net/minecraft/world/level/Level.registryAccess:()Lnet/minecraft/core/RegistryAccess;
70: invokevirtual #128                // Method net/minecraft/world/item/ItemStack.save:(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/Tag;
73: invokevirtual #132                // Method net/minecraft/nbt/CompoundTag.put:(Ljava/lang/String;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;
76: pop
77: aload_0
78: new           #134                // class net/minecraft/world/level/SpawnData
81: dup
82: aload_3
83: invokestatic  #140                // Method java/util/Optional.empty:()Ljava/util/Optional;
86: aload_0
87: invokeinterface #27,  1           // InterfaceMethod getSpawner:()Lnet/minecraft/world/level/BaseSpawner;
92: getfield      #143                // Field net/minecraft/world/level/BaseSpawner.nextSpawnData:Lnet/minecraft/world/level/SpawnData;
95: invokestatic  #147                // Method java/util/Optional.ofNullable:(Ljava/lang/Object;)Ljava/util/Optional;
98: invokedynamic #166,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
103: invokevirtual #170                // Method java/util/Optional.flatMap:(Ljava/util/function/Function;)Ljava/util/Optional;
106: invokespecial #173                // Method net/minecraft/world/level/SpawnData."<init>":(Lnet/minecraft/nbt/CompoundTag;Ljava/util/Optional;Ljava/util/Optional;)V
109: invokeinterface #175,  2          // InterfaceMethod setNextSpawnData:(Lnet/minecraft/world/level/SpawnData;)V
114: return
```


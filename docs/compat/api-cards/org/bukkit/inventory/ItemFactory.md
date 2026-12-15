# org.bukkit.inventory.ItemFactory

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## enchantWithLevels(Lorg/bukkit/inventory/ItemStack;ILio/papermc/paper/registry/set/RegistryKeySet;Ljava/util/Random;)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.registryAccess()Lnet/minecraft/core/RegistryAccess$Frozen;` — 구현
  - `net/minecraft/core/RegistryAccess$Frozen.createSerializationContext(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;` — 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #369                // Field net/minecraft/core/registries/Registries.ENCHANTMENT:Lnet/minecraft/resources/ResourceKey;
6: invokestatic  #567                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
9: invokevirtual #571                // Method net/minecraft/server/MinecraftServer.registryAccess:()Lnet/minecraft/core/RegistryAccess$Frozen;
12: getstatic     #586                // Field net/minecraft/nbt/NbtOps.INSTANCE:Lnet/minecraft/nbt/NbtOps;
15: invokeinterface #590,  2          // InterfaceMethod net/minecraft/core/RegistryAccess$Frozen.createSerializationContext:(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;
20: getfield      #594                // Field net/minecraft/resources/RegistryOps.lookupProvider:Lnet/minecraft/resources/RegistryOps$RegistryInfoLookup;
23: aload_3
24: invokestatic  #600                // Method io/papermc/paper/registry/set/PaperRegistrySets.convertToNms:(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/RegistryOps$RegistryInfoLookup;Lio/papermc/paper/registry/set/RegistryKeySet;)Lnet/minecraft/core/HolderSet;
27: invokestatic  #604                // Method java/util/Optional.of:(Ljava/lang/Object;)Ljava/util/Optional;
30: aload         4
32: invokevirtual #575                // Method enchantWithLevels:(Lorg/bukkit/inventory/ItemStack;ILjava/util/Optional;Ljava/util/Random;)Lorg/bukkit/inventory/ItemStack;
35: areturn
```

## hoverContentOf(Lorg/bukkit/entity/Entity;)Lnet/md_5/bungee/api/chat/hover/content/Content;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_1
3: invokeinterface #489,  1          // InterfaceMethod org/bukkit/entity/Entity.getCustomName:()Ljava/lang/String;
8: invokestatic  #495                // Method org/apache/commons/lang3/StringUtils.isBlank:(Ljava/lang/CharSequence;)Z
11: ifeq          18
14: aconst_null
15: goto          31
18: new           #497                // class net/md_5/bungee/api/chat/TextComponent
21: dup
22: aload_1
23: invokeinterface #489,  1          // InterfaceMethod org/bukkit/entity/Entity.getCustomName:()Ljava/lang/String;
28: invokespecial #498                // Method net/md_5/bungee/api/chat/TextComponent."<init>":(Ljava/lang/String;)V
31: invokevirtual #503                // Method hoverContentOf:(Lorg/bukkit/entity/Entity;Lnet/md_5/bungee/api/chat/BaseComponent;)Lnet/md_5/bungee/api/chat/hover/content/Content;
34: areturn
```

## hoverContentOf(Lorg/bukkit/entity/Entity;Ljava/lang/String;)Lnet/md_5/bungee/api/chat/hover/content/Content;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: invokestatic  #495                // Method org/apache/commons/lang3/StringUtils.isBlank:(Ljava/lang/CharSequence;)Z
6: ifeq          13
9: aconst_null
10: goto          21
13: new           #497                // class net/md_5/bungee/api/chat/TextComponent
16: dup
17: aload_2
18: invokespecial #498                // Method net/md_5/bungee/api/chat/TextComponent."<init>":(Ljava/lang/String;)V
21: invokevirtual #503                // Method hoverContentOf:(Lorg/bukkit/entity/Entity;Lnet/md_5/bungee/api/chat/BaseComponent;)Lnet/md_5/bungee/api/chat/hover/content/Content;
24: areturn
```

## hoverContentOf(Lorg/bukkit/entity/Entity;Lnet/md_5/bungee/api/chat/BaseComponent;)Lnet/md_5/bungee/api/chat/hover/content/Content;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드: 없음

```
0: new           #507                // class net/md_5/bungee/api/chat/hover/content/Entity
3: dup
4: aload_1
5: invokeinterface #510,  1          // InterfaceMethod org/bukkit/entity/Entity.getType:()Lorg/bukkit/entity/EntityType;
10: invokevirtual #511                // Method org/bukkit/entity/EntityType.getKey:()Lorg/bukkit/NamespacedKey;
13: invokevirtual #514                // Method org/bukkit/NamespacedKey.toString:()Ljava/lang/String;
16: aload_1
17: invokeinterface #518,  1          // InterfaceMethod org/bukkit/entity/Entity.getUniqueId:()Ljava/util/UUID;
22: invokevirtual #521                // Method java/util/UUID.toString:()Ljava/lang/String;
25: aload_2
26: invokespecial #524                // Method net/md_5/bungee/api/chat/hover/content/Entity."<init>":(Ljava/lang/String;Ljava/lang/String;Lnet/md_5/bungee/api/chat/BaseComponent;)V
29: areturn
```

## hoverContentOf(Lorg/bukkit/entity/Entity;[Lnet/md_5/bungee/api/chat/BaseComponent;)Lnet/md_5/bungee/api/chat/hover/content/Content;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드: 없음

```
0: new           #507                // class net/md_5/bungee/api/chat/hover/content/Entity
3: dup
4: aload_1
5: invokeinterface #510,  1          // InterfaceMethod org/bukkit/entity/Entity.getType:()Lorg/bukkit/entity/EntityType;
10: invokevirtual #511                // Method org/bukkit/entity/EntityType.getKey:()Lorg/bukkit/NamespacedKey;
13: invokevirtual #514                // Method org/bukkit/NamespacedKey.toString:()Ljava/lang/String;
16: aload_1
17: invokeinterface #518,  1          // InterfaceMethod org/bukkit/entity/Entity.getUniqueId:()Ljava/util/UUID;
22: invokevirtual #521                // Method java/util/UUID.toString:()Ljava/lang/String;
25: new           #497                // class net/md_5/bungee/api/chat/TextComponent
28: dup
29: aload_2
30: invokespecial #529                // Method net/md_5/bungee/api/chat/TextComponent."<init>":([Lnet/md_5/bungee/api/chat/BaseComponent;)V
33: invokespecial #524                // Method net/md_5/bungee/api/chat/hover/content/Entity."<init>":(Ljava/lang/String;Ljava/lang/String;Lnet/md_5/bungee/api/chat/BaseComponent;)V
36: areturn
```

## hoverContentOf(Lorg/bukkit/inventory/ItemStack;)Lnet/md_5/bungee/api/chat/hover/content/Content;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftItemFactory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftItemFactory.java`
- 부르는 NMS 메서드: 없음

```
0: new           #480                // class java/lang/UnsupportedOperationException
3: dup
4: ldc_w         #482                // String BungeeCord Chat API does not support data components
7: invokespecial #483                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
10: athrow
```


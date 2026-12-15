# org.bukkit.entity.Player

빠진 추상 멤버 78개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addAdditionalChatCompletions(Ljava/util/Collection;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket.<init>(Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;Ljava/util/List;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: new           #51                 // class net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket
10: dup
11: getstatic     #1114               // Field net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action.ADD:Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;
14: new           #1116               // class java/util/ArrayList
17: dup
18: aload_1
19: invokespecial #1118               // Method java/util/ArrayList."<init>":(Ljava/util/Collection;)V
22: invokespecial #1121               // Method net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket."<init>":(Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;Ljava/util/List;)V
25: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
28: return
```

## addCustomChatCompletions(Ljava/util/Collection;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: getstatic     #1114               // Field net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action.ADD:Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;
5: invokevirtual #2106               // Method sendCustomChatCompletionPacket:(Ljava/util/Collection;Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;)V
8: return
```

## applyMending(I)I

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/enchantment/EnchantmentHelper.getRandomItemWith(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현
  - `net/minecraft/world/item/ItemStack.getItem()Lnet/minecraft/world/item/Item;` — 구현
  - `net/minecraft/world/item/Item.components()Lnet/minecraft/core/component/DataComponentMap;` — 구현
  - `net/minecraft/core/component/DataComponentMap.has(Lnet/minecraft/core/component/DataComponentType;)Z` — 없음
  - `net/minecraft/server/level/ServerPlayer.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/EntityType.create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;` — 구현
  - `net/minecraft/server/level/ServerPlayer.getX()D` — 없음
  - `net/minecraft/server/level/ServerPlayer.getY()D` — 없음
  - `net/minecraft/server/level/ServerPlayer.getZ()D` — 없음
  - `net/minecraft/world/entity/ExperienceOrb.setPosRaw(DDD)V` — 없음
  - `net/minecraft/server/level/ServerPlayer.serverLevel()Lnet/minecraft/server/level/ServerLevel;` — 구현
  - `net/minecraft/world/item/enchantment/EnchantmentHelper.modifyDurabilityToRepairFromXp(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I` — 클래스 없음
  - `net/minecraft/world/item/ItemStack.getDamageValue()I` — 구현
  - `net/minecraft/world/item/enchantment/EnchantedItemInUse.inSlot()Lnet/minecraft/world/entity/EquipmentSlot;` — 클래스 없음
  - `net/minecraft/world/entity/ExperienceOrb.discard(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V` — 없음
  - `net/minecraft/world/item/ItemStack.setDamageValue(I)V` — 구현

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: astore_2
5: getstatic     #2865               // Field net/minecraft/world/item/enchantment/EnchantmentEffectComponents.REPAIR_WITH_XP:Lnet/minecraft/core/component/DataComponentType;
8: aload_2
9: invokedynamic #2878,  0           // InvokeDynamic #4:test:()Ljava/util/function/Predicate;
14: invokestatic  #2884               // Method net/minecraft/world/item/enchantment/EnchantmentHelper.getRandomItemWith:(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Optional;
17: astore_3
18: aload_3
19: invokedynamic #2894,  0           // InvokeDynamic #5:apply:()Ljava/util/function/Function;
24: invokevirtual #2897               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
27: getstatic     #2901               // Field net/minecraft/world/item/ItemStack.EMPTY:Lnet/minecraft/world/item/ItemStack;
30: invokevirtual #2904               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
33: checkcast     #2868               // class net/minecraft/world/item/ItemStack
36: astore        4
38: aload         4
40: invokevirtual #2905               // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
43: ifne          209
46: aload         4
48: invokevirtual #2909               // Method net/minecraft/world/item/ItemStack.getItem:()Lnet/minecraft/world/item/Item;
51: invokevirtual #2914               // Method net/minecraft/world/item/Item.components:()Lnet/minecraft/core/component/DataComponentMap;
54: getstatic     #2919               // Field net/minecraft/core/component/DataComponents.MAX_DAMAGE:Lnet/minecraft/core/component/DataComponentType;
57: invokeinterface #2925,  2         // InterfaceMethod net/minecraft/core/component/DataComponentMap.has:(Lnet/minecraft/core/component/DataComponentType;)Z
62: ifeq          209
65: getstatic     #2931               // Field net/minecraft/world/entity/EntityType.EXPERIENCE_ORB:Lnet/minecraft/world/entity/EntityType;
68: aload_2
69: invokevirtual #2934               // Method net/minecraft/server/level/ServerPlayer.level:()Lnet/minecraft/world/level/Level;
72: invokevirtual #2938               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
75: checkcast     #2940               // class net/minecraft/world/entity/ExperienceOrb
78: astore        5
80: aload         5
82: iload_1
83: putfield      #2942               // Field net/minecraft/world/entity/ExperienceOrb.value:I
86: aload         5
88: getstatic     #2946               // Field org/bukkit/entity/ExperienceOrb$SpawnReason.CUSTOM:Lorg/bukkit/entity/ExperienceOrb$SpawnReason;
91: putfield      #2949               // Field net/minecraft/world/entity/ExperienceOrb.spawnReason:Lorg/bukkit/entity/ExperienceOrb$SpawnReason;
94: aload         5
96: aload_2
97: invokevirtual #2950               // Method net/minecraft/server/level/ServerPlayer.getX:()D
100: aload_2
101: invokevirtual #2951               // Method net/minecraft/server/level/ServerPlayer.getY:()D
104: aload_2
105: invokevirtual #2952               // Method net/minecraft/server/level/ServerPlayer.getZ:()D
108: invokevirtual #2955               // Method net/minecraft/world/entity/ExperienceOrb.setPosRaw:(DDD)V
111: aload_2
112: invokevirtual #2958               // Method net/minecraft/server/level/ServerPlayer.serverLevel:()Lnet/minecraft/server/level/ServerLevel;
115: aload         4
117: iload_1
118: invokestatic  #2962               // Method net/minecraft/world/item/enchantment/EnchantmentHelper.modifyDurabilityToRepairFromXp:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I
121: istore        6
123: iload         6
125: aload         4
127: invokevirtual #2965               // Method net/minecraft/world/item/ItemStack.getDamageValue:()I
130: invokestatic  #2971               // Method java/lang/Math.min:(II)I
133: istore        7
135: iload         7
137: iload_1
138: imul
139: iload         6
141: idiv
142: istore        8
144: aload_2
145: aload         5
147: aload         4
149: aload_3
150: invokevirtual #2491               // Method java/util/Optional.get:()Ljava/lang/Object;
153: checkcast     #2886               // class net/minecraft/world/item/enchantment/EnchantedItemInUse
156: invokevirtual #2975               // Method net/minecraft/world/item/enchantment/EnchantedItemInUse.inSlot:()Lnet/minecraft/world/entity/EquipmentSlot;
159: iload         7
161: iload         8
163: invokestatic  #2979               // Method org/bukkit/craftbukkit/event/CraftEventFactory.callPlayerItemMendEvent:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/ExperienceOrb;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;II)Lorg/bukkit/event/player/PlayerItemMendEvent;
166: astore        9
168: aload         9
170: invokevirtual #2984               // Method org/bukkit/event/player/PlayerItemMendEvent.getRepairAmount:()I
173: istore        7
175: aload         5
177: getstatic     #2988               // Field org/bukkit/event/entity/EntityRemoveEvent$Cause.DESPAWN:Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;
180: invokevirtual #2992               // Method net/minecraft/world/entity/ExperienceOrb.discard:(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V
183: aload         9
185: invokevirtual #2993               // Method org/bukkit/event/player/PlayerItemMendEvent.isCancelled:()Z
... (생략)
```

## ban(Ljava/lang/String;Ljava/time/Duration;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: ifnull        16
6: invokestatic  #2746               // Method java/time/Instant.now:()Ljava/time/Instant;
9: aload_2
10: invokevirtual #2750               // Method java/time/Instant.plus:(Ljava/time/temporal/TemporalAmount;)Ljava/time/Instant;
13: goto          17
16: aconst_null
17: aload_3
18: iload         4
20: invokevirtual #2775               // Method ban:(Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;
23: areturn
```

## ban(Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: ifnull        13
6: aload_2
7: invokestatic  #2735               // Method java/util/Date.from:(Ljava/time/Instant;)Ljava/util/Date;
10: goto          14
13: aconst_null
14: aload_3
15: iload         4
17: invokevirtual #2725               // Method ban:(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;
20: areturn
```

## ban(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #415                // Field org/bukkit/craftbukkit/entity/CraftEntity.server:Lorg/bukkit/craftbukkit/CraftServer;
4: getstatic     #2707               // Field org/bukkit/BanList$Type.PROFILE:Lorg/bukkit/BanList$Type;
7: invokevirtual #2711               // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
10: checkcast     #2713               // class org/bukkit/ban/ProfileBanList
13: aload_0
14: invokevirtual #2717               // Method getPlayerProfile:()Lcom/destroystokyo/paper/profile/PlayerProfile;
17: aload_1
18: aload_2
19: aload_3
20: invokeinterface #2761,  5         // InterfaceMethod org/bukkit/ban/ProfileBanList.addBan:(Lcom/destroystokyo/paper/profile/PlayerProfile;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;
25: astore        5
27: iload         4
29: ifeq          37
32: aload_0
33: aload_1
34: invokevirtual #2763               // Method kickPlayer:(Ljava/lang/String;)V
37: aload         5
39: areturn
```

## banIp(Ljava/lang/String;Ljava/time/Duration;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: ifnull        16
6: invokestatic  #2746               // Method java/time/Instant.now:()Ljava/time/Instant;
9: aload_2
10: invokevirtual #2750               // Method java/time/Instant.plus:(Ljava/time/temporal/TemporalAmount;)Ljava/time/Instant;
13: goto          17
16: aconst_null
17: aload_3
18: iload         4
20: invokevirtual #2799               // Method banIp:(Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;
23: areturn
```

## banIp(Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: ifnull        13
6: aload_2
7: invokestatic  #2735               // Method java/util/Date.from:(Ljava/time/Instant;)Ljava/util/Date;
10: goto          14
13: aconst_null
14: aload_3
15: iload         4
17: invokevirtual #2796               // Method banIp:(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;
20: areturn
```

## banIp(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;Z)Lorg/bukkit/BanEntry;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #2779               // Method getAddress:()Ljava/net/InetSocketAddress;
4: ifnull        11
7: iconst_1
8: goto          12
11: iconst_0
12: ldc_w         #2781               // String The Address of this Player is null
15: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: aload_0
19: getfield      #415                // Field org/bukkit/craftbukkit/entity/CraftEntity.server:Lorg/bukkit/craftbukkit/CraftServer;
22: getstatic     #2784               // Field org/bukkit/BanList$Type.IP:Lorg/bukkit/BanList$Type;
25: invokevirtual #2711               // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
28: checkcast     #2786               // class org/bukkit/ban/IpBanList
31: aload_0
32: invokevirtual #2779               // Method getAddress:()Ljava/net/InetSocketAddress;
35: invokevirtual #2789               // Method java/net/InetSocketAddress.getAddress:()Ljava/net/InetAddress;
38: aload_1
39: aload_2
40: aload_3
41: invokeinterface #2792,  5         // InterfaceMethod org/bukkit/ban/IpBanList.addBan:(Ljava/lang/Object;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;
46: astore        5
48: iload         4
50: ifeq          58
53: aload_0
54: aload_1
55: invokevirtual #2763               // Method kickPlayer:(Ljava/lang/String;)V
58: aload         5
60: areturn
```

## breakBlock(Lorg/bukkit/block/Block;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.<init>(III)V` — 구현
  - `net/minecraft/server/level/ServerPlayerGameMode.destroyBlock(Lnet/minecraft/core/BlockPos;)Z` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1475               // String Block cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokeinterface #1481,  1         // InterfaceMethod org/bukkit/block/Block.getWorld:()Lorg/bukkit/World;
21: aload_0
22: invokevirtual #1482               // Method getWorld:()Lorg/bukkit/World;
25: invokeinterface #1485,  2         // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
30: ldc_w         #1487               // String Cannot break blocks across worlds
33: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
36: aload_0
37: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
40: getfield      #1491               // Field net/minecraft/server/level/ServerPlayer.gameMode:Lnet/minecraft/server/level/ServerPlayerGameMode;
43: new           #1493               // class net/minecraft/core/BlockPos
46: dup
47: aload_1
48: invokeinterface #1495,  1         // InterfaceMethod org/bukkit/block/Block.getX:()I
53: aload_1
54: invokeinterface #1497,  1         // InterfaceMethod org/bukkit/block/Block.getY:()I
59: aload_1
60: invokeinterface #1499,  1         // InterfaceMethod org/bukkit/block/Block.getZ:()I
65: invokespecial #1500               // Method net/minecraft/core/BlockPos."<init>":(III)V
68: invokevirtual #1506               // Method net/minecraft/server/level/ServerPlayerGameMode.destroyBlock:(Lnet/minecraft/core/BlockPos;)Z
71: ireturn
```

## chat(Ljava/lang/String;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.isChatMessageIllegal(Ljava/lang/String;)Z` — 없음
  - `net/minecraft/network/chat/Component.translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.disconnect(Lnet/minecraft/network/chat/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V` — 없음
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.handleCommand(Ljava/lang/String;)V` — 없음
  - `net/minecraft/network/chat/PlayerChatMessage.system(Ljava/lang/String;)Lnet/minecraft/network/chat/PlayerChatMessage;` — 클래스 없음
  - `net/minecraft/network/chat/Component.literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;` — 구현
  - `net/minecraft/network/chat/PlayerChatMessage.withUnsignedContent(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/PlayerChatMessage;` — 클래스 없음
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.chat(Ljava/lang/String;Lnet/minecraft/network/chat/PlayerChatMessage;Z)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1159               // String msg cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
19: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
22: ifnonnull     26
25: return
26: aload_1
27: invokestatic  #1163               // Method net/minecraft/server/network/ServerGamePacketListenerImpl.isChatMessageIllegal:(Ljava/lang/String;)Z
30: ifeq          55
33: aload_0
34: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
37: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
40: ldc_w         #1165               // String multiplayer.disconnect.illegal_characters
43: invokestatic  #1169               // InterfaceMethod net/minecraft/network/chat/Component.translatable:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;
46: getstatic     #1172               // Field org/bukkit/event/player/PlayerKickEvent$Cause.ILLEGAL_CHARACTERS:Lorg/bukkit/event/player/PlayerKickEvent$Cause;
49: invokevirtual #1174               // Method net/minecraft/server/network/ServerGamePacketListenerImpl.disconnect:(Lnet/minecraft/network/chat/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V
52: goto          104
55: aload_1
56: ldc_w         #1176               // String /
59: invokevirtual #1179               // Method java/lang/String.startsWith:(Ljava/lang/String;)Z
62: ifeq          79
65: aload_0
66: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
69: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
72: aload_1
73: invokevirtual #1182               // Method net/minecraft/server/network/ServerGamePacketListenerImpl.handleCommand:(Ljava/lang/String;)V
76: goto          104
79: aload_1
80: invokestatic  #1186               // Method net/minecraft/network/chat/PlayerChatMessage.system:(Ljava/lang/String;)Lnet/minecraft/network/chat/PlayerChatMessage;
83: aload_1
84: invokestatic  #1189               // InterfaceMethod net/minecraft/network/chat/Component.literal:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;
87: invokevirtual #1193               // Method net/minecraft/network/chat/PlayerChatMessage.withUnsignedContent:(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/PlayerChatMessage;
90: astore_2
91: aload_0
92: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
95: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
98: aload_1
99: aload_2
100: iconst_0
101: invokevirtual #1196               // Method net/minecraft/server/network/ServerGamePacketListenerImpl.chat:(Ljava/lang/String;Lnet/minecraft/network/chat/PlayerChatMessage;Z)V
104: return
```

## displayName()Lnet/kyori/adventure/text/Component;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #838                // Field net/minecraft/server/level/ServerPlayer.adventure$displayName:Lnet/kyori/adventure/text/Component;
7: areturn
```

## displayName(Lnet/kyori/adventure/text/Component;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: aload_1
5: ifnull        12
8: aload_1
9: goto          19
12: aload_0
13: invokevirtual #398                // Method getName:()Ljava/lang/String;
16: invokestatic  #835                // InterfaceMethod net/kyori/adventure/text/Component.text:(Ljava/lang/String;)Lnet/kyori/adventure/text/TextComponent;
19: putfield      #838                // Field net/minecraft/server/level/ServerPlayer.adventure$displayName:Lnet/kyori/adventure/text/Component;
22: aload_0
23: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
26: aconst_null
27: putfield      #841                // Field net/minecraft/server/level/ServerPlayer.displayName:Ljava/lang/String;
30: return
```

## getAdvancementProgress(Lorg/bukkit/advancement/Advancement;)Lorg/bukkit/advancement/AdvancementProgress;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getAdvancements()Lnet/minecraft/server/PlayerAdvancements;` — 없음
  - `net/minecraft/server/PlayerAdvancements.getOrStartProgress(Lnet/minecraft/advancements/AdvancementHolder;)Lnet/minecraft/advancements/AdvancementProgress;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4218               // String advancement
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: checkcast     #4220               // class org/bukkit/craftbukkit/advancement/CraftAdvancement
19: astore_2
20: aload_0
21: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
24: invokevirtual #4224               // Method net/minecraft/server/level/ServerPlayer.getAdvancements:()Lnet/minecraft/server/PlayerAdvancements;
27: astore_3
28: aload_3
29: aload_2
30: invokevirtual #4227               // Method org/bukkit/craftbukkit/advancement/CraftAdvancement.getHandle:()Lnet/minecraft/advancements/AdvancementHolder;
33: invokevirtual #4233               // Method net/minecraft/server/PlayerAdvancements.getOrStartProgress:(Lnet/minecraft/advancements/AdvancementHolder;)Lnet/minecraft/advancements/AdvancementProgress;
36: astore        4
38: new           #4235               // class org/bukkit/craftbukkit/advancement/CraftAdvancementProgress
41: dup
42: aload_2
43: aload_3
44: aload         4
46: invokespecial #4238               // Method org/bukkit/craftbukkit/advancement/CraftAdvancementProgress."<init>":(Lorg/bukkit/craftbukkit/advancement/CraftAdvancement;Lnet/minecraft/server/PlayerAdvancements;Lnet/minecraft/advancements/AdvancementProgress;)V
49: areturn
```

## getAffectsSpawning()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #4270               // Field net/minecraft/world/entity/player/Player.affectsSpawning:Z
7: ireturn
```

## getClientOption(Lcom/destroystokyo/paper/ClientOption;)Ljava/lang/Object;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;` — 구현
  - `net/minecraft/server/level/ServerPlayer.canChatInColor()Z` — 없음
  - `net/minecraft/server/level/ServerPlayer.getChatVisibility()Lnet/minecraft/world/entity/player/ChatVisiblity;` — 없음
  - `net/minecraft/world/entity/player/ChatVisiblity.name()Ljava/lang/String;` — 없음
  - `net/minecraft/server/level/ServerPlayer.allowsListing()Z` — 없음
  - `net/minecraft/server/level/ServerPlayer.isTextFilteringEnabled()Z` — 없음

```
0: getstatic     #978                // Field com/destroystokyo/paper/ClientOption.SKIN_PARTS:Lcom/destroystokyo/paper/ClientOption;
3: aload_1
4: if_acmpne     41
7: aload_1
8: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
11: new           #983                // class com/destroystokyo/paper/PaperSkinParts
14: dup
15: aload_0
16: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
19: invokevirtual #987                // Method net/minecraft/server/level/ServerPlayer.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
22: getstatic     #993                // Field net/minecraft/world/entity/player/Player.DATA_PLAYER_MODE_CUSTOMISATION:Lnet/minecraft/network/syncher/EntityDataAccessor;
25: invokevirtual #998                // Method net/minecraft/network/syncher/SynchedEntityData.get:(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;
28: checkcast     #1000               // class java/lang/Byte
31: invokevirtual #1004               // Method java/lang/Byte.byteValue:()B
34: invokespecial #1007               // Method com/destroystokyo/paper/PaperSkinParts."<init>":(I)V
37: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
40: areturn
41: getstatic     #1016               // Field com/destroystokyo/paper/ClientOption.CHAT_COLORS_ENABLED:Lcom/destroystokyo/paper/ClientOption;
44: aload_1
45: if_acmpne     66
48: aload_1
49: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
52: aload_0
53: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
56: invokevirtual #1019               // Method net/minecraft/server/level/ServerPlayer.canChatInColor:()Z
59: invokestatic  #1025               // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
62: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
65: areturn
66: getstatic     #1028               // Field com/destroystokyo/paper/ClientOption.CHAT_VISIBILITY:Lcom/destroystokyo/paper/ClientOption;
69: aload_1
70: if_acmpne     110
73: aload_1
74: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
77: aload_0
78: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
81: invokevirtual #1032               // Method net/minecraft/server/level/ServerPlayer.getChatVisibility:()Lnet/minecraft/world/entity/player/ChatVisiblity;
84: ifnonnull     93
87: getstatic     #1036               // Field com/destroystokyo/paper/ClientOption$ChatVisibility.UNKNOWN:Lcom/destroystokyo/paper/ClientOption$ChatVisibility;
90: goto          106
93: aload_0
94: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
97: invokevirtual #1032               // Method net/minecraft/server/level/ServerPlayer.getChatVisibility:()Lnet/minecraft/world/entity/player/ChatVisiblity;
100: invokevirtual #1040               // Method net/minecraft/world/entity/player/ChatVisiblity.name:()Ljava/lang/String;
103: invokestatic  #1043               // Method com/destroystokyo/paper/ClientOption$ChatVisibility.valueOf:(Ljava/lang/String;)Lcom/destroystokyo/paper/ClientOption$ChatVisibility;
106: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
109: areturn
110: getstatic     #1046               // Field com/destroystokyo/paper/ClientOption.LOCALE:Lcom/destroystokyo/paper/ClientOption;
113: aload_1
114: if_acmpne     129
117: aload_1
118: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
121: aload_0
122: invokevirtual #1049               // Method getLocale:()Ljava/lang/String;
125: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
128: areturn
129: getstatic     #1052               // Field com/destroystokyo/paper/ClientOption.MAIN_HAND:Lcom/destroystokyo/paper/ClientOption;
132: aload_1
133: if_acmpne     148
136: aload_1
137: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
140: aload_0
141: invokevirtual #1056               // Method getMainHand:()Lorg/bukkit/inventory/MainHand;
144: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
147: areturn
148: getstatic     #1059               // Field com/destroystokyo/paper/ClientOption.VIEW_DISTANCE:Lcom/destroystokyo/paper/ClientOption;
151: aload_1
152: if_acmpne     170
155: aload_1
156: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
159: aload_0
160: invokevirtual #1062               // Method getClientViewDistance:()I
163: invokestatic  #1067               // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
166: invokevirtual #1013               // Method java/lang/Class.cast:(Ljava/lang/Object;)Ljava/lang/Object;
169: areturn
170: getstatic     #1070               // Field com/destroystokyo/paper/ClientOption.ALLOW_SERVER_LISTINGS:Lcom/destroystokyo/paper/ClientOption;
173: aload_1
174: if_acmpne     195
177: aload_1
178: invokevirtual #981                // Method com/destroystokyo/paper/ClientOption.getType:()Ljava/lang/Class;
181: aload_0
... (생략)
```

## getExpCooldown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #2685               // Field net/minecraft/world/entity/player/Player.takeXpDelay:I
7: ireturn
```

## getHAProxyAddress()Ljava/net/InetSocketAddress;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     12
10: aconst_null
11: areturn
12: aload_0
13: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
16: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
19: getfield      #484                // Field net/minecraft/server/network/ServerCommonPacketListenerImpl.connection:Lnet/minecraft/network/Connection;
22: getfield      #489                // Field net/minecraft/network/Connection.haProxyAddress:Ljava/net/SocketAddress;
25: astore_2
26: aload_2
27: instanceof    #474                // class java/net/InetSocketAddress
30: ifeq          42
33: aload_2
34: checkcast     #474                // class java/net/InetSocketAddress
37: astore_1
38: aload_1
39: goto          43
42: aconst_null
43: areturn
```

## getHealthScale()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #327                // Field healthScale:D
4: dreturn
```

## getPlayerTime()J

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getPlayerTime()J` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: invokevirtual #2667               // Method net/minecraft/server/level/ServerPlayer.getPlayerTime:()J
7: lreturn
```

## getPlayerTimeOffset()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #2658               // Field net/minecraft/server/level/ServerPlayer.timeOffset:J
7: lreturn
```

## getPlayerWeather()Lorg/bukkit/WeatherType;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getPlayerWeather()Lorg/bukkit/WeatherType;` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: invokevirtual #2681               // Method net/minecraft/server/level/ServerPlayer.getPlayerWeather:()Lorg/bukkit/WeatherType;
7: areturn
```

## getSentChunkKeys()Ljava/util/Set;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;` — 없음

```
0: ldc_w         #4788               // String accessing sent chunks
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: aload_0
7: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
10: invokevirtual #4792               // Method net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader:()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;
13: invokevirtual #4796               // Method ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData.getSentChunksRaw:()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;
16: invokevirtual #4800               // Method it/unimi/dsi/fastutil/longs/LongOpenHashSet.clone:()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;
19: invokestatic  #4806               // Method it/unimi/dsi/fastutil/longs/LongSets.unmodifiable:(Lit/unimi/dsi/fastutil/longs/LongSet;)Lit/unimi/dsi/fastutil/longs/LongSet;
22: areturn
```

## getSentChunks()Ljava/util/Set;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;` — 없음

```
0: ldc_w         #4788               // String accessing sent chunks
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: aload_0
7: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
10: invokevirtual #4792               // Method net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader:()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;
13: invokevirtual #4796               // Method ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData.getSentChunksRaw:()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;
16: astore_1
17: new           #4810               // class it/unimi/dsi/fastutil/objects/ObjectOpenHashSet
20: dup
21: aload_1
22: invokevirtual #4811               // Method it/unimi/dsi/fastutil/longs/LongOpenHashSet.size:()I
25: invokespecial #4812               // Method it/unimi/dsi/fastutil/objects/ObjectOpenHashSet."<init>":(I)V
28: astore_2
29: aload_0
30: invokevirtual #1482               // Method getWorld:()Lorg/bukkit/World;
33: astore_3
34: aload_0
35: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
38: invokevirtual #4792               // Method net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader:()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;
41: invokevirtual #4796               // Method ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData.getSentChunksRaw:()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;
44: invokevirtual #4816               // Method it/unimi/dsi/fastutil/longs/LongOpenHashSet.longIterator:()Lit/unimi/dsi/fastutil/longs/LongIterator;
47: astore        4
49: aload         4
51: invokeinterface #4819,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/LongIterator.hasNext:()Z
56: ifeq          81
59: aload_2
60: aload_3
61: aload         4
63: invokeinterface #4820,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/LongIterator.nextLong:()J
68: iconst_0
69: invokeinterface #4824,  4         // InterfaceMethod org/bukkit/World.getChunkAt:(JZ)Lorg/bukkit/Chunk;
74: invokevirtual #4825               // Method it/unimi/dsi/fastutil/objects/ObjectOpenHashSet.add:(Ljava/lang/Object;)Z
77: pop
78: goto          49
81: aload_2
82: invokestatic  #4830               // Method it/unimi/dsi/fastutil/objects/ObjectSets.unmodifiable:(Lit/unimi/dsi/fastutil/objects/ObjectSet;)Lit/unimi/dsi/fastutil/objects/ObjectSet;
85: areturn
```

## getSpectatorTarget()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getCamera()Lnet/minecraft/world/entity/Entity;` — 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: invokevirtual #4129               // Method net/minecraft/server/level/ServerPlayer.getCamera:()Lnet/minecraft/world/entity/Entity;
7: astore_1
8: aload_1
9: aload_0
10: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
13: if_acmpne     20
16: aconst_null
17: goto          24
20: aload_1
21: invokevirtual #4132               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
24: areturn
```

## getWorldBorder()Lorg/bukkit/WorldBorder;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
4: areturn
```

## giveExp(IZ)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.giveExperiencePoints(I)V` — 없음

```
0: iload_2
1: ifeq          10
4: aload_0
5: iload_1
6: invokevirtual #3009               // Method applyMending:(I)I
9: istore_1
10: aload_0
11: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
14: iload_1
15: invokevirtual #3012               // Method net/minecraft/server/level/ServerPlayer.giveExperiencePoints:(I)V
18: return
```

## isChunkSent(J)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;` — 없음

```
0: ldc_w         #4788               // String accessing sent chunks
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: aload_0
7: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
10: invokevirtual #4792               // Method net/minecraft/server/level/ServerPlayer.moonrise$getChunkLoader:()Lca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData;
13: invokevirtual #4796               // Method ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader$PlayerChunkLoaderData.getSentChunksRaw:()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;
16: lload_1
17: invokevirtual #4841               // Method it/unimi/dsi/fastutil/longs/LongOpenHashSet.contains:(J)Z
20: ireturn
```

## isHealthScaled()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #325                // Field scaledHealth:Z
4: ireturn
```

## isListed(Lorg/bukkit/entity/Player;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #317                // Field unlistedEntities:Ljava/util/Set;
4: aload_1
5: invokeinterface #3366,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
10: invokeinterface #2282,  2         // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
15: ifne          22
18: iconst_1
19: goto          23
22: iconst_0
23: ireturn
```

## isPlayerTimeRelative()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #2661               // Field net/minecraft/server/level/ServerPlayer.relativeTime:Z
7: ireturn
```

## isSleepingIgnored()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #2452               // Field net/minecraft/world/entity/player/Player.fauxSleeping:Z
7: ireturn
```

## isTransferred()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
7: invokeinterface #549,  1          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.isTransferred:()Z
12: ireturn
```

## kick(Lnet/kyori/adventure/text/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.disconnect(Lnet/kyori/adventure/text/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V` — 없음

```
0: ldc_w         #939                // String player kick
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: aload_0
7: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
10: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
13: astore_3
14: aload_3
15: ifnull        34
18: aload_3
19: aload_1
20: ifnonnull     29
23: invokestatic  #967                // InterfaceMethod net/kyori/adventure/text/Component.empty:()Lnet/kyori/adventure/text/TextComponent;
26: goto          30
29: aload_1
30: aload_2
31: invokevirtual #970                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.disconnect:(Lnet/kyori/adventure/text/Component;Lorg/bukkit/event/player/PlayerKickEvent$Cause;)V
34: return
```

## listPlayer(Lorg/bukkit/entity/Player;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket.updateListed(Ljava/util/UUID;Z)Lnet/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket;` — 없음
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ldc_w         #3369               // String hidden entity cannot be null
4: invokestatic  #788                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
12: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
15: ifnonnull     20
18: iconst_0
19: ireturn
20: aload_0
21: aload_1
22: invokevirtual #883                // Method canSee:(Lorg/bukkit/entity/Player;)Z
25: ifne          39
28: new           #3376               // class java/lang/IllegalStateException
31: dup
32: ldc_w         #3378               // String Player cannot see other player
35: invokespecial #3379               // Method java/lang/IllegalStateException."<init>":(Ljava/lang/String;)V
38: athrow
39: aload_0
40: getfield      #317                // Field unlistedEntities:Ljava/util/Set;
43: aload_1
44: invokeinterface #3366,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
49: invokeinterface #3250,  2         // InterfaceMethod java/util/Set.remove:(Ljava/lang/Object;)Z
54: ifeq          79
57: aload_0
58: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
61: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
64: aload_1
65: invokeinterface #3366,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
70: iconst_1
71: invokestatic  #3373               // Method net/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket.updateListed:(Ljava/util/UUID;Z)Lnet/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket;
74: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
77: iconst_1
78: ireturn
79: iconst_0
80: ireturn
```

## loadData()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/storage/PlayerDataStorage.load(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;` — 클래스 없음

```
0: aload_0
1: getfield      #415                // Field org/bukkit/craftbukkit/entity/CraftEntity.server:Lorg/bukkit/craftbukkit/CraftServer;
4: invokevirtual #420                // Method org/bukkit/craftbukkit/CraftServer.getHandle:()Lnet/minecraft/server/dedicated/DedicatedPlayerList;
7: getfield      #2431               // Field net/minecraft/server/players/PlayerList.playerIo:Lnet/minecraft/world/level/storage/PlayerDataStorage;
10: aload_0
11: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
14: invokevirtual #2437               // Method net/minecraft/world/level/storage/PlayerDataStorage.load:(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;
17: pop
18: return
```

## lookAt(DDDLio/papermc/paper/entity/LookAnchor;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/Vec3.<init>(DDD)V` — 구현
  - `net/minecraft/server/level/ServerPlayer.lookAt(Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;Lnet/minecraft/world/phys/Vec3;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: aload         7
6: invokestatic  #2176               // Method toNmsAnchor:(Lio/papermc/paper/entity/LookAnchor;)Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;
9: new           #2184               // class net/minecraft/world/phys/Vec3
12: dup
13: dload_1
14: dload_3
15: dload         5
17: invokespecial #2187               // Method net/minecraft/world/phys/Vec3."<init>":(DDD)V
20: invokevirtual #2190               // Method net/minecraft/server/level/ServerPlayer.lookAt:(Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;Lnet/minecraft/world/phys/Vec3;)V
23: return
```

## lookAt(Lorg/bukkit/entity/Entity;Lio/papermc/paper/entity/LookAnchor;Lio/papermc/paper/entity/LookAnchor;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.lookAt(Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: aload_2
5: invokestatic  #2176               // Method toNmsAnchor:(Lio/papermc/paper/entity/LookAnchor;)Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;
8: aload_1
9: checkcast     #413                // class org/bukkit/craftbukkit/entity/CraftEntity
12: invokevirtual #1389               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
15: aload_3
16: invokestatic  #2176               // Method toNmsAnchor:(Lio/papermc/paper/entity/LookAnchor;)Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;
19: invokevirtual #2179               // Method net/minecraft/server/level/ServerPlayer.lookAt:(Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/commands/arguments/EntityAnchorArgument$Anchor;)V
22: return
```

## openSign(Lorg/bukkit/block/Sign;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: getstatic     #4328               // Field org/bukkit/block/sign/Side.FRONT:Lorg/bukkit/block/sign/Side;
5: invokevirtual #4331               // Method openSign:(Lorg/bukkit/block/Sign;Lorg/bukkit/block/sign/Side;)V
8: return
```

## openSign(Lorg/bukkit/block/Sign;Lorg/bukkit/block/sign/Side;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: aload_0
2: aload_2
3: invokestatic  #4335               // Method org/bukkit/craftbukkit/block/CraftSign.openSign:(Lorg/bukkit/block/Sign;Lorg/bukkit/entity/Player;Lorg/bukkit/block/sign/Side;)V
6: return
```

## playNote(Lorg/bukkit/Location;BB)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: invokestatic  #1215               // Method org/bukkit/Instrument.getByType:(B)Lorg/bukkit/Instrument;
6: new           #1217               // class org/bukkit/Note
9: dup
10: iload_3
11: invokespecial #1218               // Method org/bukkit/Note."<init>":(I)V
14: invokevirtual #1221               // Method playNote:(Lorg/bukkit/Location;Lorg/bukkit/Instrument;Lorg/bukkit/Note;)V
17: return
```

## playNote(Lorg/bukkit/Location;Lorg/bukkit/Instrument;Lorg/bukkit/Note;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/properties/NoteBlockInstrument.isTunable()Z` — 없음
  - `net/minecraft/server/level/ServerPlayer.getRandom()Lnet/minecraft/util/RandomSource;` — 없음
  - `net/minecraft/util/RandomSource.nextLong()J` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSoundPacket.<init>(Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;DDDFFJ)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1132               // String Location cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #1225               // String Instrument cannot be null
27: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_3
31: ifnull        38
34: iconst_1
35: goto          39
38: iconst_0
39: ldc_w         #1227               // String Note cannot be null
42: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
45: aload_0
46: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
49: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
52: ifnonnull     56
55: return
56: aload_2
57: invokevirtual #1231               // Method org/bukkit/Instrument.getSound:()Lorg/bukkit/Sound;
60: astore        4
62: aload         4
64: ifnonnull     68
67: return
68: aload_2
69: ldc_w         #1235               // class net/minecraft/world/level/block/state/properties/NoteBlockInstrument
72: invokestatic  #1241               // Method org/bukkit/craftbukkit/block/data/CraftBlockData.toNMS:(Ljava/lang/Enum;Ljava/lang/Class;)Ljava/lang/Enum;
75: checkcast     #1235               // class net/minecraft/world/level/block/state/properties/NoteBlockInstrument
78: astore        5
80: aload         5
82: invokevirtual #1244               // Method net/minecraft/world/level/block/state/properties/NoteBlockInstrument.isTunable:()Z
85: ifeq          95
88: aload_3
89: invokevirtual #1247               // Method org/bukkit/Note.getPitch:()F
92: goto          96
95: fconst_1
96: fstore        6
98: aload_0
99: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
102: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
105: new           #1249               // class net/minecraft/network/protocol/game/ClientboundSoundPacket
108: dup
109: aload         4
111: invokestatic  #1255               // Method org/bukkit/craftbukkit/CraftSound.bukkitToMinecraftHolder:(Lorg/bukkit/Sound;)Lnet/minecraft/core/Holder;
114: getstatic     #1261               // Field net/minecraft/sounds/SoundSource.RECORDS:Lnet/minecraft/sounds/SoundSource;
117: aload_1
118: invokevirtual #1264               // Method org/bukkit/Location.getBlockX:()I
121: i2d
122: aload_1
123: invokevirtual #1267               // Method org/bukkit/Location.getBlockY:()I
126: i2d
127: aload_1
128: invokevirtual #1270               // Method org/bukkit/Location.getBlockZ:()I
131: i2d
132: ldc_w         #1271               // float 3.0f
135: fload         6
137: aload_0
138: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
141: invokevirtual #1275               // Method net/minecraft/server/level/ServerPlayer.getRandom:()Lnet/minecraft/util/RandomSource;
144: invokeinterface #1280,  1         // InterfaceMethod net/minecraft/util/RandomSource.nextLong:()J
149: invokespecial #1283               // Method net/minecraft/network/protocol/game/ClientboundSoundPacket."<init>":(Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;DDDFFJ)V
152: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
155: return
```

## removeAdditionalChatCompletions(Ljava/util/Collection;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket.<init>(Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;Ljava/util/List;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: new           #51                 // class net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket
10: dup
11: getstatic     #1128               // Field net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action.REMOVE:Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;
14: new           #1116               // class java/util/ArrayList
17: dup
18: aload_1
19: invokespecial #1118               // Method java/util/ArrayList."<init>":(Ljava/util/Collection;)V
22: invokespecial #1121               // Method net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket."<init>":(Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;Ljava/util/List;)V
25: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
28: return
```

## removeCustomChatCompletions(Ljava/util/Collection;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: getstatic     #1128               // Field net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action.REMOVE:Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;
5: invokevirtual #2106               // Method sendCustomChatCompletionPacket:(Ljava/util/Collection;Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;)V
8: return
```

## resetPlayerTime()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: lconst_0
2: iconst_1
3: invokevirtual #2671               // Method setPlayerTime:(JZ)V
6: return
```

## resetPlayerWeather()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.resetPlayerWeather()V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: invokevirtual #2702               // Method net/minecraft/server/level/ServerPlayer.resetPlayerWeather:()V
7: return
```

## retrieveCookie(Lorg/bukkit/NamespacedKey;)Ljava/util/concurrent/CompletableFuture;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/cookie/ClientboundCookieRequestPacket.<init>(Lnet/minecraft/resources/ResourceLocation;)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #554                // String Cookie key cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: new           #536                // class java/util/concurrent/CompletableFuture
18: dup
19: invokespecial #558                // Method java/util/concurrent/CompletableFuture."<init>":()V
22: astore_2
23: aload_1
24: invokestatic  #564                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
27: astore_3
28: aload_0
29: getfield      #340                // Field requestedCookies:Ljava/util/Queue;
32: new           #16                 // class org/bukkit/craftbukkit/entity/CraftPlayer$CookieFuture
35: dup
36: aload_3
37: aload_2
38: invokespecial #567                // Method org/bukkit/craftbukkit/entity/CraftPlayer$CookieFuture."<init>":(Lnet/minecraft/resources/ResourceLocation;Ljava/util/concurrent/CompletableFuture;)V
41: invokeinterface #570,  2          // InterfaceMethod java/util/Queue.add:(Ljava/lang/Object;)Z
46: pop
47: aload_0
48: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
51: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
54: new           #572                // class net/minecraft/network/protocol/cookie/ClientboundCookieRequestPacket
57: dup
58: aload_3
59: invokespecial #575                // Method net/minecraft/network/protocol/cookie/ClientboundCookieRequestPacket."<init>":(Lnet/minecraft/resources/ResourceLocation;)V
62: invokeinterface #579,  2          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.sendPacket:(Lnet/minecraft/network/protocol/Packet;)V
67: aload_2
68: areturn
```

## saveData()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/storage/PlayerDataStorage.save(Lnet/minecraft/world/entity/player/Player;)V` — 클래스 없음

```
0: aload_0
1: getfield      #415                // Field org/bukkit/craftbukkit/entity/CraftEntity.server:Lorg/bukkit/craftbukkit/CraftServer;
4: invokevirtual #420                // Method org/bukkit/craftbukkit/CraftServer.getHandle:()Lnet/minecraft/server/dedicated/DedicatedPlayerList;
7: getfield      #2431               // Field net/minecraft/server/players/PlayerList.playerIo:Lnet/minecraft/world/level/storage/PlayerDataStorage;
10: aload_0
11: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
14: invokevirtual #2442               // Method net/minecraft/world/level/storage/PlayerDataStorage.save:(Lnet/minecraft/world/entity/player/Player;)V
17: return
```

## sendActionBar([Lnet/md_5/bungee/api/chat/BaseComponent;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundSetActionBarTextPacket.<init>(Lnet/minecraft/network/chat/Component;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     11
10: return
11: new           #683                // class net/minecraft/network/protocol/game/ClientboundSetActionBarTextPacket
14: dup
15: aload_1
16: invokestatic  #689                // Method net/md_5/bungee/chat/ComponentSerializer.toString:([Lnet/md_5/bungee/api/chat/BaseComponent;)Ljava/lang/String;
19: invokestatic  #693                // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromJSON:(Ljava/lang/String;)Lnet/minecraft/network/chat/Component;
22: invokespecial #695                // Method net/minecraft/network/protocol/game/ClientboundSetActionBarTextPacket."<init>":(Lnet/minecraft/network/chat/Component;)V
25: astore_2
26: aload_0
27: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
30: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
33: aload_2
34: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
37: return
```

## sendBlockChange(Lorg/bukkit/Location;Lorg/bukkit/Material;B)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundBlockUpdatePacket.<init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     11
10: return
11: new           #1512               // class net/minecraft/network/protocol/game/ClientboundBlockUpdatePacket
14: dup
15: aload_1
16: invokestatic  #1140               // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
19: aload_2
20: iload_3
21: invokestatic  #1518               // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/Material;B)Lnet/minecraft/world/level/block/state/BlockState;
24: invokespecial #1521               // Method net/minecraft/network/protocol/game/ClientboundBlockUpdatePacket."<init>":(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V
27: astore        4
29: aload_0
30: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
33: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
36: aload         4
38: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
41: return
```

## sendBlockChanges(Ljava/util/Collection;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/SectionPos.of(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/SectionPos;` — 구현
  - `net/minecraft/core/SectionPos.sectionRelativePos(Lnet/minecraft/core/BlockPos;)S` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSectionBlocksUpdatePacket.<init>(Lnet/minecraft/core/SectionPos;Lit/unimi/dsi/fastutil/shorts/ShortSet;[Lnet/minecraft/world/level/block/state/BlockState;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1619               // String blocks must not be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
19: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
22: ifnull        34
25: aload_1
26: invokeinterface #1622,  1         // InterfaceMethod java/util/Collection.isEmpty:()Z
31: ifeq          35
34: return
35: new           #312                // class java/util/HashMap
38: dup
39: invokespecial #313                // Method java/util/HashMap."<init>":()V
42: astore_2
43: aload_1
44: invokeinterface #1623,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
49: astore_3
50: aload_3
51: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
56: ifeq          144
59: aload_3
60: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
65: checkcast     #1625               // class org/bukkit/block/BlockState
68: astore        4
70: aload         4
72: checkcast     #1627               // class org/bukkit/craftbukkit/block/CraftBlockState
75: astore        5
77: aload         5
79: invokevirtual #1631               // Method org/bukkit/craftbukkit/block/CraftBlockState.getPosition:()Lnet/minecraft/core/BlockPos;
82: astore        6
84: aload         6
86: invokestatic  #1561               // Method net/minecraft/core/SectionPos.of:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/SectionPos;
89: astore        7
91: aload_2
92: aload         7
94: invokedynamic #1638,  0           // InvokeDynamic #1:apply:()Ljava/util/function/Function;
99: invokeinterface #1583,  3         // InterfaceMethod java/util/Map.computeIfAbsent:(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;
104: checkcast     #14                 // class org/bukkit/craftbukkit/entity/CraftPlayer$ChunkSectionChanges
107: astore        8
109: aload         8
111: invokevirtual #1642               // Method org/bukkit/craftbukkit/entity/CraftPlayer$ChunkSectionChanges.positions:()Lit/unimi/dsi/fastutil/shorts/ShortSet;
114: aload         6
116: invokestatic  #1589               // Method net/minecraft/core/SectionPos.sectionRelativePos:(Lnet/minecraft/core/BlockPos;)S
119: invokeinterface #1647,  2         // InterfaceMethod it/unimi/dsi/fastutil/shorts/ShortSet.add:(S)Z
124: pop
125: aload         8
127: invokevirtual #1650               // Method org/bukkit/craftbukkit/entity/CraftPlayer$ChunkSectionChanges.blockData:()Ljava/util/List;
130: aload         5
132: invokevirtual #1652               // Method org/bukkit/craftbukkit/block/CraftBlockState.getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
135: invokeinterface #1653,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
140: pop
141: goto          50
144: aload_2
145: invokeinterface #1537,  1         // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
150: invokeinterface #1540,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
155: astore_3
156: aload_3
157: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
162: ifeq          245
165: aload_3
166: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
171: checkcast     #53                 // class java/util/Map$Entry
174: astore        4
176: aload         4
178: invokeinterface #1543,  1         // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
183: checkcast     #14                 // class org/bukkit/craftbukkit/entity/CraftPlayer$ChunkSectionChanges
186: astore        5
188: new           #1595               // class net/minecraft/network/protocol/game/ClientboundSectionBlocksUpdatePacket
191: dup
192: aload         4
194: invokeinterface #1547,  1         // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
199: checkcast     #1557               // class net/minecraft/core/SectionPos
202: aload         5
204: invokevirtual #1642               // Method org/bukkit/craftbukkit/entity/CraftPlayer$ChunkSectionChanges.positions:()Lit/unimi/dsi/fastutil/shorts/ShortSet;
207: aload         5
... (생략)
```

## sendBlockChanges(Ljava/util/Collection;Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #1691               // Method sendBlockChanges:(Ljava/util/Collection;)V
5: return
```

## sendBlockDamage(Lorg/bukkit/Location;F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: fload_2
3: aload_0
4: invokevirtual #930                // Method getEntityId:()I
7: invokevirtual #1697               // Method sendBlockDamage:(Lorg/bukkit/Location;FI)V
10: return
```

## sendBlockDamage(Lorg/bukkit/Location;FI)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundBlockDestructionPacket.<init>(ILnet/minecraft/core/BlockPos;I)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1705               // String loc must not be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: fload_2
16: f2d
17: dconst_0
18: dcmpl
19: iflt          33
22: fload_2
23: f2d
24: dconst_1
25: dcmpg
26: ifgt          33
29: iconst_1
30: goto          34
33: iconst_0
34: ldc_w         #1707               // String progress must be between 0.0 and 1.0 (inclusive)
37: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
40: aload_0
41: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
44: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
47: ifnonnull     51
50: return
51: ldc_w         #1708               // float 9.0f
54: fload_2
55: fmul
56: f2i
57: istore        4
59: fload_2
60: fconst_0
61: fcmpl
62: ifne          68
65: iconst_m1
66: istore        4
68: new           #1710               // class net/minecraft/network/protocol/game/ClientboundBlockDestructionPacket
71: dup
72: iload_3
73: aload_1
74: invokestatic  #1140               // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
77: iload         4
79: invokespecial #1713               // Method net/minecraft/network/protocol/game/ClientboundBlockDestructionPacket."<init>":(ILnet/minecraft/core/BlockPos;I)V
82: astore        5
84: aload_0
85: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
88: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
91: aload         5
93: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
96: return
```

## sendBlockDamage(Lorg/bukkit/Location;FLorg/bukkit/entity/Entity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_3
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1701               // String source must not be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: aload_1
17: fload_2
18: aload_3
19: invokeinterface #1702,  1         // InterfaceMethod org/bukkit/entity/Entity.getEntityId:()I
24: invokevirtual #1697               // Method sendBlockDamage:(Lorg/bukkit/Location;FI)V
27: return
```

## sendEntityEffect(Lorg/bukkit/EntityEffect;Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundEntityEventPacket.<init>(Lnet/minecraft/world/entity/Entity;B)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnull        18
10: aload_1
11: aload_2
12: invokevirtual #4882               // Method org/bukkit/EntityEffect.isApplicableTo:(Lorg/bukkit/entity/Entity;)Z
15: ifne          19
18: return
19: aload_0
20: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
23: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
26: new           #4884               // class net/minecraft/network/protocol/game/ClientboundEntityEventPacket
29: dup
30: aload_2
31: checkcast     #413                // class org/bukkit/craftbukkit/entity/CraftEntity
34: invokevirtual #1389               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
37: aload_1
38: invokevirtual #4886               // Method org/bukkit/EntityEffect.getData:()B
41: invokespecial #4889               // Method net/minecraft/network/protocol/game/ClientboundEntityEventPacket."<init>":(Lnet/minecraft/world/entity/Entity;B)V
44: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
47: return
```

## sendEquipmentChange(Lorg/bukkit/entity/LivingEntity;Ljava/util/Map;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundSetEquipmentPacket.<init>(ILjava/util/List;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1380               // String Entity cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #1871               // String items cannot be null
27: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_0
31: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
34: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
37: ifnonnull     41
40: return
41: new           #1116               // class java/util/ArrayList
44: dup
45: aload_2
46: invokeinterface #1872,  1         // InterfaceMethod java/util/Map.size:()I
51: invokespecial #1720               // Method java/util/ArrayList."<init>":(I)V
54: astore_3
55: aload_2
56: invokeinterface #1537,  1         // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
61: invokeinterface #1540,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
66: astore        4
68: aload         4
70: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
75: ifeq          153
78: aload         4
80: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
85: checkcast     #53                 // class java/util/Map$Entry
88: astore        5
90: aload         5
92: invokeinterface #1547,  1         // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
97: checkcast     #1874               // class org/bukkit/inventory/EquipmentSlot
100: astore        6
102: aload         6
104: ifnull        111
107: iconst_1
108: goto          112
111: iconst_0
112: ldc_w         #1876               // String Cannot set null EquipmentSlot
115: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
118: aload_3
119: new           #1878               // class com/mojang/datafixers/util/Pair
122: dup
123: aload         6
125: invokestatic  #1884               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getNMS:(Lorg/bukkit/inventory/EquipmentSlot;)Lnet/minecraft/world/entity/EquipmentSlot;
128: aload         5
130: invokeinterface #1543,  1         // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
135: checkcast     #1886               // class org/bukkit/inventory/ItemStack
138: invokestatic  #1892               // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
141: invokespecial #1895               // Method com/mojang/datafixers/util/Pair."<init>":(Ljava/lang/Object;Ljava/lang/Object;)V
144: invokeinterface #1653,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
149: pop
150: goto          68
153: aload_0
154: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
157: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
160: new           #1897               // class net/minecraft/network/protocol/game/ClientboundSetEquipmentPacket
163: dup
164: aload_1
165: invokeinterface #1900,  1         // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
170: aload_3
171: invokespecial #1903               // Method net/minecraft/network/protocol/game/ClientboundSetEquipmentPacket."<init>":(ILjava/util/List;)V
174: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
177: return
```

## sendEquipmentChange(Lorg/bukkit/entity/LivingEntity;Lorg/bukkit/inventory/EquipmentSlot;Lorg/bukkit/inventory/ItemStack;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: aload_3
4: invokestatic  #1860               // Method java/util/Collections.singletonMap:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;
7: invokevirtual #1863               // Method sendEquipmentChange:(Lorg/bukkit/entity/LivingEntity;Ljava/util/Map;)V
10: return
```

## sendHurtAnimation(F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: fload_1
2: aload_0
3: invokevirtual #2069               // Method sendHurtAnimation:(FLorg/bukkit/entity/Entity;)V
6: return
```

## sendLinks(Lorg/bukkit/ServerLinks;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/ServerLinks.untrust()Ljava/util/List;` — 없음
  - `net/minecraft/network/protocol/common/ClientboundServerLinksPacket.<init>(Ljava/util/List;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     11
10: return
11: aload_1
12: ifnull        19
15: iconst_1
16: goto          20
19: iconst_0
20: ldc_w         #2082               // String links cannot be null
23: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
26: aload_1
27: checkcast     #2084               // class org/bukkit/craftbukkit/CraftServerLinks
30: invokevirtual #2088               // Method org/bukkit/craftbukkit/CraftServerLinks.getServerLinks:()Lnet/minecraft/server/ServerLinks;
33: astore_2
34: aload_0
35: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
38: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
41: new           #2090               // class net/minecraft/network/protocol/common/ClientboundServerLinksPacket
44: dup
45: aload_2
46: invokevirtual #2095               // Method net/minecraft/server/ServerLinks.untrust:()Ljava/util/List;
49: invokespecial #2098               // Method net/minecraft/network/protocol/common/ClientboundServerLinksPacket."<init>":(Ljava/util/List;)V
52: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
55: return
```

## sendMap(Lorg/bukkit/map/MapView;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/saveddata/maps/MapDecoration.<init>(Lnet/minecraft/core/Holder;BBBLjava/util/Optional;)V` — 구현
  - `net/minecraft/world/level/saveddata/maps/MapId.<init>(I)V` — 구현
  - `net/minecraft/world/level/saveddata/maps/MapItemSavedData$MapPatch.<init>(IIII[B)V` — 구현
  - `net/minecraft/network/protocol/game/ClientboundMapItemDataPacket.<init>(Lnet/minecraft/world/level/saveddata/maps/MapId;BZLjava/util/Collection;Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData$MapPatch;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     11
10: return
11: aload_1
12: checkcast     #1991               // class org/bukkit/craftbukkit/map/CraftMapView
15: aload_0
16: invokevirtual #1995               // Method org/bukkit/craftbukkit/map/CraftMapView.render:(Lorg/bukkit/craftbukkit/entity/CraftPlayer;)Lorg/bukkit/craftbukkit/map/RenderData;
19: astore_2
20: new           #1116               // class java/util/ArrayList
23: dup
24: invokespecial #1996               // Method java/util/ArrayList."<init>":()V
27: astore_3
28: aload_2
29: getfield      #2002               // Field org/bukkit/craftbukkit/map/RenderData.cursors:Ljava/util/ArrayList;
32: invokevirtual #2003               // Method java/util/ArrayList.iterator:()Ljava/util/Iterator;
35: astore        4
37: aload         4
39: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
44: ifeq          115
47: aload         4
49: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
54: checkcast     #66                 // class org/bukkit/map/MapCursor
57: astore        5
59: aload         5
61: invokevirtual #2006               // Method org/bukkit/map/MapCursor.isVisible:()Z
64: ifeq          112
67: aload_3
68: new           #2008               // class net/minecraft/world/level/saveddata/maps/MapDecoration
71: dup
72: aload         5
74: invokevirtual #2011               // Method org/bukkit/map/MapCursor.getType:()Lorg/bukkit/map/MapCursor$Type;
77: invokestatic  #2014               // Method org/bukkit/craftbukkit/map/CraftMapCursor$CraftType.bukkitToMinecraftHolder:(Lorg/bukkit/map/MapCursor$Type;)Lnet/minecraft/core/Holder;
80: aload         5
82: invokevirtual #2016               // Method org/bukkit/map/MapCursor.getX:()B
85: aload         5
87: invokevirtual #2018               // Method org/bukkit/map/MapCursor.getY:()B
90: aload         5
92: invokevirtual #2021               // Method org/bukkit/map/MapCursor.getDirection:()B
95: aload         5
97: invokevirtual #2024               // Method org/bukkit/map/MapCursor.getCaption:()Ljava/lang/String;
100: invokestatic  #2028               // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromStringOrOptional:(Ljava/lang/String;)Ljava/util/Optional;
103: invokespecial #2031               // Method net/minecraft/world/level/saveddata/maps/MapDecoration."<init>":(Lnet/minecraft/core/Holder;BBBLjava/util/Optional;)V
106: invokeinterface #2032,  2         // InterfaceMethod java/util/Collection.add:(Ljava/lang/Object;)Z
111: pop
112: goto          37
115: new           #2034               // class net/minecraft/network/protocol/game/ClientboundMapItemDataPacket
118: dup
119: new           #2036               // class net/minecraft/world/level/saveddata/maps/MapId
122: dup
123: aload_1
124: invokeinterface #2037,  1         // InterfaceMethod org/bukkit/map/MapView.getId:()I
129: invokespecial #2038               // Method net/minecraft/world/level/saveddata/maps/MapId."<init>":(I)V
132: aload_1
133: invokeinterface #2042,  1         // InterfaceMethod org/bukkit/map/MapView.getScale:()Lorg/bukkit/map/MapView$Scale;
138: invokevirtual #2044               // Method org/bukkit/map/MapView$Scale.getValue:()B
141: aload_1
142: invokeinterface #2047,  1         // InterfaceMethod org/bukkit/map/MapView.isLocked:()Z
147: aload_3
148: new           #79                 // class net/minecraft/world/level/saveddata/maps/MapItemSavedData$MapPatch
151: dup
152: iconst_0
153: iconst_0
154: sipush        128
157: sipush        128
160: aload_2
161: getfield      #2050               // Field org/bukkit/craftbukkit/map/RenderData.buffer:[B
164: invokespecial #2053               // Method net/minecraft/world/level/saveddata/maps/MapItemSavedData$MapPatch."<init>":(IIII[B)V
167: invokespecial #2056               // Method net/minecraft/network/protocol/game/ClientboundMapItemDataPacket."<init>":(Lnet/minecraft/world/level/saveddata/maps/MapId;BZLjava/util/Collection;Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData$MapPatch;)V
170: astore        4
172: aload_0
173: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
176: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
179: aload         4
181: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
184: return
```

## sendMultiBlockChange(Ljava/util/Map;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/SectionPos.of(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/SectionPos;` — 구현
  - `net/minecraft/core/SectionPos.sectionRelativePos(Lnet/minecraft/core/BlockPos;)S` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSectionBlocksUpdatePacket.<init>(Lnet/minecraft/core/SectionPos;Lit/unimi/dsi/fastutil/shorts/Short2ObjectMap;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
7: ifnonnull     11
10: return
11: new           #312                // class java/util/HashMap
14: dup
15: invokespecial #313                // Method java/util/HashMap."<init>":()V
18: astore_2
19: aload_1
20: invokeinterface #1537,  1         // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
25: invokeinterface #1540,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
30: astore_3
31: aload_3
32: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
37: ifeq          127
40: aload_3
41: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
46: checkcast     #53                 // class java/util/Map$Entry
49: astore        4
51: aload         4
53: invokeinterface #1543,  1         // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
58: checkcast     #1545               // class org/bukkit/block/data/BlockData
61: astore        5
63: aload         4
65: invokeinterface #1547,  1         // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
70: checkcast     #1549               // class io/papermc/paper/math/Position
73: invokestatic  #1555               // Method io/papermc/paper/util/MCUtil.toBlockPos:(Lio/papermc/paper/math/Position;)Lnet/minecraft/core/BlockPos;
76: astore        6
78: aload         6
80: invokestatic  #1561               // Method net/minecraft/core/SectionPos.of:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/SectionPos;
83: astore        7
85: aload_2
86: aload         7
88: invokedynamic #1579,  0           // InvokeDynamic #0:apply:()Ljava/util/function/Function;
93: invokeinterface #1583,  3         // InterfaceMethod java/util/Map.computeIfAbsent:(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;
98: checkcast     #1585               // class it/unimi/dsi/fastutil/shorts/Short2ObjectMap
101: astore        8
103: aload         8
105: aload         6
107: invokestatic  #1589               // Method net/minecraft/core/SectionPos.sectionRelativePos:(Lnet/minecraft/core/BlockPos;)S
110: aload         5
112: checkcast     #1237               // class org/bukkit/craftbukkit/block/data/CraftBlockData
115: invokevirtual #1529               // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
118: invokeinterface #1593,  3         // InterfaceMethod it/unimi/dsi/fastutil/shorts/Short2ObjectMap.put:(SLjava/lang/Object;)Ljava/lang/Object;
123: pop
124: goto          31
127: aload_2
128: invokeinterface #1537,  1         // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
133: invokeinterface #1540,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
138: astore_3
139: aload_3
140: invokeinterface #872,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
145: ifeq          211
148: aload_3
149: invokeinterface #875,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
154: checkcast     #53                 // class java/util/Map$Entry
157: astore        4
159: aload         4
161: invokeinterface #1547,  1         // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
166: checkcast     #1557               // class net/minecraft/core/SectionPos
169: astore        5
171: aload         4
173: invokeinterface #1543,  1         // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
178: checkcast     #1585               // class it/unimi/dsi/fastutil/shorts/Short2ObjectMap
181: astore        6
183: new           #1595               // class net/minecraft/network/protocol/game/ClientboundSectionBlocksUpdatePacket
186: dup
187: aload         5
189: aload         6
191: invokespecial #1598               // Method net/minecraft/network/protocol/game/ClientboundSectionBlocksUpdatePacket."<init>":(Lnet/minecraft/core/SectionPos;Lit/unimi/dsi/fastutil/shorts/Short2ObjectMap;)V
194: astore        7
196: aload_0
197: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
200: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
203: aload         7
205: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
208: goto          139
211: return
```

## sendOpLevel(B)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getServer()Lnet/minecraft/server/MinecraftServer;` — 없음
  - `net/minecraft/server/MinecraftServer.getPlayerList()Lnet/minecraft/server/players/PlayerList;` — 구현
  - `net/minecraft/server/players/PlayerList.sendPlayerPermissionLevel(Lnet/minecraft/server/level/ServerPlayer;IZ)V` — 없음

```
0: iload_1
1: iflt          13
4: iload_1
5: iconst_4
6: if_icmpgt     13
9: iconst_1
10: goto          14
13: iconst_0
14: ldc_w         #1090               // String Level must be within [0, 4]
17: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
20: aload_0
21: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
24: invokevirtual #1094               // Method net/minecraft/server/level/ServerPlayer.getServer:()Lnet/minecraft/server/MinecraftServer;
27: invokevirtual #1100               // Method net/minecraft/server/MinecraftServer.getPlayerList:()Lnet/minecraft/server/players/PlayerList;
30: aload_0
31: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
34: iload_1
35: iconst_0
36: invokevirtual #1104               // Method net/minecraft/server/players/PlayerList.sendPlayerPermissionLevel:(Lnet/minecraft/server/level/ServerPlayer;IZ)V
39: return
```

## sendPotionEffectChange(Lorg/bukkit/entity/LivingEntity;Lorg/bukkit/potion/PotionEffect;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundUpdateMobEffectPacket.<init>(ILnet/minecraft/world/effect/MobEffectInstance;Z)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1380               // String Entity cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #1422               // String Effect cannot be null
27: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_0
31: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
34: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
37: ifnonnull     41
40: return
41: aload_0
42: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
45: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
48: new           #1912               // class net/minecraft/network/protocol/game/ClientboundUpdateMobEffectPacket
51: dup
52: aload_1
53: invokeinterface #1900,  1         // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
58: aload_2
59: invokestatic  #1918               // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.fromBukkit:(Lorg/bukkit/potion/PotionEffect;)Lnet/minecraft/world/effect/MobEffectInstance;
62: iconst_1
63: invokespecial #1921               // Method net/minecraft/network/protocol/game/ClientboundUpdateMobEffectPacket."<init>":(ILnet/minecraft/world/effect/MobEffectInstance;Z)V
66: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
69: return
```

## sendPotionEffectChangeRemove(Lorg/bukkit/entity/LivingEntity;Lorg/bukkit/potion/PotionEffectType;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundRemoveMobEffectPacket.<init>(ILnet/minecraft/core/Holder;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1380               // String Entity cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #1926               // String Type cannot be null
27: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_0
31: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
34: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
37: ifnonnull     41
40: return
41: aload_0
42: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
45: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
48: new           #1928               // class net/minecraft/network/protocol/game/ClientboundRemoveMobEffectPacket
51: dup
52: aload_1
53: invokeinterface #1900,  1         // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
58: aload_2
59: invokestatic  #1933               // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
62: invokespecial #1936               // Method net/minecraft/network/protocol/game/ClientboundRemoveMobEffectPacket."<init>":(ILnet/minecraft/core/Holder;)V
65: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
68: return
```

## setAffectsSpawning(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: iload_1
5: putfield      #4270               // Field net/minecraft/world/entity/player/Player.affectsSpawning:Z
8: return
```

## setCustomChatCompletions(Ljava/util/Collection;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: getstatic     #2111               // Field net/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action.SET:Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;
5: invokevirtual #2106               // Method sendCustomChatCompletionPacket:(Ljava/util/Collection;Lnet/minecraft/network/protocol/game/ClientboundCustomChatCompletionsPacket$Action;)V
8: return
```

## setExpCooldown(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: aload_0
5: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
8: iload_1
9: getstatic     #2689               // Field org/bukkit/event/player/PlayerExpCooldownChangeEvent$ChangeReason.PLUGIN:Lorg/bukkit/event/player/PlayerExpCooldownChangeEvent$ChangeReason;
12: invokestatic  #2695               // Method org/bukkit/craftbukkit/event/CraftEventFactory.callPlayerXpCooldownEvent:(Lnet/minecraft/world/entity/player/Player;ILorg/bukkit/event/player/PlayerExpCooldownChangeEvent$ChangeReason;)Lorg/bukkit/event/player/PlayerExpCooldownChangeEvent;
15: invokevirtual #2698               // Method org/bukkit/event/player/PlayerExpCooldownChangeEvent.getNewCooldown:()I
18: putfield      #2685               // Field net/minecraft/world/entity/player/Player.takeXpDelay:I
21: return
```

## setHealthScaled(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #325                // Field scaledHealth:Z
4: aload_0
5: iload_1
6: dup_x1
7: putfield      #325                // Field scaledHealth:Z
10: if_icmpeq     17
13: aload_0
14: invokevirtual #4004               // Method updateScaledHealth:()V
17: return
```

## setPlayerTime(JZ)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: lload_1
5: putfield      #2658               // Field net/minecraft/server/level/ServerPlayer.timeOffset:J
8: aload_0
9: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
12: iload_3
13: putfield      #2661               // Field net/minecraft/server/level/ServerPlayer.relativeTime:Z
16: return
```

## setPlayerWeather(Lorg/bukkit/WeatherType;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.setPlayerWeather(Lorg/bukkit/WeatherType;Z)V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: aload_1
5: iconst_1
6: invokevirtual #2676               // Method net/minecraft/server/level/ServerPlayer.setPlayerWeather:(Lorg/bukkit/WeatherType;Z)V
9: return
```

## setSleepingIgnored(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.updateSleepingPlayerList()V` — 없음

```
0: aload_0
1: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
4: iload_1
5: putfield      #2452               // Field net/minecraft/world/entity/player/Player.fauxSleeping:Z
8: aload_0
9: invokevirtual #1482               // Method getWorld:()Lorg/bukkit/World;
12: checkcast     #2348               // class org/bukkit/craftbukkit/CraftWorld
15: invokevirtual #2351               // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
18: invokevirtual #2455               // Method net/minecraft/server/level/ServerLevel.updateSleepingPlayerList:()V
21: return
```

## setSpectatorTarget(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.setCamera(Lnet/minecraft/world/entity/Entity;)V` — 없음

```
0: aload_0
1: invokevirtual #4136               // Method getGameMode:()Lorg/bukkit/GameMode;
4: getstatic     #4139               // Field org/bukkit/GameMode.SPECTATOR:Lorg/bukkit/GameMode;
7: if_acmpne     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc_w         #4141               // String Player must be in spectator mode
18: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
21: aload_0
22: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
25: aload_1
26: ifnonnull     33
29: aconst_null
30: goto          40
33: aload_1
34: checkcast     #413                // class org/bukkit/craftbukkit/entity/CraftEntity
37: invokevirtual #1389               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
40: invokevirtual #4144               // Method net/minecraft/server/level/ServerPlayer.setCamera:(Lnet/minecraft/world/entity/Entity;)V
43: return
```

## setTexturePack(Ljava/lang/String;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #3569               // Method setResourcePack:(Ljava/lang/String;)V
5: return
```

## setWorldBorder(Lorg/bukkit/WorldBorder;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/border/WorldBorder.removeListener(Lnet/minecraft/world/level/border/BorderChangeListener;)V` — 없음
  - `net/minecraft/world/level/border/WorldBorder.addListener(Lnet/minecraft/world/level/border/BorderChangeListener;)V` — 없음
  - `net/minecraft/network/protocol/game/ClientboundSetBorderSizePacket.<init>(Lnet/minecraft/world/level/border/WorldBorder;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음
  - `net/minecraft/network/protocol/game/ClientboundSetBorderLerpSizePacket.<init>(Lnet/minecraft/world/level/border/WorldBorder;)V` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSetBorderCenterPacket.<init>(Lnet/minecraft/world/level/border/WorldBorder;)V` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSetBorderWarningDelayPacket.<init>(Lnet/minecraft/world/level/border/WorldBorder;)V` — 구현
  - `net/minecraft/network/protocol/game/ClientboundSetBorderWarningDistancePacket.<init>(Lnet/minecraft/world/level/border/WorldBorder;)V` — 구현

```
0: aload_1
1: checkcast     #1943               // class org/bukkit/craftbukkit/CraftWorldBorder
4: astore_2
5: aload_1
6: ifnull        43
9: aload_2
10: invokevirtual #1946               // Method org/bukkit/craftbukkit/CraftWorldBorder.isVirtual:()Z
13: ifne          43
16: aload_2
17: invokevirtual #1947               // Method org/bukkit/craftbukkit/CraftWorldBorder.getWorld:()Lorg/bukkit/World;
20: aload_0
21: invokevirtual #1482               // Method getWorld:()Lorg/bukkit/World;
24: invokeinterface #1485,  2         // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
29: ifne          43
32: new           #392                // class java/lang/UnsupportedOperationException
35: dup
36: ldc_w         #1949               // String Cannot set player world border to that of another world
39: invokespecial #407                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
42: athrow
43: aload_0
44: getfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
47: ifnull        64
50: aload_0
51: getfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
54: invokevirtual #1952               // Method org/bukkit/craftbukkit/CraftWorldBorder.getHandle:()Lnet/minecraft/world/level/border/WorldBorder;
57: aload_0
58: getfield      #335                // Field clientWorldBorderListener:Lnet/minecraft/world/level/border/BorderChangeListener;
61: invokevirtual #1958               // Method net/minecraft/world/level/border/WorldBorder.removeListener:(Lnet/minecraft/world/level/border/BorderChangeListener;)V
64: aload_2
65: ifnull        75
68: aload_2
69: invokevirtual #1946               // Method org/bukkit/craftbukkit/CraftWorldBorder.isVirtual:()Z
72: ifne          99
75: aload_0
76: aconst_null
77: putfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
80: aload_0
81: invokevirtual #1482               // Method getWorld:()Lorg/bukkit/World;
84: invokeinterface #1960,  1         // InterfaceMethod org/bukkit/World.getWorldBorder:()Lorg/bukkit/WorldBorder;
89: checkcast     #1943               // class org/bukkit/craftbukkit/CraftWorldBorder
92: invokevirtual #1952               // Method org/bukkit/craftbukkit/CraftWorldBorder.getHandle:()Lnet/minecraft/world/level/border/WorldBorder;
95: astore_3
96: goto          126
99: aload_0
100: aload_2
101: putfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
104: aload_0
105: getfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
108: invokevirtual #1952               // Method org/bukkit/craftbukkit/CraftWorldBorder.getHandle:()Lnet/minecraft/world/level/border/WorldBorder;
111: aload_0
112: getfield      #335                // Field clientWorldBorderListener:Lnet/minecraft/world/level/border/BorderChangeListener;
115: invokevirtual #1963               // Method net/minecraft/world/level/border/WorldBorder.addListener:(Lnet/minecraft/world/level/border/BorderChangeListener;)V
118: aload_0
119: getfield      #329                // Field clientWorldBorder:Lorg/bukkit/craftbukkit/CraftWorldBorder;
122: invokevirtual #1952               // Method org/bukkit/craftbukkit/CraftWorldBorder.getHandle:()Lnet/minecraft/world/level/border/WorldBorder;
125: astore_3
126: aload_0
127: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
130: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
133: astore        4
135: aload         4
137: new           #1965               // class net/minecraft/network/protocol/game/ClientboundSetBorderSizePacket
140: dup
141: aload_3
142: invokespecial #1968               // Method net/minecraft/network/protocol/game/ClientboundSetBorderSizePacket."<init>":(Lnet/minecraft/world/level/border/WorldBorder;)V
145: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
148: aload         4
150: new           #1970               // class net/minecraft/network/protocol/game/ClientboundSetBorderLerpSizePacket
153: dup
154: aload_3
155: invokespecial #1971               // Method net/minecraft/network/protocol/game/ClientboundSetBorderLerpSizePacket."<init>":(Lnet/minecraft/world/level/border/WorldBorder;)V
158: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
161: aload         4
163: new           #1973               // class net/minecraft/network/protocol/game/ClientboundSetBorderCenterPacket
166: dup
167: aload_3
168: invokespecial #1974               // Method net/minecraft/network/protocol/game/ClientboundSetBorderCenterPacket."<init>":(Lnet/minecraft/world/level/border/WorldBorder;)V
171: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
174: aload         4
176: new           #1976               // class net/minecraft/network/protocol/game/ClientboundSetBorderWarningDelayPacket
... (생략)
```

## storeCookie(Lorg/bukkit/NamespacedKey;[B)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/common/ClientboundStoreCookiePacket.<init>(Lnet/minecraft/resources/ResourceLocation;[B)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #554                // String Cookie key cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #587                // String Cookie value cannot be null
27: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_2
31: arraylength
32: sipush        5120
35: if_icmpgt     42
38: iconst_1
39: goto          43
42: iconst_0
43: ldc_w         #589                // String Cookie value too large, must be smaller than 5120 bytes
46: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
49: aload_0
50: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
53: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
56: invokeinterface #593,  1          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.getProtocol:()Lnet/minecraft/network/ConnectionProtocol;
61: getstatic     #599                // Field net/minecraft/network/ConnectionProtocol.CONFIGURATION:Lnet/minecraft/network/ConnectionProtocol;
64: if_acmpeq     85
67: aload_0
68: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
71: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
74: invokeinterface #593,  1          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.getProtocol:()Lnet/minecraft/network/ConnectionProtocol;
79: getstatic     #602                // Field net/minecraft/network/ConnectionProtocol.PLAY:Lnet/minecraft/network/ConnectionProtocol;
82: if_acmpne     89
85: iconst_1
86: goto          90
89: iconst_0
90: ldc_w         #604                // String Can only store cookie in CONFIGURATION or PLAY protocol.
93: invokestatic  #526                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
96: aload_0
97: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
100: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
103: new           #606                // class net/minecraft/network/protocol/common/ClientboundStoreCookiePacket
106: dup
107: aload_1
108: invokestatic  #564                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
111: aload_2
112: invokespecial #609                // Method net/minecraft/network/protocol/common/ClientboundStoreCookiePacket."<init>":(Lnet/minecraft/resources/ResourceLocation;[B)V
115: invokeinterface #579,  2          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.sendPacket:(Lnet/minecraft/network/protocol/Packet;)V
120: return
```

## transfer(Ljava/lang/String;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/common/ClientboundTransferPacket.<init>(Ljava/lang/String;I)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #614                // String Host cannot be null
12: invokestatic  #557                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
19: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
22: invokeinterface #593,  1          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.getProtocol:()Lnet/minecraft/network/ConnectionProtocol;
27: getstatic     #599                // Field net/minecraft/network/ConnectionProtocol.CONFIGURATION:Lnet/minecraft/network/ConnectionProtocol;
30: if_acmpeq     51
33: aload_0
34: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
37: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
40: invokeinterface #593,  1          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.getProtocol:()Lnet/minecraft/network/ConnectionProtocol;
45: getstatic     #602                // Field net/minecraft/network/ConnectionProtocol.PLAY:Lnet/minecraft/network/ConnectionProtocol;
48: if_acmpne     55
51: iconst_1
52: goto          56
55: iconst_0
56: ldc_w         #616                // String Can only transfer in CONFIGURATION or PLAY protocol.
59: invokestatic  #526                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
62: aload_0
63: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
66: getfield      #547                // Field net/minecraft/server/level/ServerPlayer.transferCookieConnection:Lorg/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection;
69: new           #618                // class net/minecraft/network/protocol/common/ClientboundTransferPacket
72: dup
73: aload_1
74: iload_2
75: invokespecial #620                // Method net/minecraft/network/protocol/common/ClientboundTransferPacket."<init>":(Ljava/lang/String;I)V
78: invokeinterface #579,  2          // InterfaceMethod org/bukkit/craftbukkit/entity/CraftPlayer$TransferCookieConnection.sendPacket:(Lnet/minecraft/network/protocol/Packet;)V
83: return
```

## unlistPlayer(Lorg/bukkit/entity/Player;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket.updateListed(Ljava/util/UUID;Z)Lnet/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket;` — 없음
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음

```
0: aload_1
1: ldc_w         #3369               // String hidden entity cannot be null
4: invokestatic  #788                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
12: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
15: ifnonnull     20
18: iconst_0
19: ireturn
20: aload_0
21: aload_1
22: invokevirtual #883                // Method canSee:(Lorg/bukkit/entity/Player;)Z
25: ifne          30
28: iconst_0
29: ireturn
30: aload_0
31: getfield      #317                // Field unlistedEntities:Ljava/util/Set;
34: aload_1
35: invokeinterface #3366,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
40: invokeinterface #2275,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
45: ifeq          70
48: aload_0
49: invokevirtual #376                // Method getHandle:()Lnet/minecraft/server/level/ServerPlayer;
52: getfield      #466                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
55: aload_1
56: invokeinterface #3366,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
61: iconst_0
62: invokestatic  #3373               // Method net/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket.updateListed:(Ljava/util/UUID;Z)Lnet/minecraft/network/protocol/game/ClientboundPlayerInfoUpdatePacket;
65: invokevirtual #698                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.send:(Lnet/minecraft/network/protocol/Packet;)V
68: iconst_1
69: ireturn
70: iconst_0
71: ireturn
```


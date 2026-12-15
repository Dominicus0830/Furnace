# org.bukkit.OfflinePlayer

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## ban(Ljava/lang/String;Ljava/time/Duration;Ljava/lang/String;)Lorg/bukkit/BanEntry;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
4: getstatic     #144                // Field org/bukkit/BanList$Type.PROFILE:Lorg/bukkit/BanList$Type;
7: invokevirtual #148                // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
10: checkcast     #150                // class org/bukkit/ban/ProfileBanList
13: aload_0
14: invokevirtual #152                // Method getPlayerProfile:()Lcom/destroystokyo/paper/profile/PlayerProfile;
17: aload_1
18: aload_2
19: aload_3
20: invokeinterface #178,  5          // InterfaceMethod org/bukkit/ban/ProfileBanList.addBan:(Ljava/lang/Object;Ljava/lang/String;Ljava/time/Duration;Ljava/lang/String;)Lorg/bukkit/BanEntry;
25: areturn
```

## ban(Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;)Lorg/bukkit/BanEntry;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
4: getstatic     #144                // Field org/bukkit/BanList$Type.PROFILE:Lorg/bukkit/BanList$Type;
7: invokevirtual #148                // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
10: checkcast     #150                // class org/bukkit/ban/ProfileBanList
13: aload_0
14: invokevirtual #152                // Method getPlayerProfile:()Lcom/destroystokyo/paper/profile/PlayerProfile;
17: aload_1
18: aload_2
19: aload_3
20: invokeinterface #172,  5          // InterfaceMethod org/bukkit/ban/ProfileBanList.addBan:(Ljava/lang/Object;Ljava/lang/String;Ljava/time/Instant;Ljava/lang/String;)Lorg/bukkit/BanEntry;
25: areturn
```

## ban(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
4: getstatic     #144                // Field org/bukkit/BanList$Type.PROFILE:Lorg/bukkit/BanList$Type;
7: invokevirtual #148                // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
10: checkcast     #150                // class org/bukkit/ban/ProfileBanList
13: aload_0
14: invokevirtual #152                // Method getPlayerProfile:()Lcom/destroystokyo/paper/profile/PlayerProfile;
17: aload_1
18: aload_2
19: aload_3
20: invokeinterface #162,  5          // InterfaceMethod org/bukkit/ban/ProfileBanList.addBan:(Lcom/destroystokyo/paper/profile/PlayerProfile;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;
25: areturn
```

## getLastDeathLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.contains(Ljava/lang/String;I)Z` — 구현
  - `net/minecraft/nbt/CompoundTag.get(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;` — 구현

```
0: aload_0
1: invokevirtual #316                // Method getData:()Lnet/minecraft/nbt/CompoundTag;
4: ldc_w         #391                // String LastDeathLocation
7: bipush        10
9: invokevirtual #394                // Method net/minecraft/nbt/CompoundTag.contains:(Ljava/lang/String;I)Z
12: ifeq          57
15: getstatic     #400                // Field net/minecraft/core/GlobalPos.CODEC:Lcom/mojang/serialization/Codec;
18: getstatic     #406                // Field net/minecraft/nbt/NbtOps.INSTANCE:Lnet/minecraft/nbt/NbtOps;
21: aload_0
22: invokevirtual #316                // Method getData:()Lnet/minecraft/nbt/CompoundTag;
25: ldc_w         #391                // String LastDeathLocation
28: invokevirtual #409                // Method net/minecraft/nbt/CompoundTag.get:(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;
31: invokeinterface #415,  3          // InterfaceMethod com/mojang/serialization/Codec.parse:(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;
36: invokeinterface #420,  1          // InterfaceMethod com/mojang/serialization/DataResult.result:()Ljava/util/Optional;
41: invokedynamic #440,  0            // InvokeDynamic #2:apply:()Ljava/util/function/Function;
46: invokevirtual #444                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
49: aconst_null
50: invokevirtual #314                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
53: checkcast     #446                // class org/bukkit/Location
56: areturn
57: aconst_null
58: areturn
```

## getLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.contains(Ljava/lang/String;)Z` — 구현
  - `net/minecraft/nbt/CompoundTag.get(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;` — 구현
  - `net/minecraft/nbt/CompoundTag.getLong(Ljava/lang/String;)J` — 구현
  - `net/minecraft/nbt/ListTag.getDouble(I)D` — 구현
  - `net/minecraft/nbt/ListTag.getFloat(I)F` — 구현

```
0: aload_0
1: invokevirtual #316                // Method getData:()Lnet/minecraft/nbt/CompoundTag;
4: astore_1
5: aload_1
6: ifnonnull     11
9: aconst_null
10: areturn
11: aload_1
12: ldc_w         #449                // String Pos
15: invokevirtual #94                 // Method net/minecraft/nbt/CompoundTag.contains:(Ljava/lang/String;)Z
18: ifeq          118
21: aload_1
22: ldc_w         #451                // String Rotation
25: invokevirtual #94                 // Method net/minecraft/nbt/CompoundTag.contains:(Ljava/lang/String;)Z
28: ifeq          118
31: aload_1
32: ldc_w         #449                // String Pos
35: invokevirtual #409                // Method net/minecraft/nbt/CompoundTag.get:(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;
38: checkcast     #453                // class net/minecraft/nbt/ListTag
41: astore_2
42: aload_1
43: ldc_w         #451                // String Rotation
46: invokevirtual #409                // Method net/minecraft/nbt/CompoundTag.get:(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;
49: checkcast     #453                // class net/minecraft/nbt/ListTag
52: astore_3
53: new           #219                // class java/util/UUID
56: dup
57: aload_1
58: ldc_w         #455                // String WorldUUIDMost
61: invokevirtual #350                // Method net/minecraft/nbt/CompoundTag.getLong:(Ljava/lang/String;)J
64: aload_1
65: ldc_w         #457                // String WorldUUIDLeast
68: invokevirtual #350                // Method net/minecraft/nbt/CompoundTag.getLong:(Ljava/lang/String;)J
71: invokespecial #460                // Method java/util/UUID."<init>":(JJ)V
74: astore        4
76: new           #446                // class org/bukkit/Location
79: dup
80: aload_0
81: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
84: aload         4
86: invokevirtual #464                // Method org/bukkit/craftbukkit/CraftServer.getWorld:(Ljava/util/UUID;)Lorg/bukkit/World;
89: aload_2
90: iconst_0
91: invokevirtual #468                // Method net/minecraft/nbt/ListTag.getDouble:(I)D
94: aload_2
95: iconst_1
96: invokevirtual #468                // Method net/minecraft/nbt/ListTag.getDouble:(I)D
99: aload_2
100: iconst_2
101: invokevirtual #468                // Method net/minecraft/nbt/ListTag.getDouble:(I)D
104: aload_3
105: iconst_0
106: invokevirtual #472                // Method net/minecraft/nbt/ListTag.getFloat:(I)F
109: aload_3
110: iconst_1
111: invokevirtual #472                // Method net/minecraft/nbt/ListTag.getFloat:(I)F
114: invokespecial #475                // Method org/bukkit/Location."<init>":(Lorg/bukkit/World;DDDFF)V
117: areturn
118: aconst_null
119: areturn
```

## getPlayerProfile()Lcom/destroystokyo/paper/profile/PlayerProfile;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #46                 // Field profile:Lcom/mojang/authlib/GameProfile;
4: invokestatic  #115                // Method com/destroystokyo/paper/profile/CraftPlayerProfile.asBukkitCopy:(Lcom/mojang/authlib/GameProfile;)Lcom/destroystokyo/paper/profile/PlayerProfile;
7: areturn
```

## isBanned()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
4: getstatic     #144                // Field org/bukkit/BanList$Type.PROFILE:Lorg/bukkit/BanList$Type;
7: invokevirtual #148                // Method org/bukkit/craftbukkit/CraftServer.getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
10: checkcast     #150                // class org/bukkit/ban/ProfileBanList
13: aload_0
14: invokevirtual #152                // Method getPlayerProfile:()Lcom/destroystokyo/paper/profile/PlayerProfile;
17: invokeinterface #155,  2          // InterfaceMethod org/bukkit/ban/ProfileBanList.isBanned:(Ljava/lang/Object;)Z
22: ireturn
```

## isWhitelisted()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList()Lnet/minecraft/server/players/UserWhiteList;` — 없음
  - `net/minecraft/server/players/UserWhiteList.isWhiteListed(Lcom/mojang/authlib/GameProfile;)Z` — 클래스 없음

```
0: aload_0
1: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
4: invokevirtual #122                // Method org/bukkit/craftbukkit/CraftServer.getHandle:()Lnet/minecraft/server/dedicated/DedicatedPlayerList;
7: invokevirtual #192                // Method net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList:()Lnet/minecraft/server/players/UserWhiteList;
10: aload_0
11: getfield      #46                 // Field profile:Lcom/mojang/authlib/GameProfile;
14: invokevirtual #197                // Method net/minecraft/server/players/UserWhiteList.isWhiteListed:(Lcom/mojang/authlib/GameProfile;)Z
17: ireturn
```

## setWhitelisted(Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftOfflinePlayer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftOfflinePlayer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList()Lnet/minecraft/server/players/UserWhiteList;` — 없음
  - `net/minecraft/server/players/UserWhiteListEntry.<init>(Lcom/mojang/authlib/GameProfile;)V` — 클래스 없음
  - `net/minecraft/server/players/UserWhiteList.add(Lnet/minecraft/server/players/UserWhiteListEntry;)V` — 클래스 없음
  - `net/minecraft/server/players/UserWhiteList.remove(Lcom/mojang/authlib/GameProfile;)V` — 클래스 없음

```
0: iload_1
1: ifeq          31
4: aload_0
5: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
8: invokevirtual #122                // Method org/bukkit/craftbukkit/CraftServer.getHandle:()Lnet/minecraft/server/dedicated/DedicatedPlayerList;
11: invokevirtual #192                // Method net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList:()Lnet/minecraft/server/players/UserWhiteList;
14: new           #200                // class net/minecraft/server/players/UserWhiteListEntry
17: dup
18: aload_0
19: getfield      #46                 // Field profile:Lcom/mojang/authlib/GameProfile;
22: invokespecial #202                // Method net/minecraft/server/players/UserWhiteListEntry."<init>":(Lcom/mojang/authlib/GameProfile;)V
25: invokevirtual #206                // Method net/minecraft/server/players/UserWhiteList.add:(Lnet/minecraft/server/players/UserWhiteListEntry;)V
28: goto          48
31: aload_0
32: getfield      #44                 // Field server:Lorg/bukkit/craftbukkit/CraftServer;
35: invokevirtual #122                // Method org/bukkit/craftbukkit/CraftServer.getHandle:()Lnet/minecraft/server/dedicated/DedicatedPlayerList;
38: invokevirtual #192                // Method net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList:()Lnet/minecraft/server/players/UserWhiteList;
41: aload_0
42: getfield      #46                 // Field profile:Lcom/mojang/authlib/GameProfile;
45: invokevirtual #209                // Method net/minecraft/server/players/UserWhiteList.remove:(Lcom/mojang/authlib/GameProfile;)V
48: return
```


# org.bukkit.block.Sign

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAllowedEditor()Lorg/bukkit/entity/Player;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SignBlockEntity.getPlayerWhoMayEdit()Ljava/util/UUID;` — 없음

```
0: aload_0
1: invokevirtual #153                // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #172                // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/level/block/entity/SignBlockEntity
11: invokevirtual #176                // Method net/minecraft/world/level/block/entity/SignBlockEntity.getPlayerWhoMayEdit:()Ljava/util/UUID;
14: astore_1
15: aload_1
16: ifnonnull     23
19: aconst_null
20: goto          27
23: aload_1
24: invokestatic  #184                // Method org/bukkit/Bukkit.getPlayer:(Ljava/util/UUID;)Lorg/bukkit/entity/Player;
27: areturn
```

## getAllowedEditorUniqueId()Ljava/util/UUID;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SignBlockEntity.getPlayerWhoMayEdit()Ljava/util/UUID;` — 없음

```
0: aload_0
1: invokevirtual #153                // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #172                // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/level/block/entity/SignBlockEntity
11: invokevirtual #176                // Method net/minecraft/world/level/block/entity/SignBlockEntity.getPlayerWhoMayEdit:()Ljava/util/UUID;
14: areturn
```

## getInteractableSideFor(DD)Lorg/bukkit/block/sign/Side;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SignBlockEntity.isFacingFrontText(DD)Z` — 없음

```
0: aload_0
1: invokevirtual #326                // Method requirePlaced:()V
4: aload_0
5: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/level/block/entity/SignBlockEntity
11: dload_1
12: dload_3
13: invokevirtual #329                // Method net/minecraft/world/level/block/entity/SignBlockEntity.isFacingFrontText:(DD)Z
16: ifeq          25
19: getstatic     #274                // Field org/bukkit/block/sign/Side.FRONT:Lorg/bukkit/block/sign/Side;
22: goto          28
25: getstatic     #332                // Field org/bukkit/block/sign/Side.BACK:Lorg/bukkit/block/sign/Side;
28: areturn
```

## getTargetSide(Lorg/bukkit/entity/Player;)Lorg/bukkit/block/sign/SignSide;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SignBlockEntity.isFacingFrontText(Lnet/minecraft/world/entity/player/Player;)Z` — 없음

```
0: aload_0
1: invokevirtual #153                // Method ensureNoWorldGeneration:()V
4: aload_1
5: ifnull        12
8: iconst_1
9: goto          13
12: iconst_0
13: ldc           #155                // String player cannot be null
15: invokestatic  #131                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: aload_0
19: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
22: checkcast     #36                 // class net/minecraft/world/level/block/entity/SignBlockEntity
25: aload_1
26: checkcast     #157                // class org/bukkit/craftbukkit/entity/CraftPlayer
29: invokevirtual #161                // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
32: invokevirtual #165                // Method net/minecraft/world/level/block/entity/SignBlockEntity.isFacingFrontText:(Lnet/minecraft/world/entity/player/Player;)Z
35: ifeq          43
38: aload_0
39: getfield      #45                 // Field front:Lorg/bukkit/craftbukkit/block/sign/CraftSignSide;
42: areturn
43: aload_0
44: getfield      #50                 // Field back:Lorg/bukkit/craftbukkit/block/sign/CraftSignSide;
47: areturn
```

## lines()Ljava/util/List;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #45                 // Field front:Lorg/bukkit/craftbukkit/block/sign/CraftSignSide;
4: invokevirtual #72                 // Method org/bukkit/craftbukkit/block/sign/CraftSignSide.lines:()Ljava/util/List;
7: areturn
```

## setAllowedEditorUniqueId(Ljava/util/UUID;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSign`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSign.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SignBlockEntity.setAllowedPlayerEditor(Ljava/util/UUID;)V` — 없음

```
0: aload_0
1: invokevirtual #153                // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #172                // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/level/block/entity/SignBlockEntity
11: aload_1
12: invokevirtual #271                // Method net/minecraft/world/level/block/entity/SignBlockEntity.setAllowedPlayerEditor:(Ljava/util/UUID;)V
15: return
```


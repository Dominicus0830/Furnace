# org.bukkit.block.CommandBlock

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCommand()Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.getCommand()Ljava/lang/String;` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: invokevirtual #44                 // Method net/minecraft/world/level/BaseCommandBlock.getCommand:()Ljava/lang/String;
13: areturn
```

## getName()Ljava/lang/String;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.getName()Lnet/minecraft/network/chat/Component;` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: invokevirtual #58                 // Method net/minecraft/world/level/BaseCommandBlock.getName:()Lnet/minecraft/network/chat/Component;
13: invokestatic  #64                 // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromComponent:(Lnet/minecraft/network/chat/Component;)Ljava/lang/String;
16: areturn
```

## name()Lnet/kyori/adventure/text/Component;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.getName()Lnet/minecraft/network/chat/Component;` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: invokevirtual #58                 // Method net/minecraft/world/level/BaseCommandBlock.getName:()Lnet/minecraft/network/chat/Component;
13: invokestatic  #88                 // Method io/papermc/paper/adventure/PaperAdventure.asAdventure:(Lnet/minecraft/network/chat/Component;)Lnet/kyori/adventure/text/Component;
16: areturn
```

## name(Lnet/kyori/adventure/text/Component;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/network/chat/Component.literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;` — 구현
  - `net/minecraft/world/level/BaseCommandBlock.setCustomName(Lnet/minecraft/network/chat/Component;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: aload_1
11: ifnonnull     22
14: ldc           #67                 // String @
16: invokestatic  #95                 // InterfaceMethod net/minecraft/network/chat/Component.literal:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;
19: goto          26
22: aload_1
23: invokestatic  #99                 // Method io/papermc/paper/adventure/PaperAdventure.asVanilla:(Lnet/kyori/adventure/text/Component;)Lnet/minecraft/network/chat/Component;
26: invokevirtual #75                 // Method net/minecraft/world/level/BaseCommandBlock.setCustomName:(Lnet/minecraft/network/chat/Component;)V
29: return
```

## setCommand(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.setCommand(Ljava/lang/String;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: aload_1
11: ifnull        18
14: aload_1
15: goto          20
18: ldc           #48                 // String
20: invokevirtual #52                 // Method net/minecraft/world/level/BaseCommandBlock.setCommand:(Ljava/lang/String;)V
23: return
```

## setName(Ljava/lang/String;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCommandBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCommandBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.setCustomName(Lnet/minecraft/network/chat/Component;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/CommandBlockEntity
7: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/CommandBlockEntity.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
10: aload_1
11: ifnull        18
14: aload_1
15: goto          20
18: ldc           #67                 // String @
20: invokestatic  #71                 // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromStringOrNull:(Ljava/lang/String;)Lnet/minecraft/network/chat/Component;
23: invokevirtual #75                 // Method net/minecraft/world/level/BaseCommandBlock.setCustomName:(Lnet/minecraft/network/chat/Component;)V
26: return
```


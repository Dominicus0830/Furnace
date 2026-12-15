# org.bukkit.entity.minecart.CommandMinecart

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCommand()Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartCommand`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartCommand.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.getCommand()Ljava/lang/String;` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartCommandBlock;
4: invokevirtual #46                 // Method net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
7: invokevirtual #50                 // Method net/minecraft/world/level/BaseCommandBlock.getCommand:()Ljava/lang/String;
10: areturn
```

## setCommand(Ljava/lang/String;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartCommand`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartCommand.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.setCommand(Ljava/lang/String;)V` — 클래스 없음
  - `net/minecraft/world/entity/vehicle/MinecartCommandBlock.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.getCommand()Ljava/lang/String;` — 클래스 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartCommandBlock;
4: invokevirtual #46                 // Method net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
7: aload_1
8: ifnull        15
11: aload_1
12: goto          17
15: ldc           #54                 // String
17: invokevirtual #58                 // Method net/minecraft/world/level/BaseCommandBlock.setCommand:(Ljava/lang/String;)V
20: aload_0
21: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartCommandBlock;
24: invokevirtual #62                 // Method net/minecraft/world/entity/vehicle/MinecartCommandBlock.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
27: getstatic     #66                 // Field net/minecraft/world/entity/vehicle/MinecartCommandBlock.DATA_ID_COMMAND_NAME:Lnet/minecraft/network/syncher/EntityDataAccessor;
30: aload_0
31: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartCommandBlock;
34: invokevirtual #46                 // Method net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
37: invokevirtual #50                 // Method net/minecraft/world/level/BaseCommandBlock.getCommand:()Ljava/lang/String;
40: invokevirtual #72                 // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
43: return
```

## setName(Ljava/lang/String;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartCommand`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartCommand.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock()Lnet/minecraft/world/level/BaseCommandBlock;` — 없음
  - `net/minecraft/world/level/BaseCommandBlock.setCustomName(Lnet/minecraft/network/chat/Component;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartCommandBlock;
4: invokevirtual #46                 // Method net/minecraft/world/entity/vehicle/MinecartCommandBlock.getCommandBlock:()Lnet/minecraft/world/level/BaseCommandBlock;
7: aload_1
8: invokestatic  #81                 // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromStringOrNull:(Ljava/lang/String;)Lnet/minecraft/network/chat/Component;
11: invokevirtual #85                 // Method net/minecraft/world/level/BaseCommandBlock.setCustomName:(Lnet/minecraft/network/chat/Component;)V
14: return
```


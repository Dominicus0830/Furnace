# org.bukkit.block.EndGateway

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAge()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
7: getfield      #95                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.age:J
10: lreturn
```

## getExitLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
7: getfield      #38                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.exitPortal:Lnet/minecraft/core/BlockPos;
10: astore_1
11: aload_1
12: ifnonnull     19
15: aconst_null
16: goto          38
19: aload_1
20: aload_0
21: invokevirtual #44                 // Method isPlaced:()Z
24: ifeq          34
27: aload_0
28: invokevirtual #48                 // Method getWorld:()Lorg/bukkit/World;
31: goto          35
34: aconst_null
35: invokestatic  #56                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBukkit:(Lnet/minecraft/core/BlockPos;Lorg/bukkit/World;)Lorg/bukkit/Location;
38: areturn
```

## isExactTeleport()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
7: getfield      #86                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.exactTeleport:Z
10: ireturn
```

## setAge(J)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
7: lload_1
8: putfield      #95                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.age:J
11: return
```

## setExactTeleport(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
7: iload_1
8: putfield      #86                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.exactTeleport:Z
11: return
```

## setExitLocation(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEndGateway`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEndGateway.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnonnull     18
4: aload_0
5: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
11: aconst_null
12: putfield      #38                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.exitPortal:Lnet/minecraft/core/BlockPos;
15: goto          67
18: aload_1
19: invokevirtual #62                 // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
22: aload_0
23: invokevirtual #44                 // Method isPlaced:()Z
26: ifeq          36
29: aload_0
30: invokevirtual #48                 // Method getWorld:()Lorg/bukkit/World;
33: goto          37
36: aconst_null
37: invokestatic  #70                 // Method java/util/Objects.equals:(Ljava/lang/Object;Ljava/lang/Object;)Z
40: ifne          53
43: new           #72                 // class java/lang/IllegalArgumentException
46: dup
47: ldc           #74                 // String Cannot set exit location to different world
49: invokespecial #77                 // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
52: athrow
53: aload_0
54: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
57: checkcast     #34                 // class net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity
60: aload_1
61: invokestatic  #81                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
64: putfield      #38                 // Field net/minecraft/world/level/block/entity/TheEndGatewayBlockEntity.exitPortal:Lnet/minecraft/core/BlockPos;
67: return
```


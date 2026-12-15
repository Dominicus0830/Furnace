# org.bukkit.block.Hopper

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getTransferCooldown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftHopper.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #81                 // class net/minecraft/world/level/block/entity/HopperBlockEntity
7: getfield      #91                 // Field net/minecraft/world/level/block/entity/HopperBlockEntity.cooldownTime:I
10: ireturn
```

## setTransferCooldown(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftHopper.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/HopperBlockEntity.setCooldown(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: iload_1
10: invokedynamic #73,  0             // InvokeDynamic #0:makeConcatWithConstants:(I)Ljava/lang/String;
15: invokestatic  #79                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: aload_0
19: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
22: checkcast     #81                 // class net/minecraft/world/level/block/entity/HopperBlockEntity
25: iload_1
26: invokevirtual #84                 // Method net/minecraft/world/level/block/entity/HopperBlockEntity.setCooldown:(I)V
29: return
```


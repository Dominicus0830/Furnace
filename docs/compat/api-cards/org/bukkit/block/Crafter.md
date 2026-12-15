# org.bukkit.block.Crafter

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCraftingTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
7: getfield      #62                 // Field net/minecraft/world/level/block/entity/CrafterBlockEntity.craftingTicksRemaining:I
10: ireturn
```

## isSlotDisabled(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CrafterBlockEntity.isSlotDisabled(I)Z` — 없음

```
0: iload_1
1: iflt          14
4: iload_1
5: bipush        9
7: if_icmpge     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #72                 // String Invalid slot index %s for Crafter
17: iload_1
18: invokestatic  #78                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
21: aload_0
22: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
25: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
28: iload_1
29: invokevirtual #80                 // Method net/minecraft/world/level/block/entity/CrafterBlockEntity.isSlotDisabled:(I)Z
32: ireturn
```

## isTriggered()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CrafterBlockEntity.isTriggered()Z` — 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
7: invokevirtual #91                 // Method net/minecraft/world/level/block/entity/CrafterBlockEntity.isTriggered:()Z
10: ireturn
```

## setCraftingTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CrafterBlockEntity.setCraftingTicksRemaining(I)V` — 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
7: iload_1
8: invokevirtual #67                 // Method net/minecraft/world/level/block/entity/CrafterBlockEntity.setCraftingTicksRemaining:(I)V
11: return
```

## setSlotDisabled(IZ)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CrafterBlockEntity.setSlotState(IZ)V` — 없음

```
0: iload_1
1: iflt          14
4: iload_1
5: bipush        9
7: if_icmpge     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #72                 // String Invalid slot index %s for Crafter
17: iload_1
18: invokestatic  #78                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
21: aload_0
22: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
25: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
28: iload_1
29: iload_2
30: invokevirtual #86                 // Method net/minecraft/world/level/block/entity/CrafterBlockEntity.setSlotState:(IZ)V
33: return
```

## setTriggered(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCrafter`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCrafter.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CrafterBlockEntity.setTriggered(Z)V` — 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #58                 // class net/minecraft/world/level/block/entity/CrafterBlockEntity
7: iload_1
8: invokevirtual #95                 // Method net/minecraft/world/level/block/entity/CrafterBlockEntity.setTriggered:(Z)V
11: return
```


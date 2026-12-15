# org.bukkit.entity.FallingBlock

빠진 추상 멤버 17개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canHurtEntities()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #122                // Field net/minecraft/world/entity/item/FallingBlockEntity.hurtEntities:Z
7: ireturn
```

## doesAutoExpire()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #169                // Field net/minecraft/world/entity/item/FallingBlockEntity.autoExpire:Z
7: ireturn
```

## getBlockData()Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/FallingBlockEntity.getBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: invokevirtual #45                 // Method net/minecraft/world/entity/item/FallingBlockEntity.getBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
7: invokestatic  #51                 // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
10: areturn
```

## getBlockState()Lorg/bukkit/block/BlockState;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #65                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockState:Lnet/minecraft/world/level/block/state/BlockState;
7: aload_0
8: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
11: getfield      #71                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockData:Lnet/minecraft/nbt/CompoundTag;
14: invokestatic  #86                 // Method org/bukkit/craftbukkit/block/CraftBlockStates.getBlockState:(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/nbt/CompoundTag;)Lorg/bukkit/block/BlockState;
17: areturn
```

## getCancelDrop()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #117                // Field net/minecraft/world/entity/item/FallingBlockEntity.cancelDrop:Z
7: ireturn
```

## getDamagePerBlock()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #138                // Field net/minecraft/world/entity/item/FallingBlockEntity.fallDamagePerDistance:F
7: freturn
```

## getDropItem()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #110                // Field net/minecraft/world/entity/item/FallingBlockEntity.dropItem:Z
7: ireturn
```

## getMaterial()Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getBlockData:()Lorg/bukkit/block/data/BlockData;
4: invokeinterface #39,  1           // InterfaceMethod org/bukkit/block/data/BlockData.getMaterial:()Lorg/bukkit/Material;
9: areturn
```

## getMaxDamage()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: getfield      #159                // Field net/minecraft/world/entity/item/FallingBlockEntity.fallDamageMax:I
7: ireturn
```

## setBlockData(Lorg/bukkit/block/data/BlockData;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #55                 // String blockData
11: invokestatic  #61                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
18: getfield      #65                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockState:Lnet/minecraft/world/level/block/state/BlockState;
21: astore_2
22: aload_1
23: checkcast     #47                 // class org/bukkit/craftbukkit/block/data/CraftBlockData
26: invokevirtual #68                 // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
29: astore_3
30: aload_0
31: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
34: aload_3
35: putfield      #65                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockState:Lnet/minecraft/world/level/block/state/BlockState;
38: aload_0
39: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
42: aconst_null
43: putfield      #71                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockData:Lnet/minecraft/nbt/CompoundTag;
46: aload_2
47: aload_3
48: if_acmpeq     55
51: aload_0
52: invokevirtual #75                 // Method update:()V
55: return
```

## setBlockState(Lorg/bukkit/block/BlockState;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #89                 // String blockState
11: invokestatic  #61                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: aload_1
16: invokeinterface #92,  1           // InterfaceMethod org/bukkit/block/BlockState.getBlockData:()Lorg/bukkit/block/data/BlockData;
21: invokevirtual #94                 // Method setBlockData:(Lorg/bukkit/block/data/BlockData;)V
24: aload_1
25: instanceof    #96                 // class org/bukkit/craftbukkit/block/CraftBlockEntityState
28: ifeq          47
31: aload_1
32: checkcast     #96                 // class org/bukkit/craftbukkit/block/CraftBlockEntityState
35: astore_2
36: aload_0
37: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
40: aload_2
41: invokevirtual #100                // Method org/bukkit/craftbukkit/block/CraftBlockEntityState.getSnapshotNBT:()Lnet/minecraft/nbt/CompoundTag;
44: putfield      #71                 // Field net/minecraft/world/entity/item/FallingBlockEntity.blockData:Lnet/minecraft/nbt/CompoundTag;
47: return
```

## setCancelDrop(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: iload_1
5: putfield      #117                // Field net/minecraft/world/entity/item/FallingBlockEntity.cancelDrop:Z
8: return
```

## setDamagePerBlock(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: fload_1
1: f2d
2: dconst_0
3: dcmpl
4: iflt          11
7: iconst_1
8: goto          12
11: iconst_0
12: ldc           #142                // String damage must be >= 0.0, given %s
14: fload_1
15: invokestatic  #148                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
18: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
21: aload_0
22: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
25: fload_1
26: putfield      #138                // Field net/minecraft/world/entity/item/FallingBlockEntity.fallDamagePerDistance:F
29: fload_1
30: f2d
31: dconst_0
32: dcmpl
33: ifle          41
36: aload_0
37: iconst_1
38: invokevirtual #153                // Method setHurtEntities:(Z)V
41: return
```

## setDropItem(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: iload_1
5: putfield      #110                // Field net/minecraft/world/entity/item/FallingBlockEntity.dropItem:Z
8: return
```

## setHurtEntities(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: iload_1
5: putfield      #122                // Field net/minecraft/world/entity/item/FallingBlockEntity.hurtEntities:Z
8: return
```

## setMaxDamage(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #162                // String damage must be >= 0, given %s
11: iload_1
12: invokestatic  #165                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
15: aload_0
16: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
19: iload_1
20: putfield      #159                // Field net/minecraft/world/entity/item/FallingBlockEntity.fallDamageMax:I
23: iload_1
24: ifle          32
27: aload_0
28: iconst_1
29: invokevirtual #153                // Method setHurtEntities:(Z)V
32: return
```

## shouldAutoExpire(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFallingBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFallingBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/item/FallingBlockEntity;
4: iload_1
5: putfield      #169                // Field net/minecraft/world/entity/item/FallingBlockEntity.autoExpire:Z
8: return
```


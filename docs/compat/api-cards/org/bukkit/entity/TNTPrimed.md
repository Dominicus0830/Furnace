# org.bukkit.entity.TNTPrimed

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBlockData()Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/PrimedTnt.getBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
4: invokevirtual #113                // Method net/minecraft/world/entity/item/PrimedTnt.getBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
7: invokestatic  #117                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
10: areturn
```

## getFuseTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/PrimedTnt.getFuse()I` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
4: invokevirtual #44                 // Method net/minecraft/world/entity/item/PrimedTnt.getFuse:()I
7: ireturn
```

## getSource()Lorg/bukkit/entity/Entity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/PrimedTnt.getOwner()Lnet/minecraft/world/entity/LivingEntity;` — 없음
  - `net/minecraft/world/entity/LivingEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
4: invokevirtual #64                 // Method net/minecraft/world/entity/item/PrimedTnt.getOwner:()Lnet/minecraft/world/entity/LivingEntity;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: invokevirtual #70                 // Method net/minecraft/world/entity/LivingEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
16: goto          20
19: aconst_null
20: areturn
```

## setBlockData(Lorg/bukkit/block/data/BlockData;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/PrimedTnt.setBlockState(Lnet/minecraft/world/level/block/state/BlockState;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #90                 // String The visual block data of this tnt cannot be null. To reset it just set to the TNT default block data
11: invokestatic  #96                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
18: aload_1
19: checkcast     #98                 // class org/bukkit/craftbukkit/block/data/CraftBlockData
22: invokevirtual #102                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
25: invokevirtual #106                // Method net/minecraft/world/entity/item/PrimedTnt.setBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
28: return
```

## setFuseTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/PrimedTnt.setFuse(I)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
4: iload_1
5: invokevirtual #49                 // Method net/minecraft/world/entity/item/PrimedTnt.setFuse:(I)V
8: return
```

## setSource(Lorg/bukkit/entity/Entity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTNTPrimed`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTNTPrimed.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: instanceof    #78                 // class org/bukkit/entity/LivingEntity
4: ifeq          24
7: aload_0
8: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
11: aload_1
12: checkcast     #80                 // class org/bukkit/craftbukkit/entity/CraftLivingEntity
15: invokevirtual #82                 // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
18: putfield      #85                 // Field net/minecraft/world/entity/item/PrimedTnt.owner:Lnet/minecraft/world/entity/LivingEntity;
21: goto          32
24: aload_0
25: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/item/PrimedTnt;
28: aconst_null
29: putfield      #85                 // Field net/minecraft/world/entity/item/PrimedTnt.owner:Lnet/minecraft/world/entity/LivingEntity;
32: return
```


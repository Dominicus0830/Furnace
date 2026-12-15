# org.bukkit.entity.Minecart

빠진 추상 멤버 17개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDamage()D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getDamage()F` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #41                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getDamage:()F
7: f2d
8: dreturn
```

## getDerailedVelocityMod()Lorg/bukkit/util/Vector;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getDerailedVelocityMod()Lorg/bukkit/util/Vector;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #69                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getDerailedVelocityMod:()Lorg/bukkit/util/Vector;
7: areturn
```

## getDisplayBlock()Lorg/bukkit/material/MaterialData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #170                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
7: astore_1
8: aload_1
9: invokestatic  #173                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/material/MaterialData;
12: areturn
```

## getDisplayBlockData()Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #170                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
7: astore_1
8: aload_1
9: invokestatic  #179                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
12: areturn
```

## getDisplayBlockOffset()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayOffset()I` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #190                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getDisplayOffset:()I
7: ireturn
```

## getFlyingVelocityMod()Lorg/bukkit/util/Vector;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getFlyingVelocityMod()Lorg/bukkit/util/Vector;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: invokevirtual #60                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getFlyingVelocityMod:()Lorg/bukkit/util/Vector;
7: areturn
```

## getMaxSpeed()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: getfield      #45                 // Field net/minecraft/world/entity/vehicle/AbstractMinecart.maxSpeed:D
7: dreturn
```

## getMinecartMaterial()Lorg/bukkit/Material;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.getMinecartType()Lnet/minecraft/world/entity/vehicle/AbstractMinecart$Type;` — 없음
  - `net/minecraft/world/entity/vehicle/AbstractMinecart$Type.ordinal()I` — 클래스 없음

```
0: getstatic     #79                 // Field org/bukkit/craftbukkit/entity/CraftMinecart$1.$SwitchMap$net$minecraft$world$entity$vehicle$AbstractMinecart$Type:[I
3: aload_0
4: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
7: invokevirtual #83                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.getMinecartType:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart$Type;
10: invokevirtual #87                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart$Type.ordinal:()I
13: iaload
14: tableswitch   { // 1 to 7
1: 66
2: 72
3: 78
4: 84
5: 90
6: 96
7: 96
56: new           #89                 // class java/lang/MatchException
59: dup
60: aconst_null
61: aconst_null
62: invokespecial #92                 // Method java/lang/MatchException."<init>":(Ljava/lang/String;Ljava/lang/Throwable;)V
65: athrow
66: getstatic     #98                 // Field net/minecraft/world/item/Items.CHEST_MINECART:Lnet/minecraft/world/item/Item;
69: goto          99
72: getstatic     #101                // Field net/minecraft/world/item/Items.FURNACE_MINECART:Lnet/minecraft/world/item/Item;
75: goto          99
78: getstatic     #104                // Field net/minecraft/world/item/Items.TNT_MINECART:Lnet/minecraft/world/item/Item;
81: goto          99
84: getstatic     #107                // Field net/minecraft/world/item/Items.HOPPER_MINECART:Lnet/minecraft/world/item/Item;
87: goto          99
90: getstatic     #110                // Field net/minecraft/world/item/Items.COMMAND_BLOCK_MINECART:Lnet/minecraft/world/item/Item;
93: goto          99
96: getstatic     #113                // Field net/minecraft/world/item/Items.MINECART:Lnet/minecraft/world/item/Item;
99: astore_1
100: aload_1
101: invokestatic  #121                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
104: areturn
```

## isSlowWhenEmpty()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: getfield      #53                 // Field net/minecraft/world/entity/vehicle/AbstractMinecart.slowWhenEmpty:Z
7: ireturn
```

## setDamage(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setDamage(F)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: dload_1
5: d2f
6: invokevirtual #34                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDamage:(F)V
9: return
```

## setDerailedVelocityMod(Lorg/bukkit/util/Vector;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setDerailedVelocityMod(Lorg/bukkit/util/Vector;)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: aload_1
5: invokevirtual #72                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDerailedVelocityMod:(Lorg/bukkit/util/Vector;)V
8: return
```

## setDisplayBlock(Lorg/bukkit/material/MaterialData;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState(Lnet/minecraft/world/level/block/state/BlockState;)V` — 없음
  - `net/minecraft/world/level/block/Block.defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setCustomDisplay(Z)V` — 없음

```
0: aload_1
1: ifnull        20
4: aload_1
5: invokestatic  #133                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
8: astore_2
9: aload_0
10: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
13: aload_2
14: invokevirtual #137                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
17: goto          41
20: aload_0
21: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
24: getstatic     #143                // Field net/minecraft/world/level/block/Blocks.AIR:Lnet/minecraft/world/level/block/Block;
27: invokevirtual #149                // Method net/minecraft/world/level/block/Block.defaultBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
30: invokevirtual #137                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
33: aload_0
34: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
37: iconst_0
38: invokevirtual #152                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setCustomDisplay:(Z)V
41: return
```

## setDisplayBlockData(Lorg/bukkit/block/data/BlockData;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState(Lnet/minecraft/world/level/block/state/BlockState;)V` — 없음
  - `net/minecraft/world/level/block/Block.defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setCustomDisplay(Z)V` — 없음

```
0: aload_1
1: ifnull        23
4: aload_1
5: checkcast     #160                // class org/bukkit/craftbukkit/block/data/CraftBlockData
8: invokevirtual #163                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
11: astore_2
12: aload_0
13: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
16: aload_2
17: invokevirtual #137                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
20: goto          44
23: aload_0
24: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
27: getstatic     #143                // Field net/minecraft/world/level/block/Blocks.AIR:Lnet/minecraft/world/level/block/Block;
30: invokevirtual #149                // Method net/minecraft/world/level/block/Block.defaultBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
33: invokevirtual #137                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
36: aload_0
37: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
40: iconst_0
41: invokevirtual #152                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setCustomDisplay:(Z)V
44: return
```

## setDisplayBlockOffset(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayOffset(I)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: iload_1
5: invokevirtual #184                // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setDisplayOffset:(I)V
8: return
```

## setFlyingVelocityMod(Lorg/bukkit/util/Vector;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/AbstractMinecart.setFlyingVelocityMod(Lorg/bukkit/util/Vector;)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: aload_1
5: invokevirtual #64                 // Method net/minecraft/world/entity/vehicle/AbstractMinecart.setFlyingVelocityMod:(Lorg/bukkit/util/Vector;)V
8: return
```

## setMaxSpeed(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드: 없음

```
0: dload_1
1: dconst_0
2: dcmpl
3: iflt          14
6: aload_0
7: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
10: dload_1
11: putfield      #45                 // Field net/minecraft/world/entity/vehicle/AbstractMinecart.maxSpeed:D
14: return
```

## setSlowWhenEmpty(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecart`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecart.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/AbstractMinecart;
4: iload_1
5: putfield      #53                 // Field net/minecraft/world/entity/vehicle/AbstractMinecart.slowWhenEmpty:Z
8: return
```


# org.bukkit.entity.Boat

빠진 추상 멤버 14개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBoatMaterial()Lorg/bukkit/Material;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.getDropItem()Lnet/minecraft/world/item/Item;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: invokevirtual #120                // Method net/minecraft/world/entity/vehicle/Boat.getDropItem:()Lnet/minecraft/world/item/Item;
7: invokestatic  #126                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
10: areturn
```

## getBoatType()Lorg/bukkit/entity/Boat$Type;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.getVariant()Lnet/minecraft/world/entity/vehicle/Boat$Type;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: invokevirtual #49                 // Method net/minecraft/world/entity/vehicle/Boat.getVariant:()Lnet/minecraft/world/entity/vehicle/Boat$Type;
7: invokestatic  #70                 // Method boatTypeFromNms:(Lnet/minecraft/world/entity/vehicle/Boat$Type;)Lorg/bukkit/entity/Boat$Type;
10: areturn
```

## getMaxSpeed()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: getfield      #92                 // Field net/minecraft/world/entity/vehicle/Boat.maxSpeed:D
7: dreturn
```

## getOccupiedDeceleration()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: getfield      #99                 // Field net/minecraft/world/entity/vehicle/Boat.occupiedDeceleration:D
7: dreturn
```

## getStatus()Lorg/bukkit/entity/Boat$Status;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.getStatus()Lnet/minecraft/world/entity/vehicle/Boat$Status;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: astore_1
5: aload_1
6: getfield      #132                // Field net/minecraft/world/entity/vehicle/Boat.status:Lnet/minecraft/world/entity/vehicle/Boat$Status;
9: ifnonnull     31
12: aload_1
13: getfield      #137                // Field net/minecraft/world/entity/Entity.valid:Z
16: ifeq          27
19: aload_1
20: invokevirtual #140                // Method net/minecraft/world/entity/vehicle/Boat.getStatus:()Lnet/minecraft/world/entity/vehicle/Boat$Status;
23: invokestatic  #144                // Method boatStatusFromNms:(Lnet/minecraft/world/entity/vehicle/Boat$Status;)Lorg/bukkit/entity/Boat$Status;
26: areturn
27: getstatic     #148                // Field org/bukkit/entity/Boat$Status.NOT_IN_WORLD:Lorg/bukkit/entity/Boat$Status;
30: areturn
31: aload_0
32: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
35: getfield      #132                // Field net/minecraft/world/entity/vehicle/Boat.status:Lnet/minecraft/world/entity/vehicle/Boat$Status;
38: invokestatic  #144                // Method boatStatusFromNms:(Lnet/minecraft/world/entity/vehicle/Boat$Status;)Lorg/bukkit/entity/Boat$Status;
41: areturn
```

## getUnoccupiedDeceleration()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: getfield      #104                // Field net/minecraft/world/entity/vehicle/Boat.unoccupiedDeceleration:D
7: dreturn
```

## getWoodType()Lorg/bukkit/TreeSpecies;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.getVariant()Lnet/minecraft/world/entity/vehicle/Boat$Type;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: invokevirtual #49                 // Method net/minecraft/world/entity/vehicle/Boat.getVariant:()Lnet/minecraft/world/entity/vehicle/Boat$Type;
7: invokestatic  #53                 // Method getTreeSpecies:(Lnet/minecraft/world/entity/vehicle/Boat$Type;)Lorg/bukkit/TreeSpecies;
10: areturn
```

## getWorkOnLand()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: getfield      #111                // Field net/minecraft/world/entity/vehicle/Boat.landBoats:Z
7: ireturn
```

## setBoatType(Lorg/bukkit/entity/Boat$Type;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.setVariant(Lnet/minecraft/world/entity/vehicle/Boat$Type;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #74                 // String Boat.Type cannot be null
11: invokestatic  #80                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
18: aload_1
19: invokestatic  #84                 // Method boatTypeToNms:(Lorg/bukkit/entity/Boat$Type;)Lnet/minecraft/world/entity/vehicle/Boat$Type;
22: invokevirtual #63                 // Method net/minecraft/world/entity/vehicle/Boat.setVariant:(Lnet/minecraft/world/entity/vehicle/Boat$Type;)V
25: return
```

## setMaxSpeed(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: dload_1
1: dconst_0
2: dcmpl
3: iflt          14
6: aload_0
7: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
10: dload_1
11: putfield      #92                 // Field net/minecraft/world/entity/vehicle/Boat.maxSpeed:D
14: return
```

## setOccupiedDeceleration(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: dload_1
1: dconst_0
2: dcmpl
3: iflt          14
6: aload_0
7: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
10: dload_1
11: putfield      #99                 // Field net/minecraft/world/entity/vehicle/Boat.occupiedDeceleration:D
14: return
```

## setUnoccupiedDeceleration(D)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: dload_1
5: putfield      #104                // Field net/minecraft/world/entity/vehicle/Boat.unoccupiedDeceleration:D
8: return
```

## setWoodType(Lorg/bukkit/TreeSpecies;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/Boat.setVariant(Lnet/minecraft/world/entity/vehicle/Boat$Type;)V` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: aload_1
5: invokestatic  #59                 // Method getBoatType:(Lorg/bukkit/TreeSpecies;)Lnet/minecraft/world/entity/vehicle/Boat$Type;
8: invokevirtual #63                 // Method net/minecraft/world/entity/vehicle/Boat.setVariant:(Lnet/minecraft/world/entity/vehicle/Boat$Type;)V
11: return
```

## setWorkOnLand(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBoat`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBoat.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/Boat;
4: iload_1
5: putfield      #111                // Field net/minecraft/world/entity/vehicle/Boat.landBoats:Z
8: return
```


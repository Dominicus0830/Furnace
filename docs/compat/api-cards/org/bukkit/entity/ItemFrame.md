# org.bukkit.entity.ItemFrame

빠진 추상 멤버 10개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/ItemFrame.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: invokevirtual #129                // Method net/minecraft/world/entity/decoration/ItemFrame.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #133                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getItemDropChance()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: getfield      #139                // Field net/minecraft/world/entity/decoration/ItemFrame.dropChance:F
7: freturn
```

## getRotation()Lorg/bukkit/Rotation;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/ItemFrame.getRotation()I` — 구현

```
0: aload_0
1: aload_0
2: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
5: invokevirtual #155                // Method net/minecraft/world/entity/decoration/ItemFrame.getRotation:()I
8: invokevirtual #159                // Method toBukkitRotation:(I)Lorg/bukkit/Rotation;
11: areturn
```

## isFixed()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: getfield      #256                // Field net/minecraft/world/entity/decoration/ItemFrame.fixed:Z
7: ireturn
```

## isVisible()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/ItemFrame.isInvisible()Z` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: invokevirtual #246                // Method net/minecraft/world/entity/decoration/ItemFrame.isInvisible:()Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ireturn
```

## setFixed(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: iload_1
5: putfield      #256                // Field net/minecraft/world/entity/decoration/ItemFrame.fixed:Z
8: return
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_1
3: invokevirtual #108                // Method setItem:(Lorg/bukkit/inventory/ItemStack;Z)V
6: return
```

## setItem(Lorg/bukkit/inventory/ItemStack;Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/ItemFrame.setItem(Lnet/minecraft/world/item/ItemStack;ZZ)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: aload_1
5: invokestatic  #116                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: aload_0
9: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
12: getfield      #65                 // Field net/minecraft/world/entity/Entity.generation:Z
15: ifne          22
18: iconst_1
19: goto          23
22: iconst_0
23: aload_0
24: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
27: getfield      #65                 // Field net/minecraft/world/entity/Entity.generation:Z
30: ifne          41
33: iload_2
34: ifeq          41
37: iconst_1
38: goto          42
41: iconst_0
42: invokevirtual #123                // Method net/minecraft/world/entity/decoration/ItemFrame.setItem:(Lnet/minecraft/world/item/ItemStack;ZZ)V
45: return
```

## setItemDropChance(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드: 없음

```
0: dconst_0
1: fload_1
2: f2d
3: dcmpg
4: ifgt          18
7: fload_1
8: f2d
9: dconst_1
10: dcmpg
11: ifgt          18
14: iconst_1
15: goto          19
18: iconst_0
19: ldc           #143                // String Chance (%s) outside range [0, 1]
21: fload_1
22: invokestatic  #149                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
25: invokestatic  #53                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
28: aload_0
29: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
32: fload_1
33: putfield      #139                // Field net/minecraft/world/entity/decoration/ItemFrame.dropChance:F
36: return
```

## setVisible(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemFrame`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemFrame.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/ItemFrame.setInvisible(Z)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/ItemFrame;
4: iload_1
5: ifne          12
8: iconst_1
9: goto          13
12: iconst_0
13: invokevirtual #251                // Method net/minecraft/world/entity/decoration/ItemFrame.setInvisible:(Z)V
16: return
```


# org.bukkit.entity.Display

빠진 추상 멤버 25개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBillboard()Lorg/bukkit/entity/Display$Billboard;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getBillboardConstraints()Lnet/minecraft/world/entity/Display$BillboardConstraints;` — 없음
  - `net/minecraft/world/entity/Display$BillboardConstraints.name()Ljava/lang/String;` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #200                // Method net/minecraft/world/entity/Display.getBillboardConstraints:()Lnet/minecraft/world/entity/Display$BillboardConstraints;
7: invokevirtual #203                // Method net/minecraft/world/entity/Display$BillboardConstraints.name:()Ljava/lang/String;
10: invokestatic  #206                // Method org/bukkit/entity/Display$Billboard.valueOf:(Ljava/lang/String;)Lorg/bukkit/entity/Display$Billboard;
13: areturn
```

## getBrightness()Lorg/bukkit/entity/Display$Brightness;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getBrightnessOverride()Lnet/minecraft/util/Brightness;` — 없음
  - `net/minecraft/util/Brightness.block()I` — 클래스 없음
  - `net/minecraft/util/Brightness.sky()I` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #245                // Method net/minecraft/world/entity/Display.getBrightnessOverride:()Lnet/minecraft/util/Brightness;
7: astore_1
8: aload_1
9: ifnull        30
12: new           #17                 // class org/bukkit/entity/Display$Brightness
15: dup
16: aload_1
17: invokevirtual #250                // Method net/minecraft/util/Brightness.block:()I
20: aload_1
21: invokevirtual #253                // Method net/minecraft/util/Brightness.sky:()I
24: invokespecial #256                // Method org/bukkit/entity/Display$Brightness."<init>":(II)V
27: goto          31
30: aconst_null
31: areturn
```

## getDisplayHeight()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getHeight()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #180                // Method net/minecraft/world/entity/Display.getHeight:()F
7: freturn
```

## getDisplayWidth()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getWidth()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #171                // Method net/minecraft/world/entity/Display.getWidth:()F
7: freturn
```

## getGlowColorOverride()Lorg/bukkit/Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getGlowColorOverride()I` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #224                // Method net/minecraft/world/entity/Display.getGlowColorOverride:()I
7: istore_1
8: iload_1
9: iconst_m1
10: if_icmpne     17
13: aconst_null
14: goto          21
17: iload_1
18: invokestatic  #230                // Method org/bukkit/Color.fromARGB:(I)Lorg/bukkit/Color;
21: areturn
```

## getInterpolationDelay()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getTransformationInterpolationDelay()I` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #189                // Method net/minecraft/world/entity/Display.getTransformationInterpolationDelay:()I
7: ireturn
```

## getInterpolationDuration()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getTransformationInterpolationDuration()I` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #106                // Method net/minecraft/world/entity/Display.getTransformationInterpolationDuration:()I
7: ireturn
```

## getShadowRadius()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getShadowRadius()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #156                // Method net/minecraft/world/entity/Display.getShadowRadius:()F
7: freturn
```

## getShadowStrength()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getShadowStrength()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #163                // Method net/minecraft/world/entity/Display.getShadowStrength:()F
7: freturn
```

## getTeleportDuration()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;` — 구현

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #46                 // Method net/minecraft/world/entity/Display.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #118                // Field net/minecraft/world/entity/Display.DATA_POS_ROT_INTERPOLATION_DURATION_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: invokevirtual #124                // Method net/minecraft/network/syncher/SynchedEntityData.get:(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;
13: checkcast     #126                // class java/lang/Integer
16: invokevirtual #129                // Method java/lang/Integer.intValue:()I
19: ireturn
```

## getTransformation()Lorg/bukkit/util/Transformation;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/world/entity/Display.createTransformation(Lnet/minecraft/network/syncher/SynchedEntityData;)Lcom/mojang/math/Transformation;` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #46                 // Method net/minecraft/world/entity/Display.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: invokestatic  #50                 // Method net/minecraft/world/entity/Display.createTransformation:(Lnet/minecraft/network/syncher/SynchedEntityData;)Lcom/mojang/math/Transformation;
10: astore_1
11: new           #52                 // class org/bukkit/util/Transformation
14: dup
15: aload_1
16: invokevirtual #58                 // Method com/mojang/math/Transformation.getTranslation:()Lorg/joml/Vector3f;
19: aload_1
20: invokevirtual #62                 // Method com/mojang/math/Transformation.getLeftRotation:()Lorg/joml/Quaternionf;
23: aload_1
24: invokevirtual #65                 // Method com/mojang/math/Transformation.getScale:()Lorg/joml/Vector3f;
27: aload_1
28: invokevirtual #68                 // Method com/mojang/math/Transformation.getRightRotation:()Lorg/joml/Quaternionf;
31: invokespecial #71                 // Method org/bukkit/util/Transformation."<init>":(Lorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Vector3f;Lorg/joml/Quaternionf;)V
34: areturn
```

## getViewRange()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getViewRange()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: invokevirtual #147                // Method net/minecraft/world/entity/Display.getViewRange:()F
7: freturn
```

## setBillboard(Lorg/bukkit/entity/Display$Billboard;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$BillboardConstraints.valueOf(Ljava/lang/String;)Lnet/minecraft/world/entity/Display$BillboardConstraints;` — 클래스 없음
  - `net/minecraft/world/entity/Display.setBillboardConstraints(Lnet/minecraft/world/entity/Display$BillboardConstraints;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #210                // String Billboard cannot be null
11: invokestatic  #83                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
18: aload_1
19: invokevirtual #211                // Method org/bukkit/entity/Display$Billboard.name:()Ljava/lang/String;
22: invokestatic  #214                // Method net/minecraft/world/entity/Display$BillboardConstraints.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/entity/Display$BillboardConstraints;
25: invokevirtual #218                // Method net/minecraft/world/entity/Display.setBillboardConstraints:(Lnet/minecraft/world/entity/Display$BillboardConstraints;)V
28: return
```

## setBrightness(Lorg/bukkit/entity/Display$Brightness;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/util/Brightness.<init>(II)V` — 클래스 없음
  - `net/minecraft/world/entity/Display.setBrightnessOverride(Lnet/minecraft/util/Brightness;)V` — 없음

```
0: aload_1
1: ifnull        29
4: aload_0
5: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
8: new           #247                // class net/minecraft/util/Brightness
11: dup
12: aload_1
13: invokevirtual #262                // Method org/bukkit/entity/Display$Brightness.getBlockLight:()I
16: aload_1
17: invokevirtual #265                // Method org/bukkit/entity/Display$Brightness.getSkyLight:()I
20: invokespecial #266                // Method net/minecraft/util/Brightness."<init>":(II)V
23: invokevirtual #270                // Method net/minecraft/world/entity/Display.setBrightnessOverride:(Lnet/minecraft/util/Brightness;)V
26: goto          37
29: aload_0
30: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
33: aconst_null
34: invokevirtual #270                // Method net/minecraft/world/entity/Display.setBrightnessOverride:(Lnet/minecraft/util/Brightness;)V
37: return
```

## setDisplayHeight(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setHeight(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: fload_1
5: invokevirtual #184                // Method net/minecraft/world/entity/Display.setHeight:(F)V
8: return
```

## setDisplayWidth(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setWidth(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: fload_1
5: invokevirtual #175                // Method net/minecraft/world/entity/Display.setWidth:(F)V
8: return
```

## setGlowColorOverride(Lorg/bukkit/Color;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setGlowColorOverride(I)V` — 없음

```
0: aload_1
1: ifnonnull     15
4: aload_0
5: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
8: iconst_m1
9: invokevirtual #235                // Method net/minecraft/world/entity/Display.setGlowColorOverride:(I)V
12: goto          26
15: aload_0
16: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
19: aload_1
20: invokevirtual #238                // Method org/bukkit/Color.asARGB:()I
23: invokevirtual #235                // Method net/minecraft/world/entity/Display.setGlowColorOverride:(I)V
26: return
```

## setInterpolationDelay(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setTransformationInterpolationDelay(I)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: iload_1
5: invokevirtual #193                // Method net/minecraft/world/entity/Display.setTransformationInterpolationDelay:(I)V
8: return
```

## setInterpolationDuration(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setTransformationInterpolationDuration(I)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: iload_1
5: invokevirtual #111                // Method net/minecraft/world/entity/Display.setTransformationInterpolationDuration:(I)V
8: return
```

## setShadowRadius(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setShadowRadius(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: fload_1
5: invokevirtual #159                // Method net/minecraft/world/entity/Display.setShadowRadius:(F)V
8: return
```

## setShadowStrength(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setShadowStrength(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: fload_1
5: invokevirtual #166                // Method net/minecraft/world/entity/Display.setShadowStrength:(F)V
8: return
```

## setTeleportDuration(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: iload_1
1: iflt          14
4: iload_1
5: bipush        59
7: if_icmpgt     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #132                // String duration (%s) cannot be lower than 0 or higher than 59
17: iload_1
18: invokestatic  #135                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
21: aload_0
22: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
25: invokevirtual #46                 // Method net/minecraft/world/entity/Display.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
28: getstatic     #118                // Field net/minecraft/world/entity/Display.DATA_POS_ROT_INTERPOLATION_DURATION_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
31: iload_1
32: invokestatic  #139                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
35: invokevirtual #143                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
38: return
```

## setTransformation(Lorg/bukkit/util/Transformation;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setTransformation(Lcom/mojang/math/Transformation;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #77                 // String Transformation cannot be null
11: invokestatic  #83                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
18: new           #54                 // class com/mojang/math/Transformation
21: dup
22: aload_1
23: invokevirtual #84                 // Method org/bukkit/util/Transformation.getTranslation:()Lorg/joml/Vector3f;
26: aload_1
27: invokevirtual #85                 // Method org/bukkit/util/Transformation.getLeftRotation:()Lorg/joml/Quaternionf;
30: aload_1
31: invokevirtual #86                 // Method org/bukkit/util/Transformation.getScale:()Lorg/joml/Vector3f;
34: aload_1
35: invokevirtual #87                 // Method org/bukkit/util/Transformation.getRightRotation:()Lorg/joml/Quaternionf;
38: invokespecial #88                 // Method com/mojang/math/Transformation."<init>":(Lorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Vector3f;Lorg/joml/Quaternionf;)V
41: invokevirtual #91                 // Method net/minecraft/world/entity/Display.setTransformation:(Lcom/mojang/math/Transformation;)V
44: return
```

## setTransformationMatrix(Lorg/joml/Matrix4f;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setTransformation(Lcom/mojang/math/Transformation;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #97                 // String Transformation matrix cannot be null
11: invokestatic  #83                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
18: new           #54                 // class com/mojang/math/Transformation
21: dup
22: aload_1
23: invokespecial #99                 // Method com/mojang/math/Transformation."<init>":(Lorg/joml/Matrix4f;)V
26: invokevirtual #91                 // Method net/minecraft/world/entity/Display.setTransformation:(Lcom/mojang/math/Transformation;)V
29: return
```

## setViewRange(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display.setViewRange(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Display;
4: fload_1
5: invokevirtual #151                // Method net/minecraft/world/entity/Display.setViewRange:(F)V
8: return
```


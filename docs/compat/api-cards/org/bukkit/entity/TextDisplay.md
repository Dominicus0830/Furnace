# org.bukkit.entity.TextDisplay

빠진 추상 멤버 18개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAlignment()Lorg/bukkit/entity/TextDisplay$TextAlignment;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getFlags()B` — 없음
  - `net/minecraft/world/entity/Display$TextDisplay.getAlign(B)Lnet/minecraft/world/entity/Display$TextDisplay$Align;` — 없음
  - `net/minecraft/world/entity/Display$TextDisplay$Align.name()Ljava/lang/String;` — 클래스 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #172                // Method net/minecraft/world/entity/Display$TextDisplay.getFlags:()B
7: invokestatic  #176                // Method net/minecraft/world/entity/Display$TextDisplay.getAlign:(B)Lnet/minecraft/world/entity/Display$TextDisplay$Align;
10: astore_1
11: aload_1
12: invokevirtual #179                // Method net/minecraft/world/entity/Display$TextDisplay$Align.name:()Ljava/lang/String;
15: invokestatic  #182                // Method org/bukkit/entity/TextDisplay$TextAlignment.valueOf:(Ljava/lang/String;)Lorg/bukkit/entity/TextDisplay$TextAlignment;
18: areturn
```

## getBackgroundColor()Lorg/bukkit/Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getBackgroundColor()I` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #121                // Method net/minecraft/world/entity/Display$TextDisplay.getBackgroundColor:()I
7: istore_1
8: iload_1
9: iconst_m1
10: if_icmpne     17
13: aconst_null
14: goto          21
17: iload_1
18: invokestatic  #127                // Method org/bukkit/Color.fromARGB:(I)Lorg/bukkit/Color;
21: areturn
```

## getLineWidth()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getLineWidth()I` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #93                 // Method net/minecraft/world/entity/Display$TextDisplay.getLineWidth:()I
7: ireturn
```

## getText()Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getText()Lnet/minecraft/network/chat/Component;` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #51                 // Method net/minecraft/world/entity/Display$TextDisplay.getText:()Lnet/minecraft/network/chat/Component;
7: invokestatic  #57                 // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromComponent:(Lnet/minecraft/network/chat/Component;)Ljava/lang/String;
10: areturn
```

## getTextOpacity()B

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getTextOpacity()B` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #141                // Method net/minecraft/world/entity/Display$TextDisplay.getTextOpacity:()B
7: ireturn
```

## isDefaultBackground()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_4
2: invokevirtual #153                // Method getFlag:(I)Z
5: ireturn
```

## isSeeThrough()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_2
2: invokevirtual #153                // Method getFlag:(I)Z
5: ireturn
```

## isShadowed()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_1
2: invokevirtual #153                // Method getFlag:(I)Z
5: ireturn
```

## setAlignment(Lorg/bukkit/entity/TextDisplay$TextAlignment;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #188                // String Alignment cannot be null
11: invokestatic  #194                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: getstatic     #198                // Field org/bukkit/craftbukkit/entity/CraftTextDisplay$1.$SwitchMap$org$bukkit$entity$TextDisplay$TextAlignment:[I
17: aload_1
18: invokevirtual #201                // Method org/bukkit/entity/TextDisplay$TextAlignment.ordinal:()I
21: iaload
22: tableswitch   { // 1 to 3
1: 48
2: 65
3: 82
48: aload_0
49: bipush        8
51: iconst_1
52: invokevirtual #159                // Method setFlag:(IZ)V
55: aload_0
56: bipush        16
58: iconst_0
59: invokevirtual #159                // Method setFlag:(IZ)V
62: goto          116
65: aload_0
66: bipush        8
68: iconst_0
69: invokevirtual #159                // Method setFlag:(IZ)V
72: aload_0
73: bipush        16
75: iconst_1
76: invokevirtual #159                // Method setFlag:(IZ)V
79: goto          116
82: aload_0
83: bipush        8
85: iconst_0
86: invokevirtual #159                // Method setFlag:(IZ)V
89: aload_0
90: bipush        16
92: iconst_0
93: invokevirtual #159                // Method setFlag:(IZ)V
96: goto          116
99: new           #203                // class java/lang/IllegalArgumentException
102: dup
103: aload_1
104: invokestatic  #208                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
107: invokedynamic #220,  0            // InvokeDynamic #0:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
112: invokespecial #222                // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
115: athrow
116: return
```

## setBackgroundColor(Lorg/bukkit/Color;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_1
1: ifnonnull     24
4: aload_0
5: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
8: invokevirtual #99                 // Method net/minecraft/world/entity/Display$TextDisplay.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
11: getstatic     #133                // Field net/minecraft/world/entity/Display$TextDisplay.DATA_BACKGROUND_COLOR_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
14: iconst_m1
15: invokestatic  #109                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
18: invokevirtual #115                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
21: goto          44
24: aload_0
25: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
28: invokevirtual #99                 // Method net/minecraft/world/entity/Display$TextDisplay.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
31: getstatic     #133                // Field net/minecraft/world/entity/Display$TextDisplay.DATA_BACKGROUND_COLOR_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
34: aload_1
35: invokevirtual #136                // Method org/bukkit/Color.asARGB:()I
38: invokestatic  #109                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
41: invokevirtual #115                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
44: return
```

## setDefaultBackground(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_4
2: iload_1
3: invokevirtual #159                // Method setFlag:(IZ)V
6: return
```

## setLineWidth(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #99                 // Method net/minecraft/world/entity/Display$TextDisplay.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #103                // Field net/minecraft/world/entity/Display$TextDisplay.DATA_LINE_WIDTH_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: iload_1
11: invokestatic  #109                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
14: invokevirtual #115                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
17: return
```

## setSeeThrough(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_2
2: iload_1
3: invokevirtual #159                // Method setFlag:(IZ)V
6: return
```

## setShadowed(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_1
2: iload_1
3: invokevirtual #159                // Method setFlag:(IZ)V
6: return
```

## setText(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.setText(Lnet/minecraft/network/chat/Component;)V` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: aload_1
5: iconst_1
6: invokestatic  #63                 // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromString:(Ljava/lang/String;Z)[Lnet/minecraft/network/chat/Component;
9: iconst_0
10: aaload
11: invokevirtual #66                 // Method net/minecraft/world/entity/Display$TextDisplay.setText:(Lnet/minecraft/network/chat/Component;)V
14: return
```

## setTextOpacity(B)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.setTextOpacity(B)V` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: iload_1
5: invokevirtual #145                // Method net/minecraft/world/entity/Display$TextDisplay.setTextOpacity:(B)V
8: return
```

## text()Lnet/kyori/adventure/text/Component;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$TextDisplay.getText()Lnet/minecraft/network/chat/Component;` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: invokevirtual #51                 // Method net/minecraft/world/entity/Display$TextDisplay.getText:()Lnet/minecraft/network/chat/Component;
7: invokestatic  #75                 // Method io/papermc/paper/adventure/PaperAdventure.asAdventure:(Lnet/minecraft/network/chat/Component;)Lnet/kyori/adventure/text/Component;
10: areturn
```

## text(Lnet/kyori/adventure/text/Component;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTextDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTextDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/chat/Component.empty()Lnet/minecraft/network/chat/MutableComponent;` — 구현
  - `net/minecraft/world/entity/Display$TextDisplay.setText(Lnet/minecraft/network/chat/Component;)V` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/Display$TextDisplay;
4: aload_1
5: ifnonnull     14
8: invokestatic  #82                 // InterfaceMethod net/minecraft/network/chat/Component.empty:()Lnet/minecraft/network/chat/MutableComponent;
11: goto          18
14: aload_1
15: invokestatic  #86                 // Method io/papermc/paper/adventure/PaperAdventure.asVanilla:(Lnet/kyori/adventure/text/Component;)Lnet/minecraft/network/chat/Component;
18: invokevirtual #66                 // Method net/minecraft/world/entity/Display$TextDisplay.setText:(Lnet/minecraft/network/chat/Component;)V
21: return
```


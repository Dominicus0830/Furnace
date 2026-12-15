# org.bukkit.entity.Hanging

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## setFacingDirection(Lorg/bukkit/block/BlockFace;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHanging`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHanging.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/HangingEntity.getDirection()Lnet/minecraft/core/Direction;` — 구현
  - `net/minecraft/world/entity/decoration/HangingEntity.setDirection(Lnet/minecraft/core/Direction;)V` — 없음
  - `net/minecraft/world/entity/decoration/HangingEntity.survives()Z` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
4: astore_3
5: aload_3
6: invokevirtual #47                 // Method net/minecraft/world/entity/decoration/HangingEntity.getDirection:()Lnet/minecraft/core/Direction;
9: astore        4
11: getstatic     #51                 // Field org/bukkit/craftbukkit/entity/CraftHanging$1.$SwitchMap$org$bukkit$block$BlockFace:[I
14: aload_1
15: invokevirtual #55                 // Method org/bukkit/block/BlockFace.ordinal:()I
18: iaload
19: tableswitch   { // 1 to 4
1: 48
2: 61
3: 74
4: 87
48: aload_0
49: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
52: getstatic     #61                 // Field net/minecraft/core/Direction.SOUTH:Lnet/minecraft/core/Direction;
55: invokevirtual #65                 // Method net/minecraft/world/entity/decoration/HangingEntity.setDirection:(Lnet/minecraft/core/Direction;)V
58: goto          121
61: aload_0
62: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
65: getstatic     #68                 // Field net/minecraft/core/Direction.WEST:Lnet/minecraft/core/Direction;
68: invokevirtual #65                 // Method net/minecraft/world/entity/decoration/HangingEntity.setDirection:(Lnet/minecraft/core/Direction;)V
71: goto          121
74: aload_0
75: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
78: getstatic     #71                 // Field net/minecraft/core/Direction.NORTH:Lnet/minecraft/core/Direction;
81: invokevirtual #65                 // Method net/minecraft/world/entity/decoration/HangingEntity.setDirection:(Lnet/minecraft/core/Direction;)V
84: goto          121
87: aload_0
88: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
91: getstatic     #74                 // Field net/minecraft/core/Direction.EAST:Lnet/minecraft/core/Direction;
94: invokevirtual #65                 // Method net/minecraft/world/entity/decoration/HangingEntity.setDirection:(Lnet/minecraft/core/Direction;)V
97: goto          121
100: new           #76                 // class java/lang/IllegalArgumentException
103: dup
104: ldc           #78                 // String %s is not a valid facing direction
106: iconst_1
107: anewarray     #80                 // class java/lang/Object
110: dup
111: iconst_0
112: aload_1
113: aastore
114: invokestatic  #86                 // Method java/lang/String.format:(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;
117: invokespecial #89                 // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
120: athrow
121: iload_2
122: ifne          150
125: aload_0
126: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/HangingEntity;
129: getfield      #95                 // Field net/minecraft/world/entity/Entity.generation:Z
132: ifne          150
135: aload_3
136: invokevirtual #99                 // Method net/minecraft/world/entity/decoration/HangingEntity.survives:()Z
139: ifne          150
142: aload_3
143: aload         4
145: invokevirtual #65                 // Method net/minecraft/world/entity/decoration/HangingEntity.setDirection:(Lnet/minecraft/core/Direction;)V
148: iconst_0
149: ireturn
150: iconst_1
151: ireturn
```


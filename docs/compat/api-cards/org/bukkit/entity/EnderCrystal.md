# org.bukkit.entity.EnderCrystal

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBeamTarget()Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderCrystal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderCrystal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EndCrystal.getBeamTarget()Lnet/minecraft/core/BlockPos;` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;
4: invokevirtual #41                 // Method net/minecraft/world/entity/boss/enderdragon/EndCrystal.getBeamTarget:()Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          24
16: aload_1
17: aload_0
18: invokevirtual #47                 // Method getWorld:()Lorg/bukkit/World;
21: invokestatic  #53                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBukkit:(Lnet/minecraft/core/BlockPos;Lorg/bukkit/World;)Lorg/bukkit/Location;
24: areturn
```

## isShowingBottom()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderCrystal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderCrystal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EndCrystal.showsBottom()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;
4: invokevirtual #29                 // Method net/minecraft/world/entity/boss/enderdragon/EndCrystal.showsBottom:()Z
7: ireturn
```

## setBeamTarget(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderCrystal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderCrystal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EndCrystal.setBeamTarget(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_1
1: ifnonnull     18
4: aload_0
5: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;
8: aconst_null
9: checkcast     #43                 // class net/minecraft/core/BlockPos
12: invokevirtual #62                 // Method net/minecraft/world/entity/boss/enderdragon/EndCrystal.setBeamTarget:(Lnet/minecraft/core/BlockPos;)V
15: goto          50
18: aload_1
19: invokevirtual #63                 // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
22: aload_0
23: invokevirtual #47                 // Method getWorld:()Lorg/bukkit/World;
26: if_acmpeq     39
29: new           #65                 // class java/lang/IllegalArgumentException
32: dup
33: ldc           #67                 // String Cannot set beam target location to different world
35: invokespecial #70                 // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
38: athrow
39: aload_0
40: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;
43: aload_1
44: invokestatic  #74                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
47: invokevirtual #62                 // Method net/minecraft/world/entity/boss/enderdragon/EndCrystal.setBeamTarget:(Lnet/minecraft/core/BlockPos;)V
50: return
```

## setShowingBottom(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderCrystal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderCrystal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EndCrystal.setShowBottom(Z)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;
4: iload_1
5: invokevirtual #34                 // Method net/minecraft/world/entity/boss/enderdragon/EndCrystal.setShowBottom:(Z)V
8: return
```


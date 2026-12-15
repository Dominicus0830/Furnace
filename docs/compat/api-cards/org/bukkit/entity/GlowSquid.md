# org.bukkit.entity.GlowSquid

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDarkTicksRemaining()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGlowSquid`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGlowSquid.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/GlowSquid.getDarkTicksRemaining()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/GlowSquid;
4: invokevirtual #35                 // Method net/minecraft/world/entity/GlowSquid.getDarkTicksRemaining:()I
7: ireturn
```

## setDarkTicksRemaining(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGlowSquid`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGlowSquid.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/GlowSquid.setDarkTicks(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #39                 // String darkTicksRemaining must be >= 0
11: invokestatic  #45                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/GlowSquid;
18: iload_1
19: invokevirtual #48                 // Method net/minecraft/world/entity/GlowSquid.setDarkTicks:(I)V
22: return
```


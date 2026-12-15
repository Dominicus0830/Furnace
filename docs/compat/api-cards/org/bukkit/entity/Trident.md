# org.bukkit.entity.Trident

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getLoyaltyLevel()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownTrident.getLoyalty()I` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
4: invokevirtual #70                 // Method net/minecraft/world/entity/projectile/ThrownTrident.getLoyalty:()I
7: ireturn
```

## hasDealtDamage()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
4: getfield      #90                 // Field net/minecraft/world/entity/projectile/ThrownTrident.dealtDamage:Z
7: ireturn
```

## hasGlint()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownTrident.isFoil()Z` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
4: invokevirtual #58                 // Method net/minecraft/world/entity/projectile/ThrownTrident.isFoil:()Z
7: ireturn
```

## setGlint(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownTrident.setFoil(Z)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
4: iload_1
5: invokevirtual #63                 // Method net/minecraft/world/entity/projectile/ThrownTrident.setFoil:(Z)V
8: return
```

## setHasDealtDamage(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
4: iload_1
5: putfield      #90                 // Field net/minecraft/world/entity/projectile/ThrownTrident.dealtDamage:Z
8: return
```

## setLoyaltyLevel(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTrident`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTrident.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownTrident.setLoyalty(B)V` — 없음

```
0: iload_1
1: iflt          14
4: iload_1
5: bipush        127
7: if_icmpgt     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #74                 // String The loyalty level has to be between 0 and 127
17: invokestatic  #80                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
20: aload_0
21: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownTrident;
24: iload_1
25: i2b
26: invokevirtual #84                 // Method net/minecraft/world/entity/projectile/ThrownTrident.setLoyalty:(B)V
29: return
```


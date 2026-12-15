# org.bukkit.entity.WitherSkull

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isCharged()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitherSkull`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitherSkull.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/WitherSkull.isDangerous()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/WitherSkull;
4: invokevirtual #36                 // Method net/minecraft/world/entity/projectile/WitherSkull.isDangerous:()Z
7: ireturn
```

## setCharged(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitherSkull`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitherSkull.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/WitherSkull.setDangerous(Z)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/WitherSkull;
4: iload_1
5: invokevirtual #29                 // Method net/minecraft/world/entity/projectile/WitherSkull.setDangerous:(Z)V
8: return
```


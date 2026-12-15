# org.bukkit.entity.SpectralArrow

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getGlowingTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSpectralArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSpectralArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/SpectralArrow;
4: getfield      #39                 // Field net/minecraft/world/entity/projectile/SpectralArrow.duration:I
7: ireturn
```

## setGlowingTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSpectralArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSpectralArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/SpectralArrow;
4: iload_1
5: putfield      #39                 // Field net/minecraft/world/entity/projectile/SpectralArrow.duration:I
8: return
```


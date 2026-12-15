# org.bukkit.entity.AbstractWindCharge

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## explode()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractWindCharge`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractWindCharge.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.position()Lnet/minecraft/world/phys/Vec3;` — 없음
  - `net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.explode(Lnet/minecraft/world/phys/Vec3;)V` — 없음
  - `net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.discard(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/windcharge/AbstractWindCharge;
4: aload_0
5: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/windcharge/AbstractWindCharge;
8: invokevirtual #35                 // Method net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.position:()Lnet/minecraft/world/phys/Vec3;
11: invokevirtual #38                 // Method net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.explode:(Lnet/minecraft/world/phys/Vec3;)V
14: aload_0
15: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/windcharge/AbstractWindCharge;
18: getstatic     #42                 // Field org/bukkit/event/entity/EntityRemoveEvent$Cause.EXPLODE:Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;
21: invokevirtual #46                 // Method net/minecraft/world/entity/projectile/windcharge/AbstractWindCharge.discard:(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V
24: return
```


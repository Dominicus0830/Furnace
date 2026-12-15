# org.bukkit.entity.minecart.HopperMinecart

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getPickupCooldown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartHopper.java`
- 부르는 NMS 메서드: 없음

```
0: new           #79                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #81                 // String Hopper minecarts don\'t have cooldowns
6: invokespecial #84                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## isEnabled()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartHopper.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartHopper.isEnabled()Z` — 없음

```
0: aload_0
1: invokevirtual #62                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartHopper;
4: invokevirtual #66                 // Method net/minecraft/world/entity/vehicle/MinecartHopper.isEnabled:()Z
7: ireturn
```

## setEnabled(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartHopper.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartHopper.setEnabled(Z)V` — 없음

```
0: aload_0
1: invokevirtual #62                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartHopper;
4: iload_1
5: invokevirtual #70                 // Method net/minecraft/world/entity/vehicle/MinecartHopper.setEnabled:(Z)V
8: return
```

## setPickupCooldown(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartHopper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartHopper.java`
- 부르는 NMS 메서드: 없음

```
0: new           #79                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #81                 // String Hopper minecarts don\'t have cooldowns
6: invokespecial #84                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```


# org.bukkit.inventory.meta.Damageable

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## clone()Lorg/bukkit/inventory/meta/Damageable;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #315                // Method clone:()Lorg/bukkit/craftbukkit/inventory/CraftMetaArmor;
4: areturn
```

## getMaxDamage()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokespecial #322                // Method org/bukkit/craftbukkit/inventory/CraftMetaItem.getMaxDamage:()I
4: ireturn
```

## hasDamageValue()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokespecial #331                // Method org/bukkit/craftbukkit/inventory/CraftMetaItem.hasDamageValue:()Z
4: ireturn
```

## hasMaxDamage()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokespecial #325                // Method org/bukkit/craftbukkit/inventory/CraftMetaItem.hasMaxDamage:()Z
4: ireturn
```

## resetDamage()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokespecial #328                // Method org/bukkit/craftbukkit/inventory/CraftMetaItem.resetDamage:()V
4: return
```

## setMaxDamage(Ljava/lang/Integer;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftMetaArmor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftMetaArmor.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokespecial #319                // Method org/bukkit/craftbukkit/inventory/CraftMetaItem.setMaxDamage:(Ljava/lang/Integer;)V
5: return
```


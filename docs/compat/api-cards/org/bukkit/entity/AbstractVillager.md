# org.bukkit.entity.AbstractVillager

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getInventory()Lorg/bukkit/inventory/Inventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/AbstractVillager.getInventory()Lnet/minecraft/world/SimpleContainer;` — 없음

```
0: new           #43                 // class org/bukkit/craftbukkit/inventory/CraftInventory
3: dup
4: aload_0
5: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/AbstractVillager;
8: invokevirtual #48                 // Method net/minecraft/world/entity/npc/AbstractVillager.getInventory:()Lnet/minecraft/world/SimpleContainer;
11: invokespecial #51                 // Method org/bukkit/craftbukkit/inventory/CraftInventory."<init>":(Lnet/minecraft/world/Container;)V
14: areturn
```

## resetOffers()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/AbstractVillager.resetOffers()V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/npc/AbstractVillager;
4: invokevirtual #55                 // Method net/minecraft/world/entity/npc/AbstractVillager.resetOffers:()V
7: return
```


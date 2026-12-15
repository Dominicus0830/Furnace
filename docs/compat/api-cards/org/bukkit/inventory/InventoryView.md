# org.bukkit.inventory.InventoryView

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## setProperty(Lorg/bukkit/inventory/InventoryView$Property;I)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftAbstractInventoryView`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftAbstractInventoryView.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #42                 // Method getPlayer:()Lorg/bukkit/entity/HumanEntity;
4: aload_1
5: iload_2
6: invokeinterface #158,  3          // InterfaceMethod org/bukkit/entity/HumanEntity.setWindowProperty:(Lorg/bukkit/inventory/InventoryView$Property;I)Z
11: ireturn
```


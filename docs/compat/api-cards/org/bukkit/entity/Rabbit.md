# org.bukkit.entity.Rabbit

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getMoreCarrotTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRabbit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRabbit.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #68                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Rabbit;
4: getfield      #94                 // Field net/minecraft/world/entity/animal/Rabbit.moreCarrotTicks:I
7: ireturn
```

## getRabbitType()Lorg/bukkit/entity/Rabbit$Type;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRabbit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRabbit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Rabbit.getVariant()Lnet/minecraft/world/entity/animal/Rabbit$Variant;` — 없음
  - `net/minecraft/world/entity/animal/Rabbit$Variant.ordinal()I` — 클래스 없음

```
0: invokestatic  #66                 // Method org/bukkit/entity/Rabbit$Type.values:()[Lorg/bukkit/entity/Rabbit$Type;
3: aload_0
4: invokevirtual #68                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Rabbit;
7: invokevirtual #72                 // Method net/minecraft/world/entity/animal/Rabbit.getVariant:()Lnet/minecraft/world/entity/animal/Rabbit$Variant;
10: invokevirtual #76                 // Method net/minecraft/world/entity/animal/Rabbit$Variant.ordinal:()I
13: aaload
14: areturn
```

## setMoreCarrotTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRabbit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRabbit.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #68                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Rabbit;
4: iload_1
5: putfield      #94                 // Field net/minecraft/world/entity/animal/Rabbit.moreCarrotTicks:I
8: return
```

## setRabbitType(Lorg/bukkit/entity/Rabbit$Type;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRabbit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRabbit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Rabbit$Variant.values()[Lnet/minecraft/world/entity/animal/Rabbit$Variant;` — 클래스 없음
  - `net/minecraft/world/entity/animal/Rabbit.setVariant(Lnet/minecraft/world/entity/animal/Rabbit$Variant;)V` — 없음

```
0: aload_0
1: invokevirtual #68                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Rabbit;
4: invokestatic  #81                 // Method net/minecraft/world/entity/animal/Rabbit$Variant.values:()[Lnet/minecraft/world/entity/animal/Rabbit$Variant;
7: aload_1
8: invokevirtual #82                 // Method org/bukkit/entity/Rabbit$Type.ordinal:()I
11: aaload
12: invokevirtual #86                 // Method net/minecraft/world/entity/animal/Rabbit.setVariant:(Lnet/minecraft/world/entity/animal/Rabbit$Variant;)V
15: return
```


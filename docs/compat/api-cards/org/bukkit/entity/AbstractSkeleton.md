# org.bukkit.entity.AbstractSkeleton

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getSkeletonType()Lorg/bukkit/entity/Skeleton$SkeletonType;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBogged`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBogged.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #44                 // Field org/bukkit/entity/Skeleton$SkeletonType.BOGGED:Lorg/bukkit/entity/Skeleton$SkeletonType;
3: areturn
```

## setShouldBurnInDay(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractSkeleton.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/AbstractSkeleton.setShouldBurnInDay(Z)V` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/monster/AbstractSkeleton;
4: iload_1
5: invokevirtual #54                 // Method net/minecraft/world/entity/monster/AbstractSkeleton.setShouldBurnInDay:(Z)V
8: return
```

## setSkeletonType(Lorg/bukkit/entity/Skeleton$SkeletonType;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractSkeleton.java`
- 부르는 NMS 메서드: 없음

```
0: new           #30                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #32                 // String Not supported.
6: invokespecial #35                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## shouldBurnInDay()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractSkeleton.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/AbstractSkeleton.shouldBurnInDay()Z` — 없음

```
0: aload_0
1: invokevirtual #48                 // Method getHandle:()Lnet/minecraft/world/entity/monster/AbstractSkeleton;
4: invokevirtual #50                 // Method net/minecraft/world/entity/monster/AbstractSkeleton.shouldBurnInDay:()Z
7: ireturn
```


package org.bukkit.entity;

/** 나이가 있는 생물(Bukkit 계층 이름). 좀비·조글린·피글린은 아기 깃발만 있어 나이 -1/0 으로 보인다. */
public interface Ageable extends Creature {

    /** 나이(음수 = 아기, 0 = 번식 가능 어른, 양수 = 번식 쉼). */
    int getAge();

    void setAge(int age);

    /** Paper 나이 고정(자라지도 번식 쉼이 줄지도 않는다). */
    void setAgeLock(boolean lock);

    boolean getAgeLock();

    /** 어른이면 나이 -24000. */
    void setBaby();

    /** 아기면 나이 0. */
    void setAdult();

    boolean isAdult();

    /** 나이가 0 인가. */
    boolean canBreed();

    /** 참이면 나이 0, 거짓이고 어른이면 6000. */
    void setBreed(boolean breed);
}

package org.bukkit.entity;

/** 번식하는 생물(Bukkit 계층 이름). Paper 는 Ageable 의 나이 고정·번식 멤버를 여기 다시 선언한다. */
public interface Breedable extends Ageable {

    @Override
    void setAgeLock(boolean lock);

    @Override
    boolean getAgeLock();

    @Override
    boolean canBreed();

    @Override
    void setBreed(boolean breed);
}

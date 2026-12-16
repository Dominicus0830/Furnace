package org.bukkit.entity;

public interface Tadpole extends Fish {


    int getAge();

    void setAge(int age);

    void setAgeLock(boolean ageLock);

    boolean getAgeLock();
}

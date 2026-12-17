package org.bukkit.entity.minecart;

/** Paper 1.21.1 PoweredMinecart: 화로 수레. */
public interface PoweredMinecart extends org.bukkit.entity.Minecart {

    int getFuel();

    void setFuel(int ticks);

    double getPushX();

    double getPushZ();

    void setPushX(double xPush);

    void setPushZ(double zPush);
}

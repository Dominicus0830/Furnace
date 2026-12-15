package org.bukkit.inventory.meta;

import org.bukkit.Color;
import org.bukkit.map.MapView;

/** Paper 1.21.1 MapMeta — 채워진 지도(FILLED_MAP)의 번호·배율·색. */
public interface MapMeta extends ItemMeta {

    boolean hasMapId();

    int getMapId();

    @Deprecated
    void setMapId(int id);

    boolean hasMapView();

    MapView getMapView();

    void setMapView(MapView map);

    boolean isScaling();

    void setScaling(boolean value);

    @Deprecated
    boolean hasLocationName();

    @Deprecated
    String getLocationName();

    @Deprecated
    void setLocationName(String name);

    boolean hasColor();

    Color getColor();

    void setColor(Color color);

    @Override
    MapMeta clone();
}

package org.bukkit.event.server;

import org.bukkit.event.HandlerList;
import org.bukkit.map.MapView;

/** 지도 데이터가 처음 읽히거나 만들어질 때(Paper ServerLevel#getMapData·setMapData) 불린다. 플러그인이 그리기 도구를 붙일 자리. */
public class MapInitializeEvent extends ServerEvent {

    private static final HandlerList handlers = new HandlerList();
    private final MapView mapView;

    public MapInitializeEvent(final MapView mapView) { this.mapView = mapView; }

    public MapView getMap() { return mapView; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}

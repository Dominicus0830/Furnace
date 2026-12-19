package org.bukkit.craftbukkit;

import com.google.common.base.Preconditions;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.ServerLinks;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper CraftServerLinks: 서버 링크 목록. 살아 있는 것은 서버({@code Furnace.serverLinks()})의 목록을 읽고 쓰며,
 * {@link #copy()} 는 떨어진 사본이다(서버에 닿지 않는다).
 */
public class CraftServerLinks implements ServerLinks {

    private static final org.domi.furnace.api.net.ServerLinks.KnownType[] KNOWN = org.domi.furnace.api.net.ServerLinks.KnownType.values();

    private final boolean live;
    private List<org.domi.furnace.api.net.ServerLinks.Link> detached;

    /** 살아 있는 목록(Paper CraftServerLinks(DedicatedServer)). */
    public CraftServerLinks() {
        this.live = true;
    }

    private CraftServerLinks(List<org.domi.furnace.api.net.ServerLinks.Link> links) {
        this.live = false;
        this.detached = links;
    }

    @Override
    public ServerLink getLink(Type type) {
        Preconditions.checkArgument(type != null, "type cannot be null");
        var known = fromBukkit(type);
        for (var l : links()) if (l.type() == known) return new CraftServerLink(l);
        return null;
    }

    @Override
    public List<ServerLink> getLinks() {
        return links().stream().<ServerLink>map(CraftServerLink::new).toList();
    }

    @Override
    public ServerLink setLink(Type type, URI url) {
        Preconditions.checkArgument(type != null, "type cannot be null");
        Preconditions.checkArgument(url != null, "url cannot be null");
        ServerLink existing = getLink(type);
        if (existing != null) removeLink(existing);
        return addLink(type, url);
    }

    @Override
    public ServerLink addLink(Type type, URI url) {
        Preconditions.checkArgument(type != null, "type cannot be null");
        Preconditions.checkArgument(url != null, "url cannot be null");
        var link = new CraftServerLink(org.domi.furnace.api.net.ServerLinks.Link.known(fromBukkit(type), url));
        addLink(link);
        return link;
    }

    @Override
    public ServerLink addLink(Component displayName, URI url) {
        Preconditions.checkArgument(displayName != null, "displayName cannot be null");
        Preconditions.checkArgument(url != null, "url cannot be null");
        var link = new CraftServerLink(org.domi.furnace.api.net.ServerLinks.Link.custom(AdventureBridge.text(displayName), url));
        addLink(link);
        return link;
    }

    @Override
    @SuppressWarnings("deprecation")
    public ServerLink addLink(String displayName, URI url) {
        Preconditions.checkArgument(displayName != null, "displayName cannot be null");
        Preconditions.checkArgument(url != null, "url cannot be null");
        var link = new CraftServerLink(org.domi.furnace.api.net.ServerLinks.Link.custom(Compat.message(displayName), url));
        addLink(link);
        return link;
    }

    private void addLink(CraftServerLink link) {
        var list = new ArrayList<>(links());
        list.add(link.handle);
        setLinks(list);
    }

    @Override
    public boolean removeLink(ServerLink link) {
        Preconditions.checkArgument(link != null, "link cannot be null");
        var list = new ArrayList<>(links());
        boolean removed = list.remove(((CraftServerLink) link).handle);
        setLinks(list);
        return removed;
    }

    /** 떨어진 사본(서버에 닿지 않는다) — 접속자별 PlayerLinksSendEvent 용. */
    public static CraftServerLinks detachedOf(List<org.domi.furnace.api.net.ServerLinks.Link> links) { return new CraftServerLinks(List.copyOf(links)); }

    /** 지금 목록(Furnace 링크). */
    public List<org.domi.furnace.api.net.ServerLinks.Link> furnaceLinks() { return links(); }

    @Override
    public ServerLinks copy() {
        return new CraftServerLinks(links());
    }

    private List<org.domi.furnace.api.net.ServerLinks.Link> links() {
        return live ? Compat.furnace().serverLinks().links() : detached;
    }

    private void setLinks(List<org.domi.furnace.api.net.ServerLinks.Link> links) {
        if (live) Compat.furnace().serverLinks().set(links);
        else this.detached = List.copyOf(links);
    }

    private static org.domi.furnace.api.net.ServerLinks.KnownType fromBukkit(Type type) {
        return KNOWN[type.ordinal()];
    }

    private static Type fromNMS(org.domi.furnace.api.net.ServerLinks.KnownType type) {
        return Type.values()[type.ordinal()];
    }

    public static class CraftServerLink implements ServerLink {

        private final org.domi.furnace.api.net.ServerLinks.Link handle;

        public CraftServerLink(org.domi.furnace.api.net.ServerLinks.Link handle) {
            this.handle = handle;
        }

        @Override
        public Type getType() {
            return handle.type() == null ? null : fromNMS(handle.type());
        }

        @Override
        public String getDisplayName() {
            return org.domi.furnace.api.text.serializer.LegacyTextSerializer.section().serialize(handle.displayName());
        }

        @Override
        public Component displayName() {
            return AdventureBridge.component(handle.displayName());
        }

        @Override
        public URI getUrl() {
            return handle.url();
        }
    }
}

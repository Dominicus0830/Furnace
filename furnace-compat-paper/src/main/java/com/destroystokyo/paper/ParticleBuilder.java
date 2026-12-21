package com.destroystokyo.paper;

import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import java.util.Collection;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.NumberConversions;

/**
 * Paper ParticleBuilder(1.21.1 몸통과 같게): 입자 하나를 여러 설정으로 만들어 {@link World#spawnParticle} 로 보낸다.
 * 이 클래스가 있는지로 Paper 를 알아보는 플러그인이 많다(nightcore 의 Version.checkPaper, 2026-12-21 실측).
 */
public class ParticleBuilder implements Cloneable {

    private Particle particle;
    private List<Player> receivers;
    private Player source;
    private Location location;
    private int count = 1;
    private double offsetX = 0, offsetY = 0, offsetZ = 0;
    private double extra = 1;
    private Object data;
    private boolean force = true;

    public ParticleBuilder(Particle particle) {
        this.particle = particle;
    }

    /** 지금 설정으로 보낸다. 받는 사람을 정하지 않았으면 그 월드 모두. */
    public ParticleBuilder spawn() {
        if (this.location == null) {
            throw new IllegalStateException("Please specify location for this particle");
        }
        this.location.getWorld().spawnParticle(this.particle, this.receivers, this.source,
                this.location.getX(), this.location.getY(), this.location.getZ(),
                this.count, this.offsetX, this.offsetY, this.offsetZ, this.extra, this.data, this.force);
        return this;
    }

    public Particle particle() { return this.particle; }

    public ParticleBuilder particle(final Particle particle) {
        this.particle = particle;
        return this;
    }

    public List<Player> receivers() { return this.receivers; }

    /** 보낼 사람이 있는가(정하지 않았으면 그 월드에 플레이어가 있는가). */
    public boolean hasReceivers() {
        return (this.receivers == null && this.location != null && !this.location.getWorld().getPlayers().isEmpty())
                || (this.receivers != null && !this.receivers.isEmpty());
    }

    /** 받는 사람을 그 월드 모두로 되돌린다. */
    public ParticleBuilder allPlayers() {
        this.receivers = null;
        return this;
    }

    public ParticleBuilder receivers(final List<Player> receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    public ParticleBuilder receivers(final Collection<Player> receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    public ParticleBuilder receivers(final Player... receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    /** 위치에서 정육면체 반경 안의 플레이어. */
    public ParticleBuilder receivers(final int radius) {
        return this.receivers(radius, radius);
    }

    /** byDistance 면 구(거리), 아니면 정육면체 반경. */
    public ParticleBuilder receivers(final int radius, final boolean byDistance) {
        if (!byDistance) {
            return this.receivers(radius, radius, radius);
        } else {
            this.receivers = Lists.newArrayList();
            for (final Player nearbyPlayer : this.location.getWorld().getNearbyPlayers(this.location, radius, radius, radius)) {
                final Location loc = nearbyPlayer.getLocation();
                final double x = NumberConversions.square(this.location.getX() - loc.getX());
                final double y = NumberConversions.square(this.location.getY() - loc.getY());
                final double z = NumberConversions.square(this.location.getZ() - loc.getZ());
                if (Math.sqrt(x + y + z) > radius) {
                    continue;
                }
                this.receivers.add(nearbyPlayer);
            }
            return this;
        }
    }

    public ParticleBuilder receivers(final int xzRadius, final int yRadius) {
        return this.receivers(xzRadius, yRadius, xzRadius);
    }

    /** byDistance 면 원기둥(수평 거리·높이), 아니면 상자. */
    public ParticleBuilder receivers(final int xzRadius, final int yRadius, final boolean byDistance) {
        if (!byDistance) {
            return this.receivers(xzRadius, yRadius, xzRadius);
        } else {
            this.receivers = Lists.newArrayList();
            for (final Player nearbyPlayer : this.location.getWorld().getNearbyPlayers(this.location, xzRadius, yRadius, xzRadius)) {
                final Location loc = nearbyPlayer.getLocation();
                if (Math.abs(loc.getY() - this.location.getY()) > yRadius) {
                    continue;
                }
                final double x = NumberConversions.square(this.location.getX() - loc.getX());
                final double z = NumberConversions.square(this.location.getZ() - loc.getZ());
                if (x + z > NumberConversions.square(xzRadius)) {
                    continue;
                }
                this.receivers.add(nearbyPlayer);
            }
            return this;
        }
    }

    public ParticleBuilder receivers(final int xRadius, final int yRadius, final int zRadius) {
        if (this.location == null) {
            throw new IllegalStateException("Please set location first");
        }
        return this.receivers(this.location.getWorld().getNearbyPlayers(this.location, xRadius, yRadius, zRadius));
    }

    public Player source() { return this.source; }

    public ParticleBuilder source(final Player source) {
        this.source = source;
        return this;
    }

    public Location location() { return this.location; }

    public ParticleBuilder location(final Location location) {
        this.location = location.clone();
        return this;
    }

    public ParticleBuilder location(final World world, final double x, final double y, final double z) {
        this.location = new Location(world, x, y, z);
        return this;
    }

    public int count() { return this.count; }

    public ParticleBuilder count(final int count) {
        this.count = count;
        return this;
    }

    public double offsetX() { return this.offsetX; }

    public double offsetY() { return this.offsetY; }

    public double offsetZ() { return this.offsetZ; }

    public ParticleBuilder offset(final double offsetX, final double offsetY, final double offsetZ) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        return this;
    }

    public double extra() { return this.extra; }

    public ParticleBuilder extra(final double extra) {
        this.extra = extra;
        return this;
    }

    @SuppressWarnings("unchecked")
    public <T> T data() { return (T) this.data; }

    public <T> ParticleBuilder data(final T data) {
        this.data = data;
        return this;
    }

    public boolean force() { return this.force; }

    public ParticleBuilder force(final boolean force) {
        this.force = force;
        return this;
    }

    /** 색: 입자 자료형이 Color 면 그 색, 아니면 크기 1 의 DustOptions. */
    public ParticleBuilder color(final Color color) {
        if (this.particle.getDataType() == Color.class) {
            return this.data(color);
        }
        return this.color(color, 1);
    }

    public ParticleBuilder color(final Color color, final float size) {
        if (this.particle.getDataType() != Particle.DustOptions.class && color != null) {
            throw new IllegalStateException("The combination of Color and size cannot be set on this particle type.");
        }
        // 색이 null 이면 자료를 지운다
        if (color == null) {
            if (this.data instanceof Particle.DustOptions) {
                return this.data(null);
            } else {
                return this;
            }
        }
        return this.data(new Particle.DustOptions(color, size));
    }

    public ParticleBuilder color(final int r, final int g, final int b) {
        return this.color(Color.fromRGB(r, g, b));
    }

    /** RGB 또는 ARGB 정수(알파 바이트가 0 이면 RGB). */
    public ParticleBuilder color(final int rgb) {
        final int alpha = (rgb >> 24) & 0xFF;
        if (alpha == 0) {
            return this.color(Color.fromRGB(rgb));
        }
        return this.color(Color.fromARGB(rgb));
    }

    public ParticleBuilder color(final int a, final int r, final int g, final int b) {
        return this.color(Color.fromARGB(a, r, g, b));
    }

    public ParticleBuilder colorTransition(final Color fromColor, final Color toColor) {
        return this.colorTransition(fromColor, toColor, 1);
    }

    public ParticleBuilder colorTransition(final int fromR, final int fromG, final int fromB, final int toR, final int toG, final int toB) {
        return this.colorTransition(Color.fromRGB(fromR, fromG, fromB), Color.fromRGB(toR, toG, toB));
    }

    public ParticleBuilder colorTransition(final int fromRgb, final int toRgb) {
        return this.colorTransition(Color.fromRGB(fromRgb), Color.fromRGB(toRgb));
    }

    public ParticleBuilder colorTransition(final Color fromColor, final Color toColor, final float size) {
        Preconditions.checkArgument(fromColor != null, "Cannot define color transition with null fromColor.");
        Preconditions.checkArgument(toColor != null, "Cannot define color transition with null toColor.");
        Preconditions.checkArgument(this.particle() == Particle.DUST_COLOR_TRANSITION, "Can only define a color transition on particle DUST_COLOR_TRANSITION.");
        return this.data(new Particle.DustTransition(fromColor, toColor, size));
    }

    @Override
    public ParticleBuilder clone() {
        try {
            final ParticleBuilder builder = (ParticleBuilder) super.clone();
            if (this.location != null) builder.location = this.location.clone();
            if (this.receivers != null) builder.receivers = new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(this.receivers);
            return builder;
        } catch (final CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }
}

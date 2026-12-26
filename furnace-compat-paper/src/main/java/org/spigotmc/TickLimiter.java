package org.spigotmc;

/** Spigot: 한 틱에서 정한 밀리초까지만 일하게 하는 시계. */
public class TickLimiter {

    private final int maxTime;
    private long startTime;

    public TickLimiter(int maxTime) { this.maxTime = maxTime; }

    public void initTick() { startTime = System.currentTimeMillis(); }

    public boolean shouldContinue() { return System.currentTimeMillis() - startTime < maxTime; }
}

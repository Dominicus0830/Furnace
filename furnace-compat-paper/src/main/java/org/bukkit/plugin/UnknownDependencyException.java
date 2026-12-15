package org.bukkit.plugin;

/** 플러그인이 없는 의존을 요구할 때(Bukkit 과 같은 RuntimeException). */
public class UnknownDependencyException extends RuntimeException {

    public UnknownDependencyException(Throwable throwable) { super(throwable); }

    public UnknownDependencyException(String message) { super(message); }

    public UnknownDependencyException(Throwable throwable, String message) { super(message, throwable); }

    public UnknownDependencyException() {}

    // Paper start
    /**
     * Create a new {@link UnknownDependencyException} with a message informing
     * about which dependencies are missing for what plugin.
     *
     * @param missingDependencies missing dependencies
     * @param pluginName plugin which is missing said dependencies
     */
    public UnknownDependencyException(final @org.jetbrains.annotations.NotNull java.util.Collection<String> missingDependencies, final @org.jetbrains.annotations.NotNull String pluginName) {
        this("Unknown/missing dependency plugins: [" + String.join(", ", missingDependencies) + "]. Please download and install these plugins to run '" + pluginName + "'.");
    }
}

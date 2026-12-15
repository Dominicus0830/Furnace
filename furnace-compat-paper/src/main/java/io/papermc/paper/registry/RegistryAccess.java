package io.papermc.paper.registry;

import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 접근(클래스나 RegistryKey 로 Bukkit 레지스트리를 얻는다). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryAccess {

    static RegistryAccess registryAccess() { return PaperRegistries.access(); }

    /** 값 형식으로 레지스트리를 얻는다. 모르는 형식이면 IllegalArgumentException. */
    <T extends Keyed> Registry<T> getRegistry(Class<T> type);

    /** 레지스트리 키로 레지스트리를 얻는다. */
    <T extends Keyed> Registry<T> getRegistry(RegistryKey<T> key);
}

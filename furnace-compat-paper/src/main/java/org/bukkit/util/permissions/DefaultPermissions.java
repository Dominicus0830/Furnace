package org.bukkit.util.permissions;

import org.bukkit.Bukkit;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

/**
 * Bukkit 기본 권한 올리기 도우미(Paper 1.21.1 바이트코드와 같은 순서). 서버는 플러그인을 다 켠 뒤 {@link #registerCorePermissions()} 를 부른다.
 * 이미 있는 이름이면 있는 객체를 돌려준다. {@code withLegacy} 의 "craft" 접두 권한은 Bukkit 처럼 만들기만 하고 올리지 않는다
 * (Bukkit 이 legacy 대신 원래 권한을 다시 올린다 — 그대로 따른다).
 */
public final class DefaultPermissions {
    private static final String ROOT = "craftbukkit";
    private static final String LEGACY_PREFIX = "craft";

    private DefaultPermissions() {}

    public static Permission registerPermission(Permission perm) { return registerPermission(perm, true); }

    public static Permission registerPermission(Permission perm, boolean withLegacy) {
        Permission result = perm;
        try {
            Bukkit.getPluginManager().addPermission(perm);
        } catch (IllegalArgumentException ex) {
            result = Bukkit.getPluginManager().getPermission(perm.getName());
            assert result != null;
        }
        if (withLegacy) {
            Permission legacy = new Permission(LEGACY_PREFIX + result.getName(), result.getDescription(), PermissionDefault.FALSE);
            legacy.getChildren().put(result.getName(), true);
            registerPermission(perm, false);
        }
        return result;
    }

    public static Permission registerPermission(Permission perm, Permission parent) {
        parent.getChildren().put(perm.getName(), true);
        return registerPermission(perm);
    }

    public static Permission registerPermission(String name, String desc) { return registerPermission(new Permission(name, desc)); }

    public static Permission registerPermission(String name, String desc, Permission parent) {
        Permission perm = registerPermission(name, desc);
        parent.getChildren().put(perm.getName(), true);
        return perm;
    }

    public static Permission registerPermission(String name, String desc, PermissionDefault def) {
        return registerPermission(new Permission(name, desc, def));
    }

    public static Permission registerPermission(String name, String desc, PermissionDefault def, Permission parent) {
        Permission perm = registerPermission(name, desc, def);
        parent.getChildren().put(perm.getName(), true);
        return perm;
    }

    public static Permission registerPermission(String name, String desc, PermissionDefault def, java.util.Map<String, Boolean> children) {
        return registerPermission(new Permission(name, desc, def, children));
    }

    public static Permission registerPermission(String name, String desc, PermissionDefault def, java.util.Map<String, Boolean> children, Permission parent) {
        Permission perm = registerPermission(name, desc, def, children);
        parent.getChildren().put(perm.getName(), true);
        return perm;
    }

    public static void registerCorePermissions() {
        Permission parent = registerPermission(ROOT, "Gives the user the ability to use all CraftBukkit utilities and commands");
        CommandPermissions.registerPermissions(parent);
        BroadcastPermissions.registerPermissions(parent);
        parent.recalculatePermissibles();
    }
}

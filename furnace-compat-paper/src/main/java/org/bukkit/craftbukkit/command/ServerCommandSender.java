package org.bukkit.craftbukkit.command;

import org.bukkit.Server;
import org.bukkit.command.CommandSender;

/** Paper 와 같은 자리의 발신자 공통 상위(콘솔·RCON·그 밖 Furnace 발신자 — T-264). */
public abstract class ServerCommandSender implements CommandSender {

    protected ServerCommandSender() {}

    /** Paper ServerCommandSender(perm): 주어진 권한 자료를 쓴다. */
    public ServerCommandSender(org.bukkit.permissions.PermissibleBase perm) { this.perm = perm; }

    @Override
    public Server getServer() { return org.bukkit.Bukkit.getServer(); }

    /**
     * Paper ServerCommandSender 의 {@code perm}: 콘솔·RCON 도 Bukkit 권한 첨부를 받는다(PowerRanks 가 콘솔의 getEffectivePermissions 를 읽는다,
     * 2026-12-21 실측). 처음 쓸 때 만든다. 첨부·기본 권한으로 정해진 값은 이것이, 나머지는 하위 클래스의 Furnace 판정이 답한다.
     */
    private volatile org.bukkit.permissions.PermissibleBase perm;

    protected final org.bukkit.permissions.PermissibleBase perm() {
        org.bukkit.permissions.PermissibleBase p = perm;
        if (p == null) {
            synchronized (this) {
                if ((p = perm) == null) perm = p = new org.bukkit.permissions.PermissibleBase(this);
            }
        }
        return p;
    }

    /** 첨부로 정해진 값이 있으면 그 값(없으면 null) — 하위 클래스의 isPermissionSet·hasPermission 이 먼저 본다. */
    protected final Boolean attachedValue(String name) {
        org.bukkit.permissions.PermissibleBase p = perm;
        if (p == null || name == null) return null;
        String n = name.toLowerCase(java.util.Locale.ROOT);
        for (org.bukkit.permissions.PermissionAttachmentInfo i : p.getEffectivePermissions()) {
            if (i.getAttachment() != null && i.getPermission().equals(n)) return i.getValue();
        }
        return null;
    }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value) { return perm().addAttachment(plugin, name, value); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin) { return perm().addAttachment(plugin); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value, int ticks) { return perm().addAttachment(plugin, name, value, ticks); }

    @Override
    public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, int ticks) { return perm().addAttachment(plugin, ticks); }

    @Override
    public void removeAttachment(org.bukkit.permissions.PermissionAttachment attachment) { perm().removeAttachment(attachment); }

    @Override
    public void recalculatePermissions() {
        org.bukkit.permissions.PermissibleBase p = perm;   // 아직 안 만들었으면 다시 셀 것이 없다(만들 때 센다 — 여기서 만들면 권한 등록 중 되부름이 된다)
        if (p == null || recalculating.get() != null) return;   // 다시 세는 중 기본 권한 보기가 Permission 을 처음 만들면 되불린다 — 바깥 셈이 그것까지 센다
        recalculating.set(Boolean.TRUE);
        try {
            p.recalculatePermissions();
        } finally {
            recalculating.remove();
        }
    }

    private final ThreadLocal<Boolean> recalculating = new ThreadLocal<>();

    @Override
    public java.util.Set<org.bukkit.permissions.PermissionAttachmentInfo> getEffectivePermissions() { return perm().getEffectivePermissions(); }

    /** Paper: 표시 이름(name())·권한 검사 포인터. */
    private net.kyori.adventure.pointer.Pointers adventure$pointers;

    @Override
    public net.kyori.adventure.pointer.Pointers pointers() {
        if (adventure$pointers == null) {
            adventure$pointers = net.kyori.adventure.pointer.Pointers.builder()
                    .withDynamic(net.kyori.adventure.identity.Identity.DISPLAY_NAME, this::name)
                    .withStatic(net.kyori.adventure.permission.PermissionChecker.POINTER, this::permissionValue)
                    .build();
        }
        return adventure$pointers;
    }
}

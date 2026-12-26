package net.minecraft.world.entity.ai.attributes;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * 한 엔티티의 한 속성(Mojang 이름 shim, NMS shim 3번 묶음 — VeinMiner 채굴 속도, squaremap 방어 수치). {@code LivingEntity#getAttribute(Attribute)} 가
 * 준다. 상태를 따로 들지 않고 서버의 그 엔티티 속성(Furnace {@link org.domi.furnace.api.entity.attribute.AttributeInstance})을 본다 — /attribute 명령·
 * 장비·효과 수정자와 같은 상태다.
 * <ul>
 *   <li>그 엔티티의 주인 스레드(플레이어는 그 플레이어의 region 스레드)면 바닐라처럼 곧바로 읽고 쓴다.</li>
 *   <li>다른 스레드에서 읽으면 그 순간 값(플레이어는 최근 값), 쓰면 주인 스레드로 넘긴다. 그때 돌려줄 값(뗐는가)은 부른 순간의 수정자 목록으로 답하고,
 *       같은 UUID 를 다시 다는 오류도 그 목록으로 판정한다. 넘긴 쓰기가 실패하면(엔티티가 사라짐 등) 플러그인마다 한 번 콘솔 경고.</li>
 * </ul>
 * 저장하는 수정자인지 물어야 하는 {@code replaceFrom}·{@code save} 는 엔티티에 붙은 속성이면 주인 스레드에서만 된다.
 */
class AttributeInstance {

    private static final String WHAT = "AttributeInstance";

    private final Attribute attribute;
    private final org.domi.furnace.api.entity.LivingEntity entity;
    /** 이 속성을 가진 엔티티(엔티티에 붙지 않은 속성이면 null). */
    private final net.minecraft.world.entity.LivingEntity self;
    private final org.domi.furnace.api.entity.attribute.Attribute furnace;
    /** 월드 밖 엔티티의 속성: 세션 위 기록 프록시(DetachedEntityHandle). 읽기는 세션 값, 쓰기는 기록되어 넣을 때 재생된다. 아니면 null. */
    private final org.domi.furnace.api.entity.attribute.AttributeInstance sessionInstance;

    // ---- 엔티티에 붙지 않은(바닐라 생성자로 만든) 속성: 값만 든다. 필드 이름과 계산은 바닐라와 같다.
    private final java.util.Map<AttributeModifier.Operation, Set<AttributeModifier>> modifiersByOperation = new java.util.EnumMap<>(AttributeModifier.Operation.class);
    private final java.util.Map<UUID, AttributeModifier> modifierById = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>();
    private final Set<AttributeModifier> permanentModifiers = new it.unimi.dsi.fastutil.objects.ObjectArraySet<>();
    private double baseValue;
    private boolean dirty = true;
    private double cachedValue;
    private java.util.function.Consumer<AttributeInstance> onDirty;

    /** 바닐라 생성자: 기본값에서 시작하고, 값이 바뀔 때마다 onDirty 를 부른다. 서버 엔티티와 이어지지 않는다(플러그인이 계산용으로 만든다). */
    public AttributeInstance(Attribute attribute, java.util.function.Consumer<AttributeInstance> onDirty) {
        this.attribute = attribute;
        this.entity = null;
        this.self = null;
        this.furnace = null;
        this.sessionInstance = null;
        this.onDirty = onDirty;
        this.baseValue = attribute.getDefaultValue();
    }

    /** 바닐라: 값이 그대로여도 바뀐 것으로 친다. 엔티티에 붙은 속성은 서버가 다음 틱에 다시 보내고 최대 체력·흡수 상한도 다시 자른다. */
    protected void setDirty() {
        if (plain()) {
            dirty = true;
            onDirty.accept(this);
        } else org.domi.furnace.compat.nms.NmsEntityFields.setNamed(self, "LivingEntity#dirtyAttribute", org.domi.furnace.compat.nms.NmsAttributes.name(attribute));
    }

    /** 바닐라: 수정자 하나를 단다. 같은 UUID 가 있으면 IllegalArgumentException. */
    private void addModifier(AttributeModifier modifier) {
        if (!plain()) {
            addTransientModifier(modifier);
            return;
        }
        if (modifierById.putIfAbsent(modifier.getId(), modifier) != null) throw new IllegalArgumentException(TWICE);
        getModifiers(modifier.getOperation()).add(modifier);
        setDirty();
    }

    private static final String TWICE = "Modifier is already applied on this attribute!";

    private java.util.Collection<AttributeModifier> getModifiersOrEmpty(AttributeModifier.Operation op) {
        return plain() ? modifiersByOperation.getOrDefault(op, Set.of()) : getModifiers(op);
    }

    /** 바닐라: 지금 기본값과 수정자로 다시 계산한 값. */
    private double calculateValue() {
        if (!plain()) return getValue();
        double d = getBaseValue();
        for (AttributeModifier m : getModifiersOrEmpty(AttributeModifier.Operation.ADDITION)) d += m.getAmount();
        double e = d;
        for (AttributeModifier m : getModifiersOrEmpty(AttributeModifier.Operation.MULTIPLY_BASE)) e += d * m.getAmount();
        for (AttributeModifier m : getModifiersOrEmpty(AttributeModifier.Operation.MULTIPLY_TOTAL)) e *= 1.0 + m.getAmount();
        return attribute.sanitizeValue(e);
    }

    private AttributeInstance(net.minecraft.world.entity.LivingEntity self, Attribute attribute, org.domi.furnace.api.entity.LivingEntity entity, org.domi.furnace.api.entity.attribute.Attribute furnace) {
        this.self = self;
        this.attribute = attribute;
        this.entity = entity;
        this.furnace = furnace;
        this.sessionInstance = null;
    }

    private AttributeInstance(net.minecraft.world.entity.LivingEntity self, Attribute attribute, org.domi.furnace.api.entity.attribute.Attribute furnace,
                              org.domi.furnace.api.entity.attribute.AttributeInstance sessionInstance) {
        this.self = self;
        this.attribute = attribute;
        this.entity = null;
        this.furnace = furnace;
        this.sessionInstance = sessionInstance;
    }

    /** 바닐라 생성자로 만든(서버·세션 어디에도 안 붙은) 값 전용인가. */
    private boolean plain() { return entity == null && sessionInstance == null; }

    /** 호환 모듈 전용 — 월드 밖 엔티티(Paper 의 넣기 전 NMS 엔티티)의 속성. 그 엔티티가 이 속성을 가지면 세션 보기, 아니면 null. */
    public static AttributeInstance furnaceOfDetached(net.minecraft.world.entity.LivingEntity self, org.domi.furnace.api.entity.LivingEntityState state, Attribute attribute) {
        var a = org.domi.furnace.compat.nms.NmsAttributes.furnace(attribute);
        return state.attribute(a).map(i -> new AttributeInstance(self, attribute, a, i)).orElse(null);
    }

    /** 호환 모듈 전용 — 그 엔티티가 이 속성을 가지면 그 보기, 아니면 null(바닐라 getAttribute). */
    public static AttributeInstance furnaceOf(net.minecraft.world.entity.LivingEntity self, org.domi.furnace.api.entity.LivingEntity entity, Attribute attribute) {
        var a = org.domi.furnace.compat.nms.NmsAttributes.furnace(attribute);
        return EntityStates.hasAttribute(entity, a) ? new AttributeInstance(self, attribute, entity, a) : null;
    }

    public Attribute getAttribute() { return attribute; }

    public double getBaseValue() { return plain() ? baseValue : read(org.domi.furnace.api.entity.attribute.AttributeInstance::baseValue, h -> h.baseValue()); }

    public void setBaseValue(double value) {
        if (plain()) {
            if (value != baseValue) {
                baseValue = value;
                setDirty();
            }
            return;
        }
        write(i -> {
            i.setBaseValue(value);
            return null;
        }, () -> null);
    }

    /** 바닐라: 수정자까지 합쳐 범위로 자른 값. */
    public double getValue() {
        if (plain()) {
            if (dirty) {
                cachedValue = calculateValue();
                dirty = false;
            }
            return cachedValue;
        }
        return read(org.domi.furnace.api.entity.attribute.AttributeInstance::value, h -> h.value());
    }

    /** 바닐라: 달려 있는 수정자 전부(바꿀 수 없는 사본). */
    public Set<AttributeModifier> getModifiers() {
        if (plain()) return com.google.common.collect.ImmutableSet.copyOf(modifierById.values());
        var list = read(org.domi.furnace.api.entity.attribute.AttributeInstance::modifiers, h -> h.modifiers());
        Set<AttributeModifier> out = new LinkedHashSet<>();
        for (var m : list) out.add(org.domi.furnace.compat.nms.NmsAttributes.nms(m));
        return java.util.Collections.unmodifiableSet(out);
    }

    public AttributeModifier getModifier(UUID id) {
        if (plain()) return modifierById.get(id);
        for (AttributeModifier m : getModifiers()) if (m.getId().equals(id)) return m;
        return null;
    }

    public boolean hasModifier(AttributeModifier modifier) { return getModifier(modifier.getId()) != null; }

    /** 바닐라: 같은 UUID 가 있으면 IllegalArgumentException("Modifier is already applied on this attribute!"). 저장하지 않는다. */
    public void addTransientModifier(AttributeModifier modifier) {
        if (plain()) {
            addModifier(modifier);
            return;
        }
        var m = org.domi.furnace.compat.nms.NmsAttributes.furnace(modifier);
        write(i -> {
            i.addTransientModifier(m);
            return null;
        }, () -> {
            if (hasModifier(modifier)) throw new IllegalArgumentException(TWICE);
            return null;
        });
    }

    /** 바닐라: 같은 UUID 가 있으면 IllegalArgumentException. 엔티티와 함께 저장된다. */
    public void addPermanentModifier(AttributeModifier modifier) {
        if (plain()) {
            addModifier(modifier);
            permanentModifiers.add(modifier);
            return;
        }
        var m = org.domi.furnace.compat.nms.NmsAttributes.furnace(modifier);
        write(i -> {
            i.addModifier(m);
            return null;
        }, () -> {
            if (hasModifier(modifier)) throw new IllegalArgumentException(TWICE);
            return null;
        });
    }

    public void removeModifier(AttributeModifier modifier) {
        if (!plain()) {
            detach(modifier.getId());
            return;
        }
        getModifiers(modifier.getOperation()).remove(modifier);
        modifierById.remove(modifier.getId());
        permanentModifiers.remove(modifier);
        setDirty();
    }

    /** 엔티티에 붙은 속성에서 그 UUID 의 수정자를 뗀다. 있었으면 true. */
    private boolean detach(UUID id) {
        String key = org.domi.furnace.compat.nms.NmsAttributes.furnaceId(id);
        return write(i -> i.removeModifier(key), () -> getModifier(id) != null);
    }

    public void removeModifier(UUID id) {
        if (!plain()) {
            detach(id);
            return;
        }
        AttributeModifier m = getModifier(id);
        if (m != null) removeModifier(m);
    }

    /** 바닐라: 저장되는 수정자만 뗀다. 그런 수정자가 있었으면 true. */
    public boolean removePermanentModifier(UUID id) {
        AttributeModifier m = getModifier(id);
        if (m == null || !permanent().contains(m)) return false;
        removeModifier(m);
        return true;
    }

    /** 바닐라: 모든 수정자를 뗀다. */
    public void removeModifiers() {
        if (plain()) {
            for (AttributeModifier m : getModifiers()) removeModifier(m);
            return;
        }
        write(i -> {
            i.clearModifiers();
            return null;
        }, () -> null);
    }

    /** 연산 하나의 수정자. 엔티티에 붙은 속성은 바꿀 수 없는 사본. */
    public Set<AttributeModifier> getModifiers(AttributeModifier.Operation op) {
        if (plain()) return modifiersByOperation.computeIfAbsent(op, o -> new java.util.HashSet<>());
        Set<AttributeModifier> out = new LinkedHashSet<>();
        for (AttributeModifier m : getModifiers()) if (m.getOperation() == op) out.add(m);
        return java.util.Collections.unmodifiableSet(out);
    }

    /** 엔티티와 함께 저장되는 수정자(바닐라 permanentModifiers). */
    private java.util.Collection<AttributeModifier> permanent() {
        if (plain()) return permanentModifiers;
        return read(i -> {
            java.util.List<AttributeModifier> out = new java.util.ArrayList<>();
            for (var m : i.modifiers()) if (i.isPermanent(m.id())) out.add(org.domi.furnace.compat.nms.NmsAttributes.nms(m));
            return out;
        }, h -> {
            throw new UnsupportedNmsCall(WHAT, "saving or copying an attribute works on the thread that owns the entity");
        });
    }

    /** 바닐라: 기본값과 수정자를 모두 그 속성의 것으로 바꾼다(저장 여부도 그대로). */
    public void replaceFrom(AttributeInstance other) {
        double base = other.getBaseValue();
        var all = new java.util.ArrayList<>(other.getModifiers());
        var saved = new java.util.HashSet<>(other.permanent());
        if (plain()) {
            baseValue = base;
            modifierById.clear();
            permanentModifiers.clear();
            modifiersByOperation.clear();
            for (AttributeModifier m : all) {
                modifierById.put(m.getId(), m);
                getModifiers(m.getOperation()).add(m);
            }
            permanentModifiers.addAll(saved);
            setDirty();
            return;
        }
        write(i -> {
            i.setBaseValue(base);
            i.clearModifiers();
            for (AttributeModifier m : all) {
                var one = org.domi.furnace.compat.nms.NmsAttributes.furnace(m);
                if (saved.contains(m)) i.addModifier(one); else i.addTransientModifier(one);
            }
            return null;
        }, () -> null);
    }

    /** 바닐라 저장 모양: Name·Base, 저장되는 수정자가 있으면 Modifiers. */
    public net.minecraft.nbt.CompoundTag save() {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("Name", org.domi.furnace.compat.nms.NmsAttributes.name(attribute));
        tag.putDouble("Base", getBaseValue());
        var mods = permanent();
        if (!mods.isEmpty()) {
            var list = new net.minecraft.nbt.ListTag();
            for (AttributeModifier m : mods) list.add(m.save());
            tag.put("Modifiers", list);
        }
        return tag;
    }

    /** 바닐라 읽기: 기본값을 정하고 적힌 수정자를 저장되는 것으로 얹는다(이미 달린 다른 수정자는 그대로, 못 읽는 수정자는 건너뛴다). */
    public void load(net.minecraft.nbt.CompoundTag tag) {
        double base = tag.getDouble("Base");
        java.util.List<AttributeModifier> mods = new java.util.ArrayList<>();
        if (tag.contains("Modifiers", 9)) {
            var list = tag.getList("Modifiers", 10);
            for (int i = 0; i < list.size(); i++) {
                AttributeModifier m = AttributeModifier.load(list.getCompound(i));
                if (m != null) mods.add(m);
            }
        }
        if (plain()) {
            baseValue = base;
            for (AttributeModifier m : mods) {
                modifierById.put(m.getId(), m);
                getModifiers(m.getOperation()).add(m);
                permanentModifiers.add(m);
            }
            setDirty();
            return;
        }
        write(i -> {
            i.setBaseValue(base);
            for (AttributeModifier m : mods) i.setModifier(org.domi.furnace.compat.nms.NmsAttributes.furnace(m));
            return null;
        }, () -> null);
    }

    // ---------------------------------------------------------------- 주인 스레드 규칙

    private <T> T read(Function<org.domi.furnace.api.entity.attribute.AttributeInstance, T> live, Function<org.domi.furnace.api.entity.attribute.AttributeHandle, T> snapshot) {
        if (sessionInstance != null) return live.apply(sessionInstance);
        if (EntityStates.live(entity)) {   // 몹의 주인 스레드: 지금 값
            T v = EntityStates.read(entity, LivingEntityState.class, s -> s.attribute(furnace).map(live).orElse(null), null, WHAT);
            if (v != null) return v;
        } else if (entity instanceof org.domi.furnace.api.entity.Player
                && (org.domi.furnace.api.Furnace.server().scheduler().isTickThread() || entity instanceof org.domi.furnace.api.entity.Player pl && !pl.isOnline())) {
            // 플레이어의 주인 스레드(또는 월드에 없는 플레이어)면 그 자리에서 읽는다 — 방금 쓴 값이 보인다. 다른 region 의 틱 스레드면 그 읽기는
            // 주인 스레드에서 값을 바꾸지 않고 돌고, 여기서는 최근 값으로 답한다. 틱 스레드가 아니면(squaremap 의 비동기 작업 등) 곧바로 최근 값
            var f = handle().edit(live);
            if (f.isDone() && !f.isCompletedExceptionally()) return f.join();
        }
        return snapshot.apply(handle());
    }

    /**
     * 주인 스레드면 곧바로(값·예외 그대로), 아니면 넘기고 guess 로 답한다. guess 는 넘기기 전에 계산한다 — 부른 순간의 목록으로 답하고,
     * guess 가 예외(같은 id 가 이미 있음)면 바닐라처럼 아무것도 넘기지 않는다. 주인 스레드에서는 guess 도 지금 값을 보므로 op 와 같은 판정이다.
     */
    private <T> T write(Function<org.domi.furnace.api.entity.attribute.AttributeInstance, T> op, Supplier<T> guess) {
        if (sessionInstance != null) return op.apply(sessionInstance);   // 월드 밖: 기록 프록시가 받아 두었다가 넣을 때 재생한다
        if (EntityStates.live(entity)) {
            Object[] out = new Object[1];
            boolean[] had = new boolean[1];
            EntityStates.read(entity, LivingEntityState.class, s -> {
                s.attribute(furnace).ifPresent(i -> {
                    out[0] = op.apply(i);
                    had[0] = true;
                });
                return null;
            }, null, WHAT);
            if (!had[0]) throw new UnsupportedNmsCall(WHAT, "the entity is gone or no longer has " + furnace.key());
            @SuppressWarnings("unchecked") T t = (T) out[0];
            return t;
        }
        T answer = guess.get();
        var f = handle().edit(op);
        if (f.isDone()) {   // 플레이어의 주인 스레드(또는 월드에 없는 플레이어): 그 자리에서 했다
            try {
                return f.join();
            } catch (java.util.concurrent.CompletionException e) {
                if (e.getCause() instanceof RuntimeException re) throw re;
                throw e;
            }
        }
        String who = org.domi.furnace.compat.nms.NmsCaller.pluginName();
        f.whenComplete((v, e) -> {
            if (e == null) return;
            Throwable cause = e instanceof java.util.concurrent.CompletionException && e.getCause() != null ? e.getCause() : e;
            org.domi.furnace.compat.nms.NmsCaller.warnOnceAs(who, WHAT, "compat.nms.effect-failed", WHAT, cause.toString());
        });
        return answer;
    }

    private org.domi.furnace.api.entity.attribute.AttributeHandle handle() {
        return entity.attribute(furnace).orElseThrow(() -> new UnsupportedNmsCall(WHAT, "the entity no longer has " + furnace.key()));
    }
}

package com.destroystokyo.paper.profile;

import java.util.Objects;

/** 프로필 속성 하나(이름·값·서명). */
public class ProfileProperty {

    private final String name;
    private final String value;
    private final String signature;

    public ProfileProperty(String name, String value) { this(name, value, null); }

    public ProfileProperty(String name, String value, String signature) {
        this.name = Objects.requireNonNull(name, "ProfileProperty name can not be null");
        this.value = Objects.requireNonNull(value, "ProfileProperty value can not be null");
        this.signature = signature;
    }

    public String getName() { return name; }

    public String getValue() { return value; }

    public String getSignature() { return signature; }

    public boolean isSigned() { return signature != null; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProfileProperty that = (ProfileProperty) o;
        return Objects.equals(name, that.name) && Objects.equals(value, that.value) && Objects.equals(signature, that.signature);
    }

    @Override
    public int hashCode() { return Objects.hash(name); }
}

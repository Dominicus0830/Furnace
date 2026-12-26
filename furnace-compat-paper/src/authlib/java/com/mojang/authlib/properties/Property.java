package com.mojang.authlib.properties;

/** authlib 4.0.43 Property 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다). */
public class Property {

    private final String name;
    private final String value;
    private final String signature;

    public Property(String name, String value) { this(name, value, null); }

    public Property(String name, String value, String signature) {
        this.name = name;
        this.value = value;
        this.signature = signature;
    }

    public String getName() { return name; }

    public String getValue() { return value; }

    public String getSignature() { return signature; }

    public boolean hasSignature() { return signature != null; }
}

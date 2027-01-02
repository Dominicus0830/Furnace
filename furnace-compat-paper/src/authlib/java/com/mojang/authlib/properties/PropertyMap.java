package com.mojang.authlib.properties;

import com.google.common.collect.ForwardingMultimap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

/** authlib 7.0.61 PropertyMap 의 컴파일·시험용 대역(배포 jar 에 넣지 않는다): 만들 때 베낀, 바꿀 수 없는 Guava 표. */
public class PropertyMap extends ForwardingMultimap<String, Property> {

    public static final PropertyMap EMPTY = new PropertyMap(ImmutableMultimap.of());

    private final Multimap<String, Property> properties;

    public PropertyMap(Multimap<String, Property> properties) { this.properties = ImmutableMultimap.copyOf(properties); }

    @Override
    protected Multimap<String, Property> delegate() { return properties; }
}

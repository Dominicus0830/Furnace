package io.papermc.paper.configuration;

/** Paper 설정 묶음의 바탕 클래스 모양(NMS shim 5e — {@link WorldConfiguration} 의 부분들이 상속한다). */
public abstract class ConfigurationPart {
    public ConfigurationPart() {}

    /** Paper: 설정을 읽은 뒤 한 번 더 손보는 묶음. */
    public abstract static class Post extends ConfigurationPart {
        public Post() {}

        public abstract void postProcess();
    }
}

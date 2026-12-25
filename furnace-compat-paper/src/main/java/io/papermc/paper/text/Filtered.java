// Paper 1.21.3 API 와 같다.
package io.papermc.paper.text;

public interface Filtered<T> {
    static <T> Filtered<T> of(T raw, T filtered) {
        record Instance<T>(T raw, T filtered) implements Filtered<T> {}
        return new Instance<>(raw, filtered);
    }

    T raw();

    T filtered();
}

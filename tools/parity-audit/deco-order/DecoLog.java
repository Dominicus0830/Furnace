// DecoAgent 가 심은 호출을 받아 "차원 [x, z]" 한 줄을 적는다. 바닐라 클래스에 기대지 않게 리플렉션으로 읽는다.
import java.io.PrintStream;

public class DecoLog {
    private static PrintStream out;

    public static synchronized void log(Object worldGenLevel, Object chunk) {
        try {
            if (out == null) out = new PrintStream("deco.txt");
            Object pos = chunk.getClass().getMethod("getPos").invoke(chunk);
            Object level = worldGenLevel.getClass().getMethod("getLevel").invoke(worldGenLevel);
            out.println(level.getClass().getMethod("dimension").invoke(level) + " " + pos);
            out.flush();
        } catch (ReflectiveOperationException | java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

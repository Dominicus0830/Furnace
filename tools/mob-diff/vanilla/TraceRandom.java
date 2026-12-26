import net.minecraft.world.level.levelgen.LegacyRandomSource;

/** 난수를 뽑은 자리를 적는 난수(TR 환경 변수로 켠다). */
public class TraceRandom extends LegacyRandomSource {
    public static boolean on;
    public String tag;

    public TraceRandom(long s) {
        super(s);
    }

    @Override
    public int next(int bits) {
        log();
        return super.next(bits);
    }

    void log() {
        if (!on) return;
        StringBuilder s = new StringBuilder("TR " + tag);
        int n = 0;
        for (StackTraceElement e : new Throwable().getStackTrace()) {
            String c = e.getClassName();
            c = c.substring(c.lastIndexOf('.') + 1);
            if (c.contains("TraceRandom") || c.contains("RandomSource")) continue;
            s.append(' ')
                    .append(c)
                    .append('.')
                    .append(e.getMethodName())
                    .append(':')
                    .append(e.getLineNumber());
            if (++n >= 7) break;
        }
        System.out.println(s);
    }
}

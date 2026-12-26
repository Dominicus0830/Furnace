package net.minecraft;

/**
 * 바닐라 오류 보고(Mojang 이름, Paper 1.20.1 {@code CrashReport} 바이트코드대로 — 항목(category)과 보고서 글).
 * 항목·시스템 보고·보고 종류는 전체 껍데기 형식이라 이 클래스의 얇은 껍데기 시험에서는 {@link #addCategory} 등이 던진다(Paper 의 {@code new SystemReport()} 는
 * 생성자 안이 아니라 처음 쓸 때 만든다 — 비공개 필드라 보이는 차이 없음).
 */
public class CrashReport {

    private final String title;
    private final Throwable exception;
    private java.io.File saveFile;
    private boolean trackingStackTrace = true;   // 바닐라 기본값(몸통 복사가 읽는다)
    private StackTraceElement[] uncategorizedStackTrace = new StackTraceElement[0];
    private final java.util.List<CrashReportCategory> details = new java.util.ArrayList<>();
    private SystemReport systemReport;   // Paper: 생성자에서 만든다 — 얇은 껍데기에서 던지지 않게 처음 쓸 때(systemReport())
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(CrashReport.class);
    private static final java.time.format.DateTimeFormatter DATE_TIME_FORMATTER =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT);

    public CrashReport(String title, Throwable exception) {
        io.papermc.paper.util.StacktraceDeobfuscator.INSTANCE.deobfuscateThrowable(exception);
        this.title = title;
        this.exception = exception;
    }

    private SystemReport systemReport() {
        SystemReport r = systemReport;
        if (r == null) {
            r = new SystemReport();
            r.setDetail("CraftBukkit Information", new org.bukkit.craftbukkit.CraftCrashReport());
            systemReport = r;
        }
        return r;
    }

    @SuppressWarnings("removal")
    public static CrashReport forThrowable(Throwable cause, String title) {
        if (cause instanceof ThreadDeath death) throw death;   // Paper: 스레드 끝내기는 감싸지 않고 다시 던진다
        // 바닐라: ReportedException 을 다시 감싸면 안쪽 보고를 그대로 쓴다
        while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) cause = cause.getCause();
        if (cause instanceof ReportedException r) return r.getReport();
        return new CrashReport(title, cause);
    }

    public String getTitle() { return title; }

    public Throwable getException() { return exception; }

    public String getDetails() {
        StringBuilder sb = new StringBuilder();
        getDetails(sb);
        return sb.toString();
    }

    public void getDetails(StringBuilder sb) {
        if ((uncategorizedStackTrace == null || uncategorizedStackTrace.length <= 0) && !details.isEmpty()) {
            StackTraceElement[] first = details.get(0).getStacktrace();   // ArrayUtils.subarray(…, 0, 1)
            uncategorizedStackTrace = first == null ? null : java.util.Arrays.copyOfRange(first, 0, Math.min(1, first.length));
        }
        if (uncategorizedStackTrace != null && uncategorizedStackTrace.length > 0) {
            sb.append("-- Head --\n");
            sb.append("Thread: ").append(Thread.currentThread().getName()).append("\n");
            sb.append("Stacktrace:\n");
            for (StackTraceElement e : uncategorizedStackTrace) sb.append("\t").append("at ").append(e).append("\n");
            sb.append("\n");
        }
        for (CrashReportCategory c : details) {
            c.getDetails(sb);
            sb.append("\n\n");
        }
        systemReport().appendToCrashReportString(sb);
    }

    public String getExceptionMessage() {
        java.io.StringWriter sw = null;
        java.io.PrintWriter pw = null;
        Throwable t = exception;
        if (t.getMessage() == null) {
            if (t instanceof NullPointerException) t = new NullPointerException(title);
            else if (t instanceof StackOverflowError) t = new StackOverflowError(title);
            else if (t instanceof OutOfMemoryError) t = new OutOfMemoryError(title);
            t.setStackTrace(exception.getStackTrace());
        }
        try {
            sw = new java.io.StringWriter();
            pw = new java.io.PrintWriter(sw);
            t.printStackTrace(pw);
            return sw.toString();
        } finally {
            closeQuietly(sw);
            closeQuietly(pw);
        }
    }

    private static void closeQuietly(java.io.Writer w) {   // commons-io IOUtils.closeQuietly(Writer)
        try { if (w != null) w.close(); } catch (java.io.IOException ignored) { }
    }

    // getFriendlyReport·saveToFile(File)·preload 는 Paper 몸통을 그대로 쓴다(껍데기가 채운다)

    public java.io.File getSaveFile() { return saveFile; }

    public SystemReport getSystemReport() { return systemReport(); }

    public CrashReportCategory addCategory(String name) { return addCategory(name, 1); }

    public CrashReportCategory addCategory(String name, int skip) {
        CrashReportCategory category = new CrashReportCategory(name);
        if (trackingStackTrace) {
            int n = category.fillInStackTrace(skip);
            StackTraceElement[] trace = exception.getStackTrace();
            StackTraceElement a = null;
            StackTraceElement b = null;
            int index = trace.length - n;
            if (index < 0) LOGGER.error("Negative index in crash report handler ({}/{})", trace.length, n);
            if (trace != null && 0 <= index && index < trace.length) {
                a = trace[index];
                if (trace.length + 1 - n < trace.length) b = trace[trace.length + 1 - n];
            }
            trackingStackTrace = category.validateStackTrace(a, b);
            if (trace != null && trace.length >= n && 0 <= index && index < trace.length) {
                uncategorizedStackTrace = new StackTraceElement[index];
                System.arraycopy(trace, 0, uncategorizedStackTrace, 0, uncategorizedStackTrace.length);
            } else {
                trackingStackTrace = false;
            }
        }
        details.add(category);
        return category;
    }
}

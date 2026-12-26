package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;

/** 오류 보고(CrashReport) 손 몸통 — 항목 추가·보고서 글·파일 저장·CraftBukkit 칸이 전체 껍데기 로더에서 돈다({@link CrashReportShimTest}가 부른다). */
public final class CrashReportProbe {
    private CrashReportProbe() {}

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        CrashReport report = new CrashReport("Probe title", new IllegalStateException("probe failure"));
        CrashReportCategory cat = report.addCategory("Probe category");
        cat.setDetail("Key", "value");
        // getFriendlyReport()·saveToFile(File) 는 Paper 몸통(전체 껍데기)에만 있어 반사로 부른다
        String text = (String) ShimBlockComponentsProbe.call(report, "getFriendlyReport");
        need(out, text, "Description: Probe title");
        need(out, text, "java.lang.IllegalStateException: probe failure");
        need(out, text, "-- Probe category --");
        need(out, text, "Key: value");
        need(out, text, "-- System Details --");
        need(out, text, "CraftBukkit Information");
        need(out, report.getDetails(), "-- Head --");
        if (report.getSystemReport() == null) out.add("getSystemReport null");
        Path dir = Files.createTempDirectory("crash-probe");
        Path file = dir.resolve("sub").resolve("crash.txt");
        if (!(Boolean) ShimBlockComponentsProbe.call(report, "saveToFile", file.toFile())) out.add("saveToFile false");
        if (!file.toFile().equals(report.getSaveFile())) out.add("getSaveFile " + report.getSaveFile());
        if ((Boolean) ShimBlockComponentsProbe.call(report, "saveToFile", dir.resolve("again.txt").toFile())) out.add("second save should be refused");
        if (!Files.readString(file).contains("Description: Probe title")) out.add("file content");
        // 메시지 없는 NPE 는 제목을 메시지로 삼는다
        String npe = new CrashReport("npe title", new NullPointerException()).getExceptionMessage();
        need(out, npe, "java.lang.NullPointerException: npe title");
        return out;
    }

    private static void need(List<String> out, String text, String part) {
        if (!text.contains(part)) out.add("missing <" + part + "> in <" + text.substring(0, Math.min(text.length(), 400)) + ">");
    }
}

package net.minecraft;

import java.util.concurrent.Callable;

/** 오류 보고 값을 늦게 만드는 함수(Mojang 이름). */
public interface CrashReportDetail<V> extends Callable<V> {}

package org.spigotmc;

/** 글 길이 자르기(Paper 와 같은 이름). */
public class ValidateUtils {

    public static String limit(String str, int limit) { return str.length() > limit ? str.substring(0, limit) : str; }
}

package io.papermc.paper.scoreboard.numbers;

/** 숫자를 숨긴다(Paper API). */
record BlankFormatImpl() implements NumberFormat {
    public static final BlankFormatImpl INSTANCE = new BlankFormatImpl();
}

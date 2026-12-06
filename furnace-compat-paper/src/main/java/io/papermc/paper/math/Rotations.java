package io.papermc.paper.math;

/** 도 단위 회전 세 값(Paper 1.21.1 — 갑옷 거치대 자세). */
public interface Rotations {

    Rotations ZERO = ofDegrees(0, 0, 0);

    static Rotations ofDegrees(double x, double y, double z) { return new RotationsImpl(x, y, z); }

    double x();

    double y();

    double z();

    Rotations withX(double x);

    Rotations withY(double y);

    Rotations withZ(double z);

    Rotations add(double x, double y, double z);

    default Rotations subtract(double x, double y, double z) { return add(-x, -y, -z); }
}

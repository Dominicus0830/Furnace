package io.papermc.paper.math;

/** {@link Rotations} 구현(Paper RotationsImpl 과 같은 레코드). */
record RotationsImpl(double x, double y, double z) implements Rotations {

    @Override
    public RotationsImpl withX(double x) { return new RotationsImpl(x, y, z); }

    @Override
    public RotationsImpl withY(double y) { return new RotationsImpl(x, y, z); }

    @Override
    public RotationsImpl withZ(double z) { return new RotationsImpl(x, y, z); }

    @Override
    public RotationsImpl add(double x, double y, double z) { return new RotationsImpl(this.x + x, this.y + y, this.z + z); }
}

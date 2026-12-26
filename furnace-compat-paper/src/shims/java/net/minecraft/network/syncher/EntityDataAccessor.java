package net.minecraft.network.syncher;

/** 메타데이터 칸 하나의 열쇠: 번호와 값 종류(Mojang 이름 shim). 같음은 번호만 본다. */
class EntityDataAccessor {

    private final int id;
    private final EntityDataSerializer<T> serializer;

    public EntityDataAccessor(int id, EntityDataSerializer<T> serializer) {
        this.id = id;
        this.serializer = serializer;
    }

    public int getId() { return id; }

    public EntityDataSerializer<T> getSerializer() { return serializer; }

    @Override
    public boolean equals(Object o) { return this == o || o != null && getClass() == o.getClass() && id == ((EntityDataAccessor<?>) o).id; }

    @Override
    public int hashCode() { return id; }

    @Override
    public String toString() { return "<entity data: " + id + ">"; }
}

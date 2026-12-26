package net.minecraft.core.particles;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.FriendlyByteBuf;
import org.joml.Vector3f;

/** 먼지 입자 둘의 공통 몸(Mojang 이름 shim): 색(0~1 실수 셋)과 크기(0.01~4). 바닐라처럼 색 벡터를 복사하지 않고 그대로 든다. */
public abstract class DustParticleOptionsBase implements ParticleOptions {

    public static final float MIN_SCALE = 0.01F;
    public static final float MAX_SCALE = 4.0F;

    protected final Vector3f color;
    protected final float scale;

    public DustParticleOptionsBase(Vector3f color, float scale) {
        this.color = color;
        this.scale = net.minecraft.util.Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    public static Vector3f readVector3f(StringReader reader) throws CommandSyntaxException {
        reader.expect(' ');
        float x = reader.readFloat();
        reader.expect(' ');
        float y = reader.readFloat();
        reader.expect(' ');
        float z = reader.readFloat();
        return new Vector3f(x, y, z);
    }

    public static Vector3f readVector3f(FriendlyByteBuf buf) { return new Vector3f(buf.readFloat(), buf.readFloat(), buf.readFloat()); }

    /** 정수 색(0xRRGGBB)을 바닐라 Vec3.fromRGB24(…).toVector3f() 처럼 실수 셋으로. */
    static Vector3f rgb(int rgb) {
        return new Vector3f((float) ((rgb >> 16 & 255) / 255.0), (float) ((rgb >> 8 & 255) / 255.0), (float) ((rgb & 255) / 255.0));
    }

    @Override
    public void writeToNetwork(FriendlyByteBuf buf) {
        buf.writeFloat(color.x());
        buf.writeFloat(color.y());
        buf.writeFloat(color.z());
        buf.writeFloat(scale);
    }

    @Override
    public String writeToString() {
        return String.format(java.util.Locale.ROOT, "%s %.2f %.2f %.2f %.2f", net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), color.x(), color.y(), color.z(), scale);
    }

    public Vector3f getColor() { return color; }

    public float getScale() { return scale; }
}

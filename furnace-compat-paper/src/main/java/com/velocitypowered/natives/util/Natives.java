package com.velocitypowered.natives.util;

import com.velocitypowered.natives.compression.JavaVelocityCompressor;
import com.velocitypowered.natives.compression.VelocityCompressorFactory;
import com.velocitypowered.natives.encryption.JavaVelocityCipher;
import com.velocitypowered.natives.encryption.VelocityCipherFactory;

/** 이 서버가 쓰는 압축·암호 구현. */
public class Natives {

    public static final NativeCodeLoader<VelocityCompressorFactory> compress = new NativeCodeLoader<>("Java", JavaVelocityCompressor.FACTORY);
    public static final NativeCodeLoader<VelocityCipherFactory> cipher = new NativeCodeLoader<>("Java", JavaVelocityCipher.FACTORY);

    private Natives() {}
}

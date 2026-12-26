package org.domi.furnace.compat.nms;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ServicesKeyInfo;
import com.mojang.authlib.yggdrasil.ServicesKeySet;
import com.mojang.authlib.yggdrasil.ServicesKeyType;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import org.domi.furnace.compat.CompatInternals;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 바닐라 {@code Services.servicesKeySet}: 서버가 서비스 서버(/publickeys)에서 받은 Mojang 공개키(authlib YggdrasilServicesKeyInfo 와 같은 규칙 —
 * RSA 4096, SHA1withRSA). authlib 의 lazy 키 묶음처럼 부를 때마다 서버가 지금 가진 키를 본다(아직 못 받았으면 빈 목록).
 */
public final class NmsServicesKeySet implements ServicesKeySet {

    private static final Logger LOGGER = LoggerFactory.getLogger(NmsServicesKeySet.class);

    public static final NmsServicesKeySet INSTANCE = new NmsServicesKeySet();

    private NmsServicesKeySet() {}

    @Override
    public Collection<ServicesKeyInfo> keys(ServicesKeyType type) {
        return CompatInternals.get().servicesPublicKeys(type == ServicesKeyType.PROFILE_KEY).stream().<ServicesKeyInfo>map(KeyInfo::new).toList();
    }

    /** authlib YggdrasilServicesKeyInfo. */
    private record KeyInfo(PublicKey publicKey) implements ServicesKeyInfo {
        @Override
        public int keyBitCount() { return 4096; }

        @Override
        public Signature signature() {
            try {
                Signature s = Signature.getInstance("SHA1withRSA");
                s.initVerify(publicKey);
                return s;
            } catch (GeneralSecurityException e) {
                throw new AssertionError("Failed to create signature", e);
            }
        }

        @Override
        public boolean validateProperty(Property property) {
            Signature s = signature();
            byte[] sig;
            try {
                sig = Base64.getDecoder().decode(property.getSignature());
            } catch (IllegalArgumentException e) {
                LOGGER.error("Malformed signature encoding on property {}", property, e);
                return false;
            }
            try {
                s.update(property.getValue().getBytes());
                return s.verify(sig);
            } catch (java.security.SignatureException e) {
                LOGGER.error("Failed to verify signature on property {}", property, e);
                return false;
            }
        }
    }

    /** 시험용: 키 목록이 비었는지(서버가 아직 못 받았으면 참). */
    static boolean empty(ServicesKeyType type) { return CompatInternals.get().servicesPublicKeys(type == ServicesKeyType.PROFILE_KEY).isEmpty(); }

    static List<PublicKey> raw(ServicesKeyType type) { return CompatInternals.get().servicesPublicKeys(type == ServicesKeyType.PROFILE_KEY); }
}

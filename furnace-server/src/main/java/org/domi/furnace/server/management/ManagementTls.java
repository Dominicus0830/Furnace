// 관리 서버의 TLS 문맥(바닐라 JsonRpcSslContextProvider). PKCS12 키 저장소에서 읽는다.
package org.domi.furnace.server.management;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.TrustManagerFactory;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.jsonrpc.security.JsonRpcSslContextProvider")
final class ManagementTls {

    private static final Logger log = LoggerFactory.getLogger(ManagementTls.class);
    private static final String PASSWORD_ENV = "MINECRAFT_MANAGEMENT_TLS_KEYSTORE_PASSWORD";
    private static final String PASSWORD_PROPERTY = "management.tls.keystore.password";

    private ManagementTls() {}

    static SslContext create(String keystore, String keystorePassword) throws Exception {
        if (keystore.isEmpty()) throw new IllegalArgumentException("TLS is enabled but keystore is not configured");
        File file = new File(keystore);
        if (!file.isFile()) throw new IllegalArgumentException("Supplied keystore is not a file or does not exist: '" + keystore + "'");
        char[] password = password(keystorePassword).toCharArray();
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(file)) {
            store.load(in, password);
        }
        KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, password);
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        return SslContextBuilder.forServer(keys).trustManager(trust).build();
    }

    /** 환경 변수, 시스템 속성, server.properties 순으로 본다. */
    private static String password(String fromProperties) {
        String env = System.getenv().get(PASSWORD_ENV);
        if (env != null) return env;
        String property = System.getProperty(PASSWORD_PROPERTY);
        return property != null ? property : fromProperties;
    }

    static void printInstructions() {
        log.info("To use TLS for the management server, please follow these steps:");
        log.info("1. Set the server property 'management-server-tls-enabled' to 'true' to enable TLS");
        log.info("2. Create a keystore file of type PKCS12 containing your server certificate and private key");
        log.info("3. Set the server property 'management-server-tls-keystore' to the path of your keystore file");
        log.info("4. Set the keystore password via the environment variable '" + PASSWORD_ENV + "', or system property '"
                + PASSWORD_PROPERTY + "', or server property 'management-server-tls-keystore-password'");
        log.info("5. Restart the server to apply the changes.");
    }
}

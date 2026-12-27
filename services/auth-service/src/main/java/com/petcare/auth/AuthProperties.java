package com.petcare.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param signingKeyLocation PKCS#8 PEM with the RSA key that signs tokens, shared by all replicas
 * @param allowEphemeralSigningKey generate a throwaway key when none is configured; only valid for
 *     a single replica, and every restart invalidates issued tokens
 * @param bootstrapAdmin account created on first start
 */
@ConfigurationProperties("petcare.auth")
public record AuthProperties(
    Resource signingKeyLocation, boolean allowEphemeralSigningKey, BootstrapAdmin bootstrapAdmin) {

  public record BootstrapAdmin(String username, String password) {}
}

package com.petcare.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

@Configuration(proxyBeanMethods = false)
class SigningKeyConfig {

  private static final Logger log = LoggerFactory.getLogger(SigningKeyConfig.class);

  @Bean
  JWKSource<SecurityContext> jwkSource(AuthProperties properties)
      throws IOException, GeneralSecurityException, JOSEException {
    RSAPrivateCrtKey privateKey = privateKey(properties);
    var publicKeySpec =
        new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent());
    var publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(publicKeySpec);
    // Deriving the key id from the key gives every replica the same id.
    var jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).keyIDFromThumbprint().build();
    return new ImmutableJWKSet<>(new JWKSet(jwk));
  }

  private static RSAPrivateCrtKey privateKey(AuthProperties properties)
      throws IOException, GeneralSecurityException {
    Resource location = properties.signingKeyLocation();
    if (location != null) {
      try (var pem = location.getInputStream()) {
        return (RSAPrivateCrtKey) RsaKeyConverters.pkcs8().convert(pem);
      }
    }
    if (!properties.allowEphemeralSigningKey()) {
      throw new IllegalStateException("petcare.auth.signing-key-location must be set");
    }
    log.warn("Using a generated signing key: issued tokens stop working when this process exits");
    var generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    return (RSAPrivateCrtKey) generator.generateKeyPair().getPrivate();
  }
}

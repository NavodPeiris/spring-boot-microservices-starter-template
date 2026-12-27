package com.petcare.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.Assert;

/** Credentials that admin-service uses to read the protected actuator endpoints. */
@ConfigurationProperties("petcare.actuator")
public record ActuatorSecurityProperties(
    @DefaultValue("actuator") String username, String password) {

  public ActuatorSecurityProperties {
    Assert.hasText(password, "petcare.actuator.password must be set");
  }
}

package com.petcare.auth;

import javax.sql.DataSource;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.provisioning.UserDetailsManager;

@Configuration(proxyBeanMethods = false)
class UserConfig {

  @Bean
  UserDetailsManager userDetailsManager(DataSource dataSource) {
    return new JdbcUserDetailsManager(dataSource);
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  ApplicationRunner bootstrapAdmin(
      UserDetailsManager users, PasswordEncoder encoder, AuthProperties properties) {
    return args -> {
      var admin = properties.bootstrapAdmin();
      if (users.userExists(admin.username())) {
        return;
      }
      try {
        users.createUser(
            User.withUsername(admin.username())
                .password(encoder.encode(admin.password()))
                .roles("USER", "ADMIN")
                .build());
      } catch (DuplicateKeyException e) {
        // Another replica starting at the same time created it first.
      }
    };
  }
}

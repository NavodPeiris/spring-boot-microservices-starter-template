package com.petcare.admin;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/** Form login for people using the UI, HTTP Basic for services registering themselves. */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  @Bean
  SecurityFilterChain adminUiSecurityFilterChain(HttpSecurity http) throws Exception {
    var successHandler = new SavedRequestAwareAuthenticationSuccessHandler();
    successHandler.setTargetUrlParameter("redirectTo");
    successHandler.setDefaultTargetUrl("/");

    var paths = PathPatternRequestMatcher.withDefaults();
    return http.authorizeHttpRequests(requests ->
            requests
                .requestMatchers("/assets/**", "/login")
                .permitAll()
                .anyRequest()
                .hasRole("ADMIN"))
        .formLogin(form -> form.loginPage("/login").successHandler(successHandler))
        .logout(logout -> logout.logoutUrl("/logout"))
        .httpBasic(Customizer.withDefaults())
        .csrf(csrf ->
            // The UI is a single-page app that reads the token from a cookie.
            csrf.spa()
                // Self-registration is authenticated with HTTP Basic, without a session.
                .ignoringRequestMatchers(
                    paths.matcher(HttpMethod.POST, "/instances"),
                    paths.matcher(HttpMethod.DELETE, "/instances/*")))
        .build();
  }
}

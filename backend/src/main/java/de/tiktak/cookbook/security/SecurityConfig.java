package de.tiktak.cookbook.security;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
        "/login", "/css/**", "/js/**", "/webjars/**", "/favicon.ico", "/error",
        "/actuator/health", "/actuator/health/**", "/app/**"
    };

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, CredentialsProperties properties, MessageSource messages,
                                    JsonMapper jsonMapper) {
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new ApiKeyFilter(properties.apiKey()), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> requests.anyRequest().hasAuthority(ApiKeyFilter.API_ROLE))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        new ProblemAuthenticationEntryPoint(messages, jsonMapper)));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(HttpSecurity http) {
        http.authorizeHttpRequests(requests -> requests
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", false).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll());
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(CredentialsProperties properties) {
        CredentialsProperties.Web web = properties.web();
        if (web == null || isBlank(web.user()) || isBlank(web.passwordHash())) {
            throw new IllegalStateException(
                    "Set COOKBOOK_WEB_USER and COOKBOOK_WEB_PASSWORD_HASH (e.g. {bcrypt}$2a$...) to start the web interface");
        }
        return new InMemoryUserDetailsManager(
                User.withUsername(web.user()).password(web.passwordHash()).roles("USER").build());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

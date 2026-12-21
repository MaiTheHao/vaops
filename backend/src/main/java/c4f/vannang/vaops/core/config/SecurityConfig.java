package c4f.vannang.vaops.core.config;

import c4f.vannang.vaops.core.env.CorsProperties;
import c4f.vannang.vaops.core.web.advice.SecurityErrorWriter;
import c4f.vannang.vaops.core.web.filter.AuthenticationFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  private final AuthenticationFilter authenticationFilter;
  private final CorsProperties corsProperties;
  private final SecurityErrorWriter securityErrorWriter;

  public SecurityConfig(
      AuthenticationFilter authenticationFilter,
      CorsProperties corsProperties,
      SecurityErrorWriter securityErrorWriter) {
    this.authenticationFilter = authenticationFilter;
    this.corsProperties = corsProperties;
    this.securityErrorWriter = securityErrorWriter;
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .csrf(csrf -> csrf.disable())
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .formLogin(formLogin -> formLogin.disable())
        .logout(logout -> logout.disable())
        .httpBasic(httpBasic -> httpBasic.disable())
        .exceptionHandling(ex -> ex
            .authenticationEntryPoint((req, res, e) -> securityErrorWriter.write(req, res, e))
            .accessDeniedHandler((req, res, e) -> securityErrorWriter.write(req, res, e)))
        .authorizeHttpRequests(auth -> auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            .requestMatchers(
                "/hello",
                "/api/v1/hello",
                "/api-uidocs",
                "/api-docs",
                "/api-docs/**",
                "/swagger-ui/**",
                "/swagger-ui.html",
                "/actuator/health",
                "/actuator/health/**")
            .permitAll()
            .requestMatchers("/error")
            .permitAll()
            .requestMatchers("/api/v1/iam/auth/login")
            .permitAll()
            .requestMatchers("/api/v1/iam/auth/register")
            .permitAll()
            .requestMatchers("/api/v1/iam/auth/refresh")
            .permitAll()
            .requestMatchers("/api/v1/iam/auth/logout")
            .permitAll()
            .requestMatchers("/public/**")
            .permitAll()
            .anyRequest()
            .authenticated())
        .addFilterBefore(authenticationFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(corsProperties.getAllowedOrigins());
    configuration.setAllowedMethods(corsProperties.getAllowedMethods());
    configuration.setAllowedHeaders(corsProperties.getAllowedHeaders());
    configuration.setAllowCredentials(corsProperties.getAllowCredentials());
    
    if (corsProperties.getExposedHeaders() != null && !corsProperties.getExposedHeaders().isEmpty()) {
        configuration.setExposedHeaders(corsProperties.getExposedHeaders());
    }
    if (corsProperties.getMaxAge() != null) {
        configuration.setMaxAge(corsProperties.getMaxAge());
    }

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}

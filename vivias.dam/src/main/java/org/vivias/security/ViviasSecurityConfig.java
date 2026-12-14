package org.vivias.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configurarea Spring Security cu autentificare HTTP Basic si autorizare pe roluri
 * conform regulilor GDPR si de separare a atributiilor din APOO:
 * - ADMIN: acces complet (inclusiv aprobari si stergeri);
 * - CONTABIL: prognoza, plati, furnizori, facturi, vizualizare casierie;
 * - VANZATOR: operatiuni de casierie (fara acces la Plati/GDPR, Prognoza sau aprobari admin).
 */
@Configuration
@EnableWebSecurity
public class ViviasSecurityConfig {

	@Bean
	public BCryptPasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		return http
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(HttpMethod.POST, "/rest/service/casierie/registre/*/aproba-regularizare")
						.hasAuthority("ADMIN")
						.requestMatchers(HttpMethod.DELETE, "/rest/data/**", "/data/**")
						.hasAuthority("ADMIN")
						.requestMatchers("/rest/service/casierie/**", "/rest/data/registre/**", "/data/registre/**")
						.hasAnyAuthority("ADMIN", "VANZATOR", "CONTABIL")
						.requestMatchers(
								"/rest/service/prognoza/**",
								"/data/prognoze/**",
								"/data/plati/**",
								"/data/furnizori/**",
								"/data/facturi/**",
								"/data",
								"/data/**")
						.hasAnyAuthority("ADMIN", "CONTABIL")
						.anyRequest().authenticated())
				.httpBasic(Customizer.withDefaults())
				.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.csrf(csrf -> csrf.disable())
				.build();
	}
}

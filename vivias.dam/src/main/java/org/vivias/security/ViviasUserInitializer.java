package org.vivias.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Populeaza idempotent cele 3 roluri din APOO (ADMIN, CONTABIL, VANZATOR)
 * la pornirea aplicatiei.
 */
@Component
public class ViviasUserInitializer implements ApplicationRunner {

	private final IViviasUserRepository userRepository;
	private final BCryptPasswordEncoder passwordEncoder;

	public ViviasUserInitializer(IViviasUserRepository userRepository, BCryptPasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		seedIfMissing("admin", "admin123", "ADMIN");
		seedIfMissing("contabil", "contabil123", "CONTABIL");
		seedIfMissing("vanzator", "vanzator123", "VANZATOR");
	}

	private void seedIfMissing(String username, String rawPassword, String role) {
		if (!userRepository.existsByUsername(username)) {
			userRepository.save(new ViviasUser(username, passwordEncoder.encode(rawPassword), role));
		}
	}
}

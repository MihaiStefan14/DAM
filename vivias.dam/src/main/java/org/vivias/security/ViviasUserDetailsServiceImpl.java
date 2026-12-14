package org.vivias.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class ViviasUserDetailsServiceImpl implements UserDetailsService {

	private final IViviasUserRepository userRepository;

	public ViviasUserDetailsServiceImpl(IViviasUserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		ViviasUser user = userRepository.findByUsername(username);
		if (user == null) {
			throw new UsernameNotFoundException("Utilizator inexistent: " + username);
		}
		return user;
	}
}

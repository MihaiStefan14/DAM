package org.vivias.security;

import org.springframework.data.jpa.repository.JpaRepository;

// Fara @RepositoryRestResource: tabela de utilizatori nu se expune prin Spring Data REST
public interface IViviasUserRepository extends JpaRepository<ViviasUser, Long> {

	ViviasUser findByUsername(String username);

	boolean existsByUsername(String username);
}

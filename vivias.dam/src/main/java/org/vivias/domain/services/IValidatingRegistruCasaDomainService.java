package org.vivias.domain.services;

import java.util.Set;

import org.vivias.domain.casierie.RegistruCasa;

// Contractul serviciului de validare JSR-380 si reguli de agregat pentru RegistruCasa.
public interface IValidatingRegistruCasaDomainService {
	Set<String> validate(RegistruCasa registru);

	void validateWithException(RegistruCasa registru) throws Exception;

	boolean validateRegistruCasaAggregate(RegistruCasa registru);
}

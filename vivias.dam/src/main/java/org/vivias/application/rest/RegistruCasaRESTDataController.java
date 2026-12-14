package org.vivias.application.rest;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.vivias.application.rest.dto.CasierieDTOs;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.services.ICalculatingRegistruCasaDomainService;
import org.vivias.domain.services.IRegistruCasaEntityFactory;
import org.vivias.domain.services.IValidatingRegistruCasaDomainService;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IRegistruCasaRepository;

// Serviciu REST-Resource CRUD pentru RegistruCasa (/rest/data/registre), cu recalculare sold scriptic si validare.
@RestController
@RequestMapping("/rest/data/registre")
@Transactional
public class RegistruCasaRESTDataController {

	private final IRegistruCasaRepository registruRepository;
	private final IRegistruCasaEntityFactory entityFactory;
	private final ICalculatingRegistruCasaDomainService calculatingService;
	private final IValidatingRegistruCasaDomainService validatingService;

	public RegistruCasaRESTDataController(
			IRegistruCasaRepository registruRepository,
			@Qualifier("RegistruCasaEntityFactoryBase") IRegistruCasaEntityFactory entityFactory,
			ICalculatingRegistruCasaDomainService calculatingService,
			IValidatingRegistruCasaDomainService validatingService) {
		this.registruRepository = registruRepository;
		this.entityFactory = entityFactory;
		this.calculatingService = calculatingService;
		this.validatingService = validatingService;
	}

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<RegistruCasa> getAll() {
		return registruRepository.findAll().stream()
				.map(this::populeazaCampuriCalculate)
				.toList();
	}

	@GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public RegistruCasa getById(@PathVariable("id") Long id) {
		RegistruCasa registru = registruRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Registrul de casa " + id + " nu exista!"));
		return populeazaCampuriCalculate(registru);
	}

	@GetMapping(value = "/data/{data}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public RegistruCasa getByData(@PathVariable("data") LocalDate data) {
		RegistruCasa registru = registruRepository.findByData(data);
		if (registru == null) {
			throw new NoSuchElementException("Nu exista registru de casa pentru data " + data + "!");
		}
		return populeazaCampuriCalculate(registru);
	}

	@GetMapping(value = "/stare/{stare}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<RegistruCasa> getByStare(@PathVariable("stare") StareRegistru stare) {
		return registruRepository.findByStare(stare).stream()
				.map(this::populeazaCampuriCalculate)
				.toList();
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public RegistruCasa create(@RequestBody CasierieDTOs.CreateRegistru dto) {
		if (dto.data() == null || dto.soldDeschidere() == null) {
			throw new IllegalArgumentException("Data si soldul de deschidere sunt obligatorii.");
		}
		if (registruRepository.findByData(dto.data()) != null) {
			throw new IllegalStateException("Exista deja un registru de casa pentru " + dto.data() + ".");
		}
		Moneda moneda = dto.moneda() != null ? dto.moneda() : Moneda.RON;
		RegistruCasa registru = entityFactory.buildRegistruCasa(dto.data(), new Suma(dto.soldDeschidere(), moneda));
		valideaza(registru);
		return populeazaCampuriCalculate(registruRepository.save(registru));
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public RegistruCasa updateSoldDeschidere(@PathVariable("id") Long id, @RequestBody CasierieDTOs.UpdateRegistru dto) {
		RegistruCasa registru = registruRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Registrul de casa " + id + " nu exista!"));
		if (registru.getStare() != StareRegistru.DESCHIS) {
			throw new IllegalStateException(
					"Soldul de deschidere se poate modifica doar cand registrul este DESCHIS.");
		}
		if (dto.soldDeschidere() == null) {
			throw new IllegalArgumentException("Soldul de deschidere este obligatoriu.");
		}
		Moneda moneda = dto.moneda() != null ? dto.moneda()
				: (registru.getSoldDeschidere() != null ? registru.getSoldDeschidere().getMoneda() : Moneda.RON);
		registru.setSoldDeschidere(new Suma(dto.soldDeschidere(), moneda));
		valideaza(registru);
		return populeazaCampuriCalculate(registruRepository.save(registru));
	}

	@DeleteMapping(value = "/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable("id") Long id) {
		if (!registruRepository.existsById(id)) {
			throw new NoSuchElementException("Registrul de casa " + id + " nu exista!");
		}
		registruRepository.deleteById(id);
	}

	private RegistruCasa populeazaCampuriCalculate(RegistruCasa registru) {
		calculatingService.calculeazaSoldScriptic(registru);
		calculatingService.calculeazaDiferenta(registru);
		return registru;
	}

	private void valideaza(RegistruCasa registru) {
		try {
			validatingService.validateWithException(registru);
		} catch (RuntimeException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new RuntimeException(ex.getMessage(), ex);
		}
	}
}

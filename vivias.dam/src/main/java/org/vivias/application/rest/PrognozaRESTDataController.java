package org.vivias.application.rest;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.infrastructure.IPrognozaRepository;

@RestController
@RequestMapping("/rest/data/prognoze")
@Transactional
public class PrognozaRESTDataController {

	private final IPrognozaRepository prognozaRepository;

	public PrognozaRESTDataController(IPrognozaRepository prognozaRepository) {
		this.prognozaRepository = prognozaRepository;
	}

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<Prognoza> getAll() {
		return prognozaRepository.findAll();
	}

	@GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public Prognoza getById(@PathVariable("id") Long id) {
		return prognozaRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Prognoza " + id + " nu exista!"));
	}

	@GetMapping(value = "/stare/{stare}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<Prognoza> getByStare(@PathVariable("stare") StarePrognoza stare) {
		return prognozaRepository.findByStare(stare);
	}

	@DeleteMapping(value = "/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable("id") Long id) {
		if (!prognozaRepository.existsById(id)) {
			throw new NoSuchElementException("Prognoza " + id + " nu exista!");
		}
		prognozaRepository.deleteById(id);
	}
}

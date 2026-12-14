package org.vivias.application.rest;

import java.util.List;
import java.util.NoSuchElementException;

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
import org.vivias.application.rest.dto.AnularePlataRequestDTO;
import org.vivias.application.rest.dto.AprobarePlataRequestDTO;
import org.vivias.application.rest.dto.FacturaRequestDTO;
import org.vivias.application.rest.dto.FurnizorRequestDTO;
import org.vivias.application.rest.dto.PlataRequestDTO;
import org.vivias.application.rest.dto.SchimbaIbanRequestDTO;
import org.vivias.domain.plati.CIF;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.Furnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IFurnizorRepository;
import org.vivias.infrastructure.IPlataRepository;

@RestController
@RequestMapping("/rest/data")
@Transactional
public class PlatiRESTDataController {

	private final IFurnizorRepository furnizorRepository;
	private final IFacturaFurnizorRepository facturaRepository;
	private final IPlataRepository plataRepository;

	public PlatiRESTDataController(
			IFurnizorRepository furnizorRepository,
			IFacturaFurnizorRepository facturaRepository,
			IPlataRepository plataRepository) {
		this.furnizorRepository = furnizorRepository;
		this.facturaRepository = facturaRepository;
		this.plataRepository = plataRepository;
	}

	/* Furnizori */

	@GetMapping(value = "/furnizori", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<Furnizor> getFurnizori() {
		return furnizorRepository.findAll();
	}

	@GetMapping(value = "/furnizori/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public Furnizor getFurnizor(@PathVariable("id") Long id) {
		return furnizorRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Furnizorul " + id + " nu exista!"));
	}

	@PostMapping(value = "/furnizori", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public Furnizor createFurnizor(@RequestBody FurnizorRequestDTO dto) {
		Furnizor furnizor = new Furnizor(new CIF(dto.cif()), dto.denumire(), new IBAN(dto.iban()),
				dto.termenPlataZile());
		return furnizorRepository.save(furnizor);
	}

	@PutMapping(value = "/furnizori/{id}/iban", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Furnizor updateFurnizorIban(@PathVariable("id") Long id, @RequestBody SchimbaIbanRequestDTO dto) {
		Furnizor furnizor = getFurnizor(id);
		furnizor.schimbaIban(new IBAN(dto.iban()));
		return furnizorRepository.save(furnizor);
	}

	@DeleteMapping(value = "/furnizori/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteFurnizor(@PathVariable("id") Long id) {
		if (!furnizorRepository.existsById(id)) {
			throw new NoSuchElementException("Furnizorul " + id + " nu exista!");
		}
		furnizorRepository.deleteById(id);
	}

	/* Facturi */

	@GetMapping(value = "/facturi", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<FacturaFurnizor> getFacturi() {
		return facturaRepository.findAll();
	}

	@GetMapping(value = "/facturi/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public FacturaFurnizor getFactura(@PathVariable("id") Long id) {
		return facturaRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Factura " + id + " nu exista!"));
	}

	@PostMapping(value = "/facturi", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public FacturaFurnizor createFactura(@RequestBody FacturaRequestDTO dto) {
		Moneda moneda = dto.moneda() != null ? dto.moneda() : Moneda.RON;
		FacturaFurnizor factura = new FacturaFurnizor(dto.idFurnizor(), dto.numar(), dto.dataEmitere(),
				dto.scadenta(), new Suma(dto.suma(), moneda));
		return facturaRepository.save(factura);
	}

	@DeleteMapping(value = "/facturi/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteFactura(@PathVariable("id") Long id) {
		if (!facturaRepository.existsById(id)) {
			throw new NoSuchElementException("Factura " + id + " nu exista!");
		}
		facturaRepository.deleteById(id);
	}

	/* Plati */

	@GetMapping(value = "/plati", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public List<Plata> getPlati() {
		return plataRepository.findAll();
	}

	@GetMapping(value = "/plati/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Transactional(readOnly = true)
	public Plata getPlata(@PathVariable("id") Long id) {
		return plataRepository.findById(id)
				.orElseThrow(() -> new NoSuchElementException("Plata " + id + " nu exista!"));
	}

	@PostMapping(value = "/plati", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public Plata propunePlata(@RequestBody PlataRequestDTO dto) {
		Moneda moneda = dto.moneda() != null ? dto.moneda() : Moneda.RON;
		Plata plata = Plata.propune(dto.idFactura(), dto.beneficiar(), new IBAN(dto.iban()),
				new Suma(dto.suma(), moneda), dto.dataPlatii(), null, null);
		return plataRepository.save(plata);
	}

	@PostMapping(value = "/plati/{id}/aproba", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Plata aprobaPlata(@PathVariable("id") Long id, @RequestBody AprobarePlataRequestDTO dto) {
		Plata plata = getPlata(id);
		plata.aproba(dto.idAdministrator());
		return plataRepository.save(plata);
	}

	@PostMapping(value = "/plati/{id}/anuleaza", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Plata anuleazaPlata(@PathVariable("id") Long id, @RequestBody AnularePlataRequestDTO dto) {
		Plata plata = getPlata(id);
		plata.anuleaza(dto.motiv());
		return plataRepository.save(plata);
	}

	@DeleteMapping(value = "/plati/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deletePlata(@PathVariable("id") Long id) {
		if (!plataRepository.existsById(id)) {
			throw new NoSuchElementException("Plata " + id + " nu exista!");
		}
		plataRepository.deleteById(id);
	}
}

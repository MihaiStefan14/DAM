package org.vivias.application.rest;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.services.IScadentarDomainService;
import org.vivias.domain.shared.Perioada;

@RestController
@RequestMapping("/rest/service/plati")
public class PlatiServiceRESTController {

	private final IScadentarDomainService scadentarService;

	public PlatiServiceRESTController(IScadentarDomainService scadentarService) {
		this.scadentarService = scadentarService;
	}

	@GetMapping(value = "/scadentar", produces = MediaType.APPLICATION_JSON_VALUE)
	public List<Scadenta> getScadentar(
			@RequestParam("inceput") LocalDate inceput,
			@RequestParam("sfarsit") LocalDate sfarsit) {
		return scadentarService.listaScadente(new Perioada(inceput, sfarsit));
	}
}

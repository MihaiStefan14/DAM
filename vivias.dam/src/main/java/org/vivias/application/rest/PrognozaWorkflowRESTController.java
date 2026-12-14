package org.vivias.application.rest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.vivias.application.rest.dto.PrognozaDTOs;
import org.vivias.application.services.IPrognozaBusinessWorkflowService;
import org.vivias.domain.prognoza.AbatereDepasitaEvent;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.services.IScadentarDomainService;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;

// Serviciu REST-RPC pentru fluxurile CU1-CU4 Prognoza trezoreriei si scadentarul unificat.
@RestController
@RequestMapping("/rest/service/prognoza")
public class PrognozaWorkflowRESTController {

	private final IPrognozaBusinessWorkflowService prognozaService;
	private final IScadentarDomainService scadentarService;

	public PrognozaWorkflowRESTController(
			IPrognozaBusinessWorkflowService prognozaService,
			IScadentarDomainService scadentarService) {
		this.prognozaService = prognozaService;
		this.scadentarService = scadentarService;
	}

	@PostMapping(value = "/genereaza", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public Prognoza genereaza(@RequestBody PrognozaDTOs.GenereazaReq dto) {
		if (dto.soldInitial() == null || dto.soldMinim() == null) {
			throw new IllegalArgumentException("Soldul initial si soldul minim sunt obligatorii.");
		}
		Long id = prognozaService.genereazaPrognoza(
				new Perioada(dto.inceput(), dto.sfarsit()),
				dto.metoda(),
				Suma.lei(dto.soldInitial()),
				Suma.lei(dto.soldMinim()));
		return prognozaService.getPrognoza(id);
	}

	@PutMapping(value = "/{id}/metoda", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Prognoza schimbaMetoda(@PathVariable("id") Long id, @RequestBody PrognozaDTOs.SchimbaMetodaReq dto) {
		prognozaService.schimbaMetoda(id, dto.metodaNoua());
		return prognozaService.getPrognoza(id);
	}

	@PostMapping(value = "/{id}/aproba", produces = MediaType.APPLICATION_JSON_VALUE)
	public Prognoza aproba(@PathVariable("id") Long id) {
		prognozaService.aprobaPrognoza(id);
		return prognozaService.getPrognoza(id);
	}

	@PostMapping(value = "/realizat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public PrognozaDTOs.MonitorizareResp monitorizeazaRealizat(@RequestBody PrognozaDTOs.RealizatReq dto) {
		if (dto.data() == null || dto.vanzariCard() == null || dto.vanzariNumerar() == null
				|| dto.soldCasa() == null) {
			throw new IllegalArgumentException("Data, vanzarile si soldul de casa sunt obligatorii.");
		}
		Suma soldBanca = dto.soldBanca() != null ? Suma.lei(dto.soldBanca()) : null;
		Optional<AbatereDepasitaEvent> alerta = prognozaService.monitorizeazaRealizat(
				dto.data(),
				Suma.lei(dto.vanzariCard()),
				Suma.lei(dto.vanzariNumerar()),
				Suma.lei(dto.soldCasa()),
				soldBanca,
				dto.eventSursaId());
		if (alerta.isEmpty()) {
			return new PrognozaDTOs.MonitorizareResp(false, null, null, null);
		}
		AbatereDepasitaEvent ev = alerta.get();
		return new PrognozaDTOs.MonitorizareResp(
				true,
				ev.motiv(),
				ev.abatere() != null ? ev.abatere().procent() : null,
				ev.abatere() != null ? ev.abatere().diferenta().getValoare() : null);
	}

	@PostMapping(value = "/{id}/invalideaza", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Prognoza invalideaza(@PathVariable("id") Long id, @RequestBody PrognozaDTOs.InvalideazaReq dto) {
		prognozaService.invalideazaPrognoza(id, dto.motiv());
		return prognozaService.getPrognoza(id);
	}

	@PostMapping(value = "/{id}/inchide", produces = MediaType.APPLICATION_JSON_VALUE)
	public PrognozaDTOs.InchidereResp inchide(@PathVariable("id") Long id) {
		Optional<MetodaPrognoza> recomandata = prognozaService.inchidePrognoza(id);
		Prognoza p = prognozaService.getPrognoza(id);
		return new PrognozaDTOs.InchidereResp(
				p.getIdPrognoza(),
				p.getStare(),
				p.getMape(),
				p.getMapeMedieMobila(),
				p.getMapeSezonalitate(),
				recomandata.orElse(null));
	}

	@GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	public Prognoza getById(@PathVariable("id") Long id) {
		return prognozaService.getPrognoza(id);
	}

	@GetMapping(value = "/scadentar", produces = MediaType.APPLICATION_JSON_VALUE)
	public List<Scadenta> getScadentar(
			@RequestParam("inceput") LocalDate inceput,
			@RequestParam("sfarsit") LocalDate sfarsit) {
		return scadentarService.listaScadente(new Perioada(inceput, sfarsit));
	}
}

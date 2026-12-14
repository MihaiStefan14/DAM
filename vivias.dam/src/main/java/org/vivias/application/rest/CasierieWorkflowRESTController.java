package org.vivias.application.rest;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.vivias.application.rest.dto.AprobareRegularizareRequestDTO;
import org.vivias.application.rest.dto.IdResponseDTO;
import org.vivias.application.rest.dto.InchidereZiRequestDTO;
import org.vivias.application.rest.dto.JustificareDiferentaRequestDTO;
import org.vivias.application.rest.dto.OperatiuneCasaRequestDTO;
import org.vivias.application.rest.dto.OperatiuneIdDTO;
import org.vivias.application.rest.dto.RaportZRequestDTO;
import org.vivias.application.rest.dto.RegistruCasaCreateDTO;
import org.vivias.application.rest.dto.StareRegistruDTO;
import org.vivias.application.rest.dto.VerificarePlataPlafonRequestDTO;
import org.vivias.application.rest.dto.VerificareSoldPlafonRequestDTO;
import org.vivias.application.rest.dto.VerificareSoldPlafonResponseDTO;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RegistruCasaAuditView;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.services.IAuditingRegistruCasaBusinessWorkflowService;
import org.vivias.domain.services.IVerificarePlafoaneDomainService;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

@RestController
@RequestMapping("/rest/service/casierie")
public class CasierieWorkflowRESTController {

	private final IPlanningRegistruCasaBusinessWorkflowService workflowService;
	private final IAuditingRegistruCasaBusinessWorkflowService auditService;
	private final IVerificarePlafoaneDomainService plafoaneService;
	private final PlafoaneNumerar plafoane;

	public CasierieWorkflowRESTController(
			@Qualifier("proxyAuditedApplicationService") IPlanningRegistruCasaBusinessWorkflowService workflowService,
			@Qualifier("AuditingRegistruCasaApplicationServiceImpl") IAuditingRegistruCasaBusinessWorkflowService auditService,
			IVerificarePlafoaneDomainService plafoaneService,
			PlafoaneNumerar plafoane) {
		this.workflowService = workflowService;
		this.auditService = auditService;
		this.plafoaneService = plafoaneService;
		this.plafoane = plafoane;
	}

	@PostMapping(value = "/registre/initial", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public IdResponseDTO deschideInitial(@RequestBody RegistruCasaCreateDTO dto) {
		Moneda moneda = dto.moneda() != null ? dto.moneda() : Moneda.RON;
		Suma sold = dto.soldDeschidere() != null ? new Suma(dto.soldDeschidere(), moneda) : null;
		return new IdResponseDTO(workflowService.deschideRegistruInitial(dto.data(), sold));
	}

	@PostMapping(value = "/registre/deschide", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public IdResponseDTO deschideUrmator(@RequestParam("data") LocalDate data) {
		return new IdResponseDTO(workflowService.deschideRegistru(data));
	}

	@PostMapping(value = "/registre/{id}/raport-z", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Suma ataseazaRaportZ(@PathVariable("id") Long id, @RequestBody RaportZRequestDTO dto) {
		Suma card = dto.vanzariCard() != null ? Suma.lei(dto.vanzariCard()) : null;
		Suma numerar = dto.vanzariNumerar() != null ? Suma.lei(dto.vanzariNumerar()) : null;
		return workflowService.ataseazaRaportZ(id, dto.numarRaport(), card, numerar);
	}

	@PostMapping(value = "/registre/{id}/operatiuni", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public OperatiuneIdDTO inregistreazaOperatiune(@PathVariable("id") Long id, @RequestBody OperatiuneCasaRequestDTO dto) {
		Suma suma = dto.suma() != null ? Suma.lei(dto.suma()) : null;
		return new OperatiuneIdDTO(workflowService.inregistreazaOperatiune(id, dto.tip(), suma, dto.document()));
	}

	@PostMapping(value = "/registre/{id}/inchide", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public StareRegistruDTO inchideZi(@PathVariable("id") Long id, @RequestBody InchidereZiRequestDTO dto) {
		Suma soldFaptic = dto.soldFaptic() != null ? Suma.lei(dto.soldFaptic()) : null;
		StareRegistru stare = workflowService.inchideZi(id, soldFaptic);
		return new StareRegistruDTO(stare);
	}

	@PostMapping(value = "/registre/{id}/justifica", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public StareRegistruDTO justificaDiferenta(@PathVariable("id") Long id,
			@RequestBody JustificareDiferentaRequestDTO dto) {
		return new StareRegistruDTO(workflowService.justificaDiferenta(id, dto.notaExplicativa()));
	}

	@PostMapping(value = "/registre/{id}/aproba-regularizare", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public StareRegistruDTO aprobaRegularizare(@PathVariable("id") Long id,
			@RequestBody AprobareRegularizareRequestDTO dto) {
		return new StareRegistruDTO(workflowService.aprobaRegularizareSiFinalizeaza(id, dto.idAdministrator()));
	}

	@GetMapping(value = "/registre/{id}/sumar", produces = MediaType.APPLICATION_JSON_VALUE)
	public RegistruCasaSumarView getSumar(@PathVariable("id") Long id) {
		return workflowService.getRegistruSumar(id);
	}

	@GetMapping(value = "/registre/{id}/audit", produces = MediaType.APPLICATION_JSON_VALUE)
	public List<RegistruCasaAuditView> getAudit(@PathVariable("id") Long id) {
		return auditService.getJurnalAudit().stream()
				.filter(a -> id.equals(a.getIdRegistru()))
				.toList();
	}

	@PostMapping(value = "/plafoane/verifica-plata", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public RezultatVerificare verificaPlata(@RequestBody VerificarePlataPlafonRequestDTO dto) {
		return plafoaneService.verificaPlataNumerar(
				Suma.lei(dto.sumaNoua()),
				Suma.lei(dto.totalDejaPlatitFurnizorAzi()),
				Suma.lei(dto.totalDejaPlatitAzi()),
				plafoane);
	}

	@PostMapping(value = "/plafoane/verifica-sold", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public VerificareSoldPlafonResponseDTO verificaSold(@RequestBody VerificareSoldPlafonRequestDTO dto) {
		Suma soldFinal = Suma.lei(dto.soldFinal());
		RezultatVerificare r = plafoaneService.verificaSoldFinalCasa(soldFinal, plafoane);
		Suma deDepus = plafoaneService.sumaDeDepus(soldFinal, plafoane);
		return new VerificareSoldPlafonResponseDTO(r.permisa(), r.maximNumerar(), r.motiv(), deDepus);
	}
}

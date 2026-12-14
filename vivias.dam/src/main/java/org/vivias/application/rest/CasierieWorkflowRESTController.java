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
import org.vivias.application.rest.dto.CasierieDTOs;
import org.vivias.application.services.IPlanningRegistruCasaBusinessWorkflowService;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RegistruCasaAuditView;
import org.vivias.domain.casierie.RegistruCasaSumarView;
import org.vivias.domain.casierie.RezultatVerificare;
import org.vivias.domain.services.IAuditingRegistruCasaBusinessWorkflowService;
import org.vivias.domain.services.IVerificarePlafoaneDomainService;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

// Serviciu REST-RPC pentru fluxul CU5 (conectat la proxy-ul AOP auditat) si verificari plafoane Legea nr. 70/2015.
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
	public CasierieDTOs.IdResp deschideInitial(@RequestBody CasierieDTOs.CreateRegistru dto) {
		Moneda moneda = dto.moneda() != null ? dto.moneda() : Moneda.RON;
		Suma sold = dto.soldDeschidere() != null ? new Suma(dto.soldDeschidere(), moneda) : null;
		return new CasierieDTOs.IdResp(workflowService.deschideRegistruInitial(dto.data(), sold));
	}

	@PostMapping(value = "/registre/deschide", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public CasierieDTOs.IdResp deschideUrmator(@RequestParam("data") LocalDate data) {
		return new CasierieDTOs.IdResp(workflowService.deschideRegistru(data));
	}

	@PostMapping(value = "/registre/{id}/raport-z", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public Suma ataseazaRaportZ(@PathVariable("id") Long id, @RequestBody CasierieDTOs.RaportZReq dto) {
		Suma card = dto.vanzariCard() != null ? Suma.lei(dto.vanzariCard()) : null;
		Suma numerar = dto.vanzariNumerar() != null ? Suma.lei(dto.vanzariNumerar()) : null;
		return workflowService.ataseazaRaportZ(id, dto.numarRaport(), card, numerar);
	}

	@PostMapping(value = "/registre/{id}/operatiuni", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public CasierieDTOs.OperatiuneIdResp inregistreazaOperatiune(@PathVariable("id") Long id,
			@RequestBody CasierieDTOs.OperatiuneReq dto) {
		Suma suma = dto.suma() != null ? Suma.lei(dto.suma()) : null;
		return new CasierieDTOs.OperatiuneIdResp(
				workflowService.inregistreazaOperatiune(id, dto.tip(), suma, dto.document()));
	}

	@PostMapping(value = "/registre/{id}/inchide", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public CasierieDTOs.StareResp inchideZi(@PathVariable("id") Long id, @RequestBody CasierieDTOs.InchidereReq dto) {
		Suma soldFaptic = dto.soldFaptic() != null ? Suma.lei(dto.soldFaptic()) : null;
		return new CasierieDTOs.StareResp(workflowService.inchideZi(id, soldFaptic));
	}

	@PostMapping(value = "/registre/{id}/justifica", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public CasierieDTOs.StareResp justificaDiferenta(@PathVariable("id") Long id,
			@RequestBody CasierieDTOs.JustificareReq dto) {
		return new CasierieDTOs.StareResp(workflowService.justificaDiferenta(id, dto.notaExplicativa()));
	}

	@PostMapping(value = "/registre/{id}/aproba-regularizare", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public CasierieDTOs.StareResp aprobaRegularizare(@PathVariable("id") Long id,
			@RequestBody CasierieDTOs.AprobareReq dto) {
		return new CasierieDTOs.StareResp(workflowService.aprobaRegularizareSiFinalizeaza(id, dto.idAdministrator()));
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
	public RezultatVerificare verificaPlata(@RequestBody CasierieDTOs.VerificarePlataReq dto) {
		return plafoaneService.verificaPlataNumerar(
				Suma.lei(dto.sumaNoua()),
				Suma.lei(dto.totalDejaPlatitFurnizorAzi()),
				Suma.lei(dto.totalDejaPlatitAzi()),
				plafoane);
	}

	@PostMapping(value = "/plafoane/verifica-sold", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public CasierieDTOs.VerificareSoldResp verificaSold(@RequestBody CasierieDTOs.VerificareSoldReq dto) {
		Suma soldFinal = Suma.lei(dto.soldFinal());
		RezultatVerificare r = plafoaneService.verificaSoldFinalCasa(soldFinal, plafoane);
		Suma deDepus = plafoaneService.sumaDeDepus(soldFinal, plafoane);
		return new CasierieDTOs.VerificareSoldResp(r.permisa(), r.maximNumerar(), r.motiv(), deDepus);
	}
}

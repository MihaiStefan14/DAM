package org.vivias.application.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

// DTO-uri grupate (request/response) pentru endpoint-urile REST de Casierie si plafoane Legea nr. 70/2015.
public final class CasierieDTOs {

	private CasierieDTOs() {
	}

	public record CreateRegistru(LocalDate data, BigDecimal soldDeschidere, Moneda moneda) {
	}

	public record UpdateRegistru(BigDecimal soldDeschidere, Moneda moneda) {
	}

	public record RaportZReq(int numarRaport, BigDecimal vanzariCard, BigDecimal vanzariNumerar) {
	}

	public record OperatiuneReq(TipOperatiune tip, BigDecimal suma, String document) {
	}

	public record InchidereReq(BigDecimal soldFaptic) {
	}

	public record JustificareReq(String notaExplicativa) {
	}

	public record AprobareReq(Long idAdministrator) {
	}

	public record VerificarePlataReq(BigDecimal sumaNoua, BigDecimal totalDejaPlatitFurnizorAzi,
			BigDecimal totalDejaPlatitAzi) {
	}

	public record VerificareSoldReq(BigDecimal soldFinal) {
	}

	public record VerificareSoldResp(boolean permisa, Suma maximNumerar, String motiv, Suma sumaDeDepus) {
	}

	public record IdResp(Long id) {
	}

	public record OperatiuneIdResp(Integer operatiuneId) {
	}

	public record StareResp(StareRegistru stare) {
	}
}

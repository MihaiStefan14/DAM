package org.vivias.domain.casierie;

import java.time.LocalDate;

import org.vivias.domain.shared.Suma;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Domain Entity View (analog ProjectCurrentReleaseView din modelul
 * msd.t2_c4.spring_domain): structura tuplu, read-only, consolidata
 * pentru ecranul de inchidere a zilei (APOO CU5, pasul 3).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class RegistruCasaSumarView {
	private Long idRegistru;
	private LocalDate data;
	private StareRegistru stare;

	private Suma soldDeschidere;
	private Suma soldScriptic;
	private Suma soldFaptic;

	private Suma diferentaValoare;
	private TipDiferenta diferentaTip;

	// din raportul Z (cardul nu intra in casa, dar apare in raport)
	private Suma vanzariCard;
	private Suma vanzariNumerar;

	private Integer numarOperatiuni = 0;
	private Suma propunereDepunere;

	@JsonCreator
	public RegistruCasaSumarView(
			@JsonProperty("idRegistru") Long idRegistru,
			@JsonProperty("data") LocalDate data,
			@JsonProperty("stare") StareRegistru stare,
			@JsonProperty("soldDeschidere") Suma soldDeschidere,
			@JsonProperty("soldScriptic") Suma soldScriptic,
			@JsonProperty("soldFaptic") Suma soldFaptic,
			@JsonProperty("diferentaValoare") Suma diferentaValoare,
			@JsonProperty("diferentaTip") TipDiferenta diferentaTip,
			@JsonProperty("vanzariCard") Suma vanzariCard,
			@JsonProperty("vanzariNumerar") Suma vanzariNumerar,
			@JsonProperty("numarOperatiuni") Integer numarOperatiuni,
			@JsonProperty("propunereDepunere") Suma propunereDepunere) {
		super();
		this.idRegistru = idRegistru;
		this.data = data;
		this.stare = stare;
		this.soldDeschidere = soldDeschidere;
		this.soldScriptic = soldScriptic;
		this.soldFaptic = soldFaptic;
		this.diferentaValoare = diferentaValoare;
		this.diferentaTip = diferentaTip;
		this.vanzariCard = vanzariCard;
		this.vanzariNumerar = vanzariNumerar;
		this.numarOperatiuni = numarOperatiuni;
		this.propunereDepunere = propunereDepunere;
	}

	public Long getIdRegistru() {
		return idRegistru;
	}

	public LocalDate getData() {
		return data;
	}

	public StareRegistru getStare() {
		return stare;
	}

	public Suma getSoldDeschidere() {
		return soldDeschidere;
	}

	public Suma getSoldScriptic() {
		return soldScriptic;
	}

	public Suma getSoldFaptic() {
		return soldFaptic;
	}

	public Suma getDiferentaValoare() {
		return diferentaValoare;
	}

	public TipDiferenta getDiferentaTip() {
		return diferentaTip;
	}

	public Suma getVanzariCard() {
		return vanzariCard;
	}

	public Suma getVanzariNumerar() {
		return vanzariNumerar;
	}

	public Integer getNumarOperatiuni() {
		return numarOperatiuni;
	}

	public Suma getPropunereDepunere() {
		return propunereDepunere;
	}

	@Override
	public String toString() {
		return "RegistruCasaSumarView [idRegistru=" + idRegistru + ", data=" + data + ", stare=" + stare
				+ ", soldDeschidere=" + soldDeschidere + ", soldScriptic=" + soldScriptic + ", soldFaptic="
				+ soldFaptic + ", diferentaValoare=" + diferentaValoare + ", diferentaTip=" + diferentaTip
				+ ", vanzariCard=" + vanzariCard + ", vanzariNumerar=" + vanzariNumerar + ", numarOperatiuni="
				+ numarOperatiuni + ", propunereDepunere=" + propunereDepunere + "]";
	}
}

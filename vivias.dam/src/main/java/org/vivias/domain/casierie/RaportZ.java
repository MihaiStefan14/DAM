package org.vivias.domain.casierie;

import java.io.Serializable;

import org.vivias.domain.shared.Suma;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Value Object: raportul fiscal Z de inchidere zilnica al casei de marcat (AMEF).
 * Odata tiparit nu se mai schimba, deci e imutabil (APOO, Figura 6.b).
 * Vanzarile in numerar intra in casa; cele pe card merg la banca (IncasareCard,
 * "In decontare"), deci NU intra in soldul casei.
 */
@Embeddable
@JsonIgnoreProperties(ignoreUnknown = true)
public class RaportZ implements Serializable {

	@Min(value = 1, message = "Numarul raportului Z trebuie sa fie pozitiv!")
	private int numar;

	@NotNull(message = "Vanzarile pe card din raportul Z sunt obligatorii!")
	@Valid
	@Embedded
	@AttributeOverrides({
			@AttributeOverride(name = "valoare", column = @Column(name = "raportz_card_valoare")),
			@AttributeOverride(name = "moneda", column = @Column(name = "raportz_card_moneda")) })
	private Suma vanzariCard;

	@NotNull(message = "Vanzarile in numerar din raportul Z sunt obligatorii!")
	@Valid
	@Embedded
	@AttributeOverrides({
			@AttributeOverride(name = "valoare", column = @Column(name = "raportz_numerar_valoare")),
			@AttributeOverride(name = "moneda", column = @Column(name = "raportz_numerar_moneda")) })
	private Suma vanzariNumerar;

	// necesar doar pentru JPA (@Embeddable)
	protected RaportZ() {
		super();
	}

	@JsonCreator
	public RaportZ(@JsonProperty("numar") int numar, @JsonProperty("vanzariCard") Suma vanzariCard,
			@JsonProperty("vanzariNumerar") Suma vanzariNumerar) {
		this.numar = numar;
		this.vanzariCard = vanzariCard;
		this.vanzariNumerar = vanzariNumerar;
	}

	@JsonIgnore
	@AssertTrue(message = "Vanzarile din raportul Z nu pot fi negative!")
	public boolean isVanzariNenegative() {
		return (vanzariCard == null || vanzariCard.semn() >= 0)
				&& (vanzariNumerar == null || vanzariNumerar.semn() >= 0);
	}

	public int getNumar() {
		return numar;
	}

	public Suma getVanzariCard() {
		return vanzariCard;
	}

	public Suma getVanzariNumerar() {
		return vanzariNumerar;
	}

	@Override
	public String toString() {
		return "RaportZ [numar=" + numar + ", vanzariCard=" + vanzariCard + ", vanzariNumerar=" + vanzariNumerar + "]";
	}
}

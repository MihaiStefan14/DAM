package org.vivias.domain.shared;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Value Object (Shared Kernel in Figura 6.a din APOO): o suma de bani exprimata
 * printr-o valoare (rotunjita la 2 zecimale) si o moneda. Doua sume se aduna,
 * scad sau compara doar daca au aceeasi moneda.
 *
 * Imutabil: fara setteri, operatiile (aduna/scade/absoluta/inmulteste) intorc o noua Suma.
 * Poate reprezenta si valori negative (ex. sold in deficit, rest negativ la decontare);
 * restrictia >= 0 se impune explicit pe campurile/entitatile unde este ceruta.
 */
@Embeddable
@JsonIgnoreProperties(ignoreUnknown = true)
public class Suma implements Serializable, Comparable<Suma> {

	@NotNull(message = "Valoarea sumei este obligatorie!")
	@Digits(integer = 16, fraction = 2, message = "Suma poate avea cel mult 2 zecimale!")
	private BigDecimal valoare;

	// VO Custom Data Type: persistat prin MonedaConverter (cod ISO)
	@Convert(converter = MonedaConverter.class)
	private Moneda moneda = Moneda.RON;

	// necesar doar pentru JPA (@Embeddable)
	protected Suma() {
		super();
	}

	public Suma(BigDecimal valoare) {
		this(valoare, Moneda.RON);
	}

	@JsonCreator
	public Suma(@JsonProperty("valoare") BigDecimal valoare, @JsonProperty("moneda") Moneda moneda) {
		this.valoare = (valoare == null) ? null : valoare.setScale(2, RoundingMode.HALF_UP);
		this.moneda = (moneda == null) ? Moneda.RON : moneda;
	}

	public static Suma lei(long valoare) {
		return new Suma(BigDecimal.valueOf(valoare), Moneda.RON);
	}

	public static Suma lei(String valoare) {
		return new Suma(new BigDecimal(valoare), Moneda.RON);
	}

	public static Suma lei(BigDecimal valoare) {
		return new Suma(valoare, Moneda.RON);
	}

	public static Suma euro(String valoare) {
		return new Suma(new BigDecimal(valoare), Moneda.EUR);
	}

	public static Suma zero(Moneda moneda) {
		return new Suma(BigDecimal.ZERO, moneda);
	}

	public BigDecimal getValoare() {
		return valoare;
	}

	public Moneda getMoneda() {
		return moneda;
	}

	public Suma aduna(Suma alta) {
		if (alta == null)
			return this;
		verificaAceeasiMoneda(alta, "aduna");
		return new Suma(this.valoare.add(alta.valoare), this.moneda);
	}

	public Suma scade(Suma alta) {
		if (alta == null)
			return this;
		verificaAceeasiMoneda(alta, "scadea");
		return new Suma(this.valoare.subtract(alta.valoare), this.moneda);
	}

	public Suma inmulteste(BigDecimal factor) {
		if (factor == null)
			throw new IllegalArgumentException("Factorul de inmultire este obligatoriu!");
		return new Suma(this.valoare.multiply(factor), this.moneda);
	}

	public Suma absoluta() {
		return new Suma(this.valoare.abs(), this.moneda);
	}

	public boolean esteMaiMicaDecat(Suma alta) {
		verificaAceeasiMoneda(alta, "compara");
		return this.valoare.compareTo(alta.valoare) < 0;
	}

	// -1, 0 sau 1
	public int semn() {
		return this.valoare == null ? 0 : this.valoare.signum();
	}

	// ex: "-50 lei", "1200 lei", "20 EUR" (pentru mesajele catre utilizator)
	public String formatata() {
		String unitate = (moneda == Moneda.RON) ? "lei" : moneda.name();
		return valoare.stripTrailingZeros().toPlainString() + " " + unitate;
	}

	public boolean areAceeasiMoneda(Suma alta) {
		return alta != null && this.moneda == alta.moneda;
	}

	private void verificaAceeasiMoneda(Suma alta, String operatie) {
		if (!areAceeasiMoneda(alta))
			throw new IllegalArgumentException(
					"Nu se pot " + operatie + " sume in monede diferite: " + this.moneda + " vs "
							+ (alta == null ? "null" : alta.moneda));
	}

	@Override
	public int compareTo(Suma alta) {
		verificaAceeasiMoneda(alta, "compara");
		return this.valoare.compareTo(alta.valoare);
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((moneda == null) ? 0 : moneda.hashCode());
		result = prime * result + ((valoare == null) ? 0 : valoare.stripTrailingZeros().hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null || getClass() != obj.getClass())
			return false;
		Suma other = (Suma) obj;
		if (moneda != other.moneda)
			return false;
		if (valoare == null)
			return other.valoare == null;
		return valoare.compareTo(other.valoare) == 0;
	}

	@Override
	public String toString() {
		return valoare + " " + moneda;
	}

	/* Value Object: Enum */
	public enum Moneda {
		RON, EUR, USD;
	}
}

package org.vivias.domain.casierie;

import java.io.Serializable;
import java.time.LocalDateTime;

import org.vivias.domain.shared.Suma;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Component Entity in cadrul agregatului RegistruCasa (APOO, Figura 6.b):
 * o miscare de numerar din casa insulei - incasare din raportul Z, plata
 * catre furnizor, depunere la banca, avans sau restituire.
 *
 * Se creeaza doar prin RegistruCasa.inregistreazaOperatiune(...) /
 * ataseazaRaportZ(...), de aceea constructorul nu e public.
 */
@Entity
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE)
public class OperatiuneCasa implements Serializable, Comparable<OperatiuneCasa> {

	// cheia primara in baza de date
	@Id
	@GeneratedValue
	private Long id;

	// ID local, in namespace-ul agregatului: atribuit de radacina
	private Integer operatiuneId;

	@NotNull(message = "Tipul operatiunii este obligatoriu!")
	@Enumerated(EnumType.STRING)
	private TipOperatiune tip;

	@NotNull(message = "Suma operatiunii este obligatorie!")
	@Valid
	@Embedded
	@AttributeOverrides({
			@AttributeOverride(name = "valoare", column = @Column(name = "operatiune_valoare")),
			@AttributeOverride(name = "moneda", column = @Column(name = "operatiune_moneda")) })
	private Suma suma;

	// documentul justificativ: raport Z, dispozitie de plata/incasare, foaie de varsamant
	@NotBlank(message = "Documentul justificativ nu poate fi gol!")
	private String document;

	// [0..1]: doar pentru PLATA_FURNIZOR (referinta prin id spre agregatul FacturaFurnizor)
	private Long idFactura;

	// [0..1]: doar pentru AVANS / RESTITUIRE (referinta prin id spre agregatul AvansSpreDecontare)
	private Long idAvans;

	private LocalDateTime oraInregistrarii = LocalDateTime.now();

	// Back-reference spre radacina agregatului (owner-ul relatiei: mappedBy="registru")
	@ManyToOne
	@JsonBackReference("registru-operatii")
	private RegistruCasa registru;

	// necesar doar pentru JPA
	protected OperatiuneCasa() {
		super();
	}

	OperatiuneCasa(Integer operatiuneId, TipOperatiune tip, Suma suma, String document, Long idFactura,
			Long idAvans, RegistruCasa registru) {
		this.operatiuneId = operatiuneId;
		this.tip = tip;
		this.suma = suma;
		this.document = document;
		this.idFactura = idFactura;
		this.idAvans = idAvans;
		this.registru = registru;
	}

	@JsonIgnore
	@AssertTrue(message = "Suma operatiunii trebuie sa fie pozitiva!")
	public boolean isSumaPozitiva() {
		return suma == null || suma.semn() > 0;
	}

	public Long getId() {
		return id;
	}

	public Integer getOperatiuneId() {
		return operatiuneId;
	}

	public TipOperatiune getTip() {
		return tip;
	}

	public Suma getSuma() {
		return suma;
	}

	public String getDocument() {
		return document;
	}

	public Long getIdFactura() {
		return idFactura;
	}

	public Long getIdAvans() {
		return idAvans;
	}

	public LocalDateTime getOraInregistrarii() {
		return oraInregistrarii;
	}

	public RegistruCasa getRegistru() {
		return registru;
	}

	@Override
	public int compareTo(OperatiuneCasa alta) {
		return this.oraInregistrarii.compareTo(alta.oraInregistrarii);
	}

	// fara "registru" in toString: ar intra in recursivitate cu RegistruCasa.toString()
	@Override
	public String toString() {
		return "\n\t\tOperatiuneCasa [operatiuneId=" + operatiuneId + ", tip=" + tip + ", suma=" + suma
				+ ", document=" + document + "]";
	}
}

package org.vivias.domain.prognoza;

import static jakarta.persistence.CascadeType.ALL;
import static jakarta.persistence.FetchType.EAGER;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.vivias.domain.shared.EvenimentDomeniu;
import org.vivias.domain.shared.Perioada;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.JsonRootName;

/*
 * Aggregate Root (APOO, Figura 6.a, Tabelul 2.1): prognoza de trezorerie pe 7, 14 sau 30 de zile.
 * Components: ZiPrognozata (1..*), RecomandarePlata (0..*).
 * CIORNA -> APROBATA -> IN_URMARIRE -> INCHISA; APROBATA / IN_URMARIRE -> INVALIDATA
 */
@Entity
@JsonRootName("prognoza")
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE)
public class Prognoza implements Serializable {

	@Id
	@GeneratedValue
	private Long idPrognoza;

	@Version
	private Long versiune;

	@NotNull(message = "Perioada prognozei este obligatorie!")
	@Valid
	@Embedded
	private Perioada perioada;

	@NotNull(message = "Metoda de prognoza este obligatorie!")
	@Enumerated(EnumType.STRING)
	private MetodaPrognoza metoda;

	@NotNull(message = "Soldul initial este obligatoriu!")
	@Embedded
	@AttributeOverrides({
			@AttributeOverride(name = "valoare", column = @Column(name = "sold_initial_valoare")),
			@AttributeOverride(name = "moneda", column = @Column(name = "sold_initial_moneda")) })
	private Suma soldInitial;

	@NotNull(message = "Soldul minim de siguranta este obligatoriu!")
	@Embedded
	@AttributeOverrides({
			@AttributeOverride(name = "valoare", column = @Column(name = "sold_minim_valoare")),
			@AttributeOverride(name = "moneda", column = @Column(name = "sold_minim_moneda")) })
	private Suma soldMinim;

	@NotNull
	@Enumerated(EnumType.STRING)
	private StarePrognoza stare = StarePrognoza.CIORNA;

	// @OrderColumn: doua liste EAGER in acelasi agregat trebuie sa fie indexate
	@OneToMany(mappedBy = "prognoza", cascade = ALL, fetch = EAGER, orphanRemoval = true)
	@OrderColumn(name = "pozitie")
	@JsonManagedReference("prognoza-zile")
	private List<ZiPrognozata> zile = new ArrayList<>();

	@OneToMany(mappedBy = "prognoza", cascade = ALL, fetch = EAGER, orphanRemoval = true)
	@OrderColumn(name = "pozitie")
	@JsonManagedReference("prognoza-recomandari")
	private List<RecomandarePlata> recomandari = new ArrayList<>();

	private BigDecimal mape; // [0..1]: eroarea medie procentuala a metodei alese, calculata la inchidere
	private BigDecimal mapeMedieMobila;
	private BigDecimal mapeSezonalitate;

	// necesar doar pentru JPA
	protected Prognoza() {
		super();
	}

	private Prognoza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim) {
		this.perioada = perioada;
		this.metoda = metoda;
		this.soldInitial = soldInitial;
		this.soldMinim = soldMinim;
	}

	// Factory: singurul drum spre o prognoza noua, cu cate o zi pentru fiecare data din perioada
	public static Prognoza creeaza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim,
			List<EstimareZi> estimari, List<Scadenta> scadente) {
		if (perioada == null || metoda == null || soldInitial == null || soldMinim == null)
			throw new IllegalArgumentException("Perioada, metoda, soldul initial si soldul minim sunt obligatorii.");
		if (estimari == null || estimari.size() != perioada.numarZile())
			throw new IllegalArgumentException("Trebuie cate o estimare pentru fiecare zi din perioada.");
		List<Scadenta> scadenteSigur = scadente == null ? List.of() : scadente;
		Prognoza prognoza = new Prognoza(perioada, metoda, soldInitial, soldMinim);
		for (LocalDate data = perioada.getInceput(); !data.isAfter(perioada.getSfarsit()); data = data.plusDays(1))
			prognoza.zile.add(new ZiPrognozata(data, prognoza.platiDin(scadenteSigur, data), prognoza));
		prognoza.aplicaEstimari(estimari);
		return prognoza;
	}

	public void schimbaMetoda(MetodaPrognoza metodaNoua, List<EstimareZi> estimari) {
		verificaStare("schimba metoda", StarePrognoza.CIORNA);
		if (metodaNoua == null)
			throw new IllegalArgumentException("Metoda noua este obligatorie.");
		if (estimari == null || estimari.size() != perioada.numarZile())
			throw new IllegalArgumentException("Trebuie cate o estimare pentru fiecare zi din perioada.");
		this.metoda = metodaNoua;
		aplicaEstimari(estimari);
	}

	// CU2: recomandarile si evenimentele se salveaza impreuna cu prognoza aprobata
	// DeficitPrognozatEvent se emite o singura data daca cel putin o zi ramane sub soldMinim
	public List<EvenimentDomeniu> aproba(List<Scadenta> scadente) {
		verificaStare("aproba", StarePrognoza.CIORNA);
		Optional<DeficitPrognozatEvent> deficit = calculeazaRecomandari(scadente == null ? List.of() : scadente);
		this.stare = StarePrognoza.APROBATA;

		List<EvenimentDomeniu> evenimente = new ArrayList<>();
		evenimente.add(new RecomandariPlataEvent(idPrognoza,
				recomandari.stream().map(RecomandarePlata::catreDto).toList()));
		deficit.ifPresent(evenimente::add);
		return evenimente;
	}

	// CU3: primul realizat din perioada trece prognoza "In urmarire"
	public Optional<AbatereDepasitaEvent> inregistreazaRealizat(LocalDate data, Suma vanzari, Suma sold,
			boolean incompleta, PragAbatere prag) {
		if (stare == StarePrognoza.APROBATA)
			this.stare = StarePrognoza.IN_URMARIRE;
		verificaStare("inregistra realizatul", StarePrognoza.IN_URMARIRE);
		zi(data).inregistreazaRealizat(vanzari, sold, incompleta);

		if (!incompleta && sold != null && sold.esteMaiMicaDecat(soldMinim))
			return Optional.of(new AbatereDepasitaEvent(idPrognoza, data, null, "Sold sub soldul minim"));
		if (metoda == MetodaPrognoza.DOAR_OBLIGATII) // fara vanzari prognozate: conteaza doar soldul
			return Optional.empty();
		Abatere abatere = calculeazaAbatere(data);
		if (abatere.depaseste(prag))
			return Optional.of(new AbatereDepasitaEvent(idPrognoza, data, abatere, "Abatere peste prag"));
		return Optional.empty();
	}

	// cand soldul nu ajunge, plata unei facturi nescadente se poate muta, dar nu dupa scadenta
	public void amanaRecomandarea(Long idFactura, LocalDate dataNoua) {
		verificaStare("amana o recomandare", StarePrognoza.APROBATA, StarePrognoza.IN_URMARIRE);
		recomandari.stream().filter(r -> r.getIdFactura().equals(idFactura)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Factura " + idFactura + " nu are recomandare."))
				.amana(dataNoua);
	}

	public PrognozaInvalidataEvent invalideaza(String motiv) {
		verificaStare("invalida", StarePrognoza.APROBATA, StarePrognoza.IN_URMARIRE);
		if (motiv == null || motiv.isBlank())
			throw new IllegalArgumentException("Motivul invalidarii este obligatoriu.");
		this.stare = StarePrognoza.INVALIDATA;
		return new PrognozaInvalidataEvent(idPrognoza, motiv);
	}

	// CU4: inchiderea dupa ultima zi monitorizata, cu MAPE-ul calculat pentru fiecare metoda
	public void inchide(Map<MetodaPrognoza, BigDecimal> mapePeMetode) {
		verificaStare("inchide", StarePrognoza.IN_URMARIRE);
		if (zile.get(zile.size() - 1).getVanzariRealizate() == null)
			throw new IllegalStateException("Prognoza " + idPrognoza + " se inchide doar dupa ultima zi monitorizata.");
		this.mape = (metoda == MetodaPrognoza.DOAR_OBLIGATII || mapePeMetode == null) ? null
				: mapePeMetode.get(metoda);
		if (mapePeMetode != null) {
			this.mapeMedieMobila = mapePeMetode.get(MetodaPrognoza.MEDIE_MOBILA);
			this.mapeSezonalitate = mapePeMetode.get(MetodaPrognoza.SEZONALITATE);
		}
		this.stare = StarePrognoza.INCHISA;
	}

	public BigDecimal getMapePentruMetoda(MetodaPrognoza metodaCautata) {
		if (metodaCautata == MetodaPrognoza.MEDIE_MOBILA)
			return mapeMedieMobila != null ? mapeMedieMobila
					: (metoda == MetodaPrognoza.MEDIE_MOBILA ? mape : null);
		if (metodaCautata == MetodaPrognoza.SEZONALITATE)
			return mapeSezonalitate != null ? mapeSezonalitate
					: (metoda == MetodaPrognoza.SEZONALITATE ? mape : null);
		return null;
	}

	public boolean seSuprapuneCu(Perioada alta) {
		return perioada.seSuprapuneCu(alta);
	}

	// sold(zi) = sold(zi anterioara) + incasari(zi) - plati(zi), pornind de la soldInitial
	private void recalculeazaSolduri() {
		Suma sold = soldInitial;
		for (ZiPrognozata zi : zile)
			sold = zi.actualizeazaSold(sold, soldMinim);
	}

	/*
	 * CU2: recomandare pentru facturile cu scadenta in perioada:
	 * - implicit cu o zi lucratoare inainte de scadenta (ca transferul sa ajunga la timp);
	 * - daca acea zi ar cobori soldul sub minim, se amana pana cel tarziu la scadenta;
	 * - daca nici la scadenta nu se poate evita deficitul, se intoarce o singura data DeficitPrognozatEvent.
	 */
	private Optional<DeficitPrognozatEvent> calculeazaRecomandari(List<Scadenta> scadente) {
		recomandari.clear();

		// platile fixe (fara idFactura: chirie, salarii, taxe) raman pe datele lor fixe
		Map<LocalDate, Suma> platiSimulare = new HashMap<>();
		for (Scadenta s : scadente)
			if (s.idFactura() == null && perioada.contine(s.data()))
				platiSimulare.merge(s.data(), s.suma(), Suma::aduna);

		List<Scadenta> facturi = scadente.stream()
				.filter(s -> s.idFactura() != null && perioada.contine(s.data()))
				.sorted(Comparator.comparing(Scadenta::data))
				.toList();

		for (Scadenta factura : facturi) {
			LocalDate dataImplicita = ziLucratoareAnterioara(factura.data());
			if (dataImplicita.isBefore(perioada.getInceput()))
				dataImplicita = factura.data();

			LocalDate dataAleasa = factura.data();
			for (LocalDate candidat = dataImplicita; !candidat.isAfter(factura.data()); candidat = candidat.plusDays(1)) {
				if (!perioada.contine(candidat))
					continue;
				if (ramanePesteSoldMinim(platiSimulare, candidat, factura.data(), factura.suma())) {
					dataAleasa = candidat;
					break;
				}
			}
			platiSimulare.merge(dataAleasa, factura.suma(), Suma::aduna);
			recomandari.add(new RecomandarePlata(factura.idFactura(), factura.suma(), factura.data(),
					dataAleasa, this));
		}

		// verificare finala a lantului de solduri (inclusiv zile cu alte obligatii) -> un singur DeficitPrognozatEvent
		Suma sold = soldInitial;
		for (ZiPrognozata zi : zile) {
			Suma platiZi = platiSimulare.containsKey(zi.getData()) ? platiSimulare.get(zi.getData())
					: (facturi.isEmpty() ? zi.getPlatiCunoscute() : Suma.zero(soldInitial.getMoneda()));
			sold = sold.aduna(zi.getIncasariEstimate()).scade(platiZi);
			if (sold.esteMaiMicaDecat(soldMinim))
				return Optional.of(new DeficitPrognozatEvent(idPrognoza, zi.getData(), soldMinim.scade(sold)));
		}
		return Optional.empty();
	}

	private boolean ramanePesteSoldMinim(Map<LocalDate, Suma> platiCurente, LocalDate candidat, LocalDate scadenta,
			Suma sumaFactura) {
		Suma sold = soldInitial;
		for (ZiPrognozata zi : zile) {
			LocalDate d = zi.getData();
			if (d.isAfter(scadenta))
				break;
			Suma platiZi = platiCurente.getOrDefault(d, Suma.zero(soldInitial.getMoneda()));
			if (d.equals(candidat))
				platiZi = platiZi.aduna(sumaFactura);
			sold = sold.aduna(zi.getIncasariEstimate()).scade(platiZi);
			if (!d.isBefore(candidat) && sold.esteMaiMicaDecat(soldMinim))
				return false;
		}
		return true;
	}

	private static LocalDate ziLucratoareAnterioara(LocalDate data) {
		LocalDate d = data.minusDays(1);
		while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY)
			d = d.minusDays(1);
		return d;
	}

	// vanzari realizate cumulate vs. prognozate cumulate, pana la data inclusiv
	private Abatere calculeazaAbatere(LocalDate data) {
		Suma realizat = Suma.zero(soldInitial.getMoneda());
		Suma prognozat = Suma.zero(soldInitial.getMoneda());
		for (ZiPrognozata zi : zile)
			if (!zi.getData().isAfter(data) && zi.getVanzariRealizate() != null) {
				realizat = realizat.aduna(zi.getVanzariRealizate());
				prognozat = prognozat.aduna(zi.getVanzariEstimate());
			}
		return Abatere.intre(realizat, prognozat);
	}

	private void aplicaEstimari(List<EstimareZi> estimari) {
		for (ZiPrognozata zi : zile)
			zi.aplicaEstimare(estimari.stream().filter(e -> e.data().equals(zi.getData())).findFirst()
					.orElse(new EstimareZi(zi.getData(), Suma.zero(soldInitial.getMoneda()),
							Suma.zero(soldInitial.getMoneda()), null)));
		recalculeazaSolduri();
	}

	private Suma platiDin(List<Scadenta> scadente, LocalDate data) {
		return scadente.stream().filter(s -> s.data().equals(data)).map(Scadenta::suma)
				.reduce(Suma.zero(soldInitial.getMoneda()), Suma::aduna);
	}

	private ZiPrognozata zi(LocalDate data) {
		return zile.stream().filter(z -> z.getData().equals(data)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Data " + data + " nu este in perioada " + perioada + "."));
	}

	private void verificaStare(String actiune, StarePrognoza... permise) {
		for (StarePrognoza permisa : permise)
			if (stare == permisa)
				return;
		throw new IllegalStateException("Nu se poate " + actiune + " prognoza " + idPrognoza + ": starea este " + stare + ".");
	}

	public Long getIdPrognoza() {
		return idPrognoza;
	}

	public Long getVersiune() {
		return versiune;
	}

	public Perioada getPerioada() {
		return perioada;
	}

	public MetodaPrognoza getMetoda() {
		return metoda;
	}

	public Suma getSoldInitial() {
		return soldInitial;
	}

	public Suma getSoldMinim() {
		return soldMinim;
	}

	public StarePrognoza getStare() {
		return stare;
	}

	public List<ZiPrognozata> getZile() {
		return Collections.unmodifiableList(zile);
	}

	public List<RecomandarePlata> getRecomandari() {
		return Collections.unmodifiableList(recomandari);
	}

	public BigDecimal getMape() {
		return mape;
	}

	public BigDecimal getMapeMedieMobila() {
		return mapeMedieMobila;
	}

	public BigDecimal getMapeSezonalitate() {
		return mapeSezonalitate;
	}

	@Override
	public String toString() {
		return "Prognoza [idPrognoza=" + idPrognoza + ", perioada=" + perioada + ", metoda=" + metoda + ", stare="
				+ stare + ", zile=" + zile.size() + ", recomandari=" + recomandari.size() + "]";
	}
}

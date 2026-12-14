package org.vivias.domain.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.EvenimentCalendar;
import org.vivias.domain.prognoza.IntervalSold;
import org.vivias.domain.prognoza.IstoricInsuficientException;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.ParametriPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.TipEveniment;
import org.vivias.domain.prognoza.ZiPrognozata;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;

// Motorul de predictie: metodele DOAR_OBLIGATII, MEDIE_MOBILA (8 sapt.) si SEZONALITATE (15 luni + trend), calendar, card T+1 si MAPE.
@Service
public class CalculPrognozaDomainServiceImpl implements ICalculPrognozaDomainService {

	private static final BigDecimal O_SUTA = BigDecimal.valueOf(100);
	private static final int ZILE_IN_SAPTAMANA = 7;

	private final ParametriPrognoza parametri;

	public CalculPrognozaDomainServiceImpl() {
		this(ParametriPrognoza.implicit());
	}

	@Autowired
	public CalculPrognozaDomainServiceImpl(ParametriPrognoza parametri) {
		this.parametri = parametri;
	}

	@Override
	public List<EstimareZi> estimeaza(Perioada perioada, MetodaPrognoza metoda, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar) {
		return estimeaza(perioada, metoda, istoric, calendar, parametri.getProcentComisionCard(), BigDecimal.ZERO);
	}

	@Override
	public List<EstimareZi> estimeaza(Perioada perioada, MetodaPrognoza metoda, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar, BigDecimal procentComisionCard, BigDecimal marjaEroareMape) {
		if (perioada == null || metoda == null)
			throw new IllegalArgumentException("Perioada si metoda prognozei sunt obligatorii.");

		List<EvenimentCalendar> calendarSigur = calendar == null ? List.of() : calendar;
		if (metoda == MetodaPrognoza.DOAR_OBLIGATII)
			return metodaDoarObligatii(perioada);

		// folosim doar date strict anterioare perioadei (fara scurgere din viitor)
		List<RealizatZilnic> istoricAnterior = (istoric == null ? List.<RealizatZilnic>of() : istoric).stream()
				.filter(r -> r.getData().isBefore(perioada.getInceput()))
				.sorted(Comparator.comparing(RealizatZilnic::getData))
				.toList();

		Map<LocalDate, BigDecimal[]> estimariNumerarSiCard = switch (metoda) {
		case MEDIE_MOBILA -> metodaMedieMobila(perioada, istoricAnterior, calendarSigur);
		case SEZONALITATE -> metodaSezonalitate(perioada, istoricAnterior, calendarSigur);
		case DOAR_OBLIGATII -> throw new IllegalStateException();
		};

		return construiesteEstimariCuIncasari(perioada, istoricAnterior, estimariNumerarSiCard,
				procentComisionCard, marjaEroareMape);
	}

	// Metoda (a): 0 vanzari estimate, 0 incasari din vanzari, interval null
	private List<EstimareZi> metodaDoarObligatii(Perioada perioada) {
		List<EstimareZi> rezultat = new ArrayList<>();
		for (LocalDate zi = perioada.getInceput(); !zi.isAfter(perioada.getSfarsit()); zi = zi.plusDays(1))
			rezultat.add(new EstimareZi(zi, Suma.lei(0), Suma.lei(0), null));
		return rezultat;
	}

	// Metoda (b): media mobila pe ziua saptamanii (ultimele 8 zile similare)
	private Map<LocalDate, BigDecimal[]> metodaMedieMobila(Perioada perioada, List<RealizatZilnic> istoricAnterior,
			List<EvenimentCalendar> calendar) {
		int minSaptamani = parametri.getMinSaptamaniMedieMobila();
		LocalDate pragMinim = perioada.getInceput().minusWeeks(minSaptamani);
		if (istoricAnterior.isEmpty() || istoricAnterior.get(0).getData().isAfter(pragMinim)
				|| numaraSaptamaniDistincte(istoricAnterior) < minSaptamani)
			throw new IstoricInsuficientException(MetodaPrognoza.MEDIE_MOBILA,
					"Istoric insuficient pentru metoda aleasă (minimum " + minSaptamani + " săptămâni)");

		Map<LocalDate, BigDecimal[]> peZi = new HashMap<>();
		for (LocalDate zi = perioada.getInceput(); !zi.isAfter(perioada.getSfarsit()); zi = zi.plusDays(1)) {
			BigDecimal factorCalendar = factorCalendar(zi, calendar);
			if (factorCalendar.signum() == 0) {
				peZi.put(zi, new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
				continue;
			}

			DayOfWeek ziSaptamana = zi.getDayOfWeek();
			List<RealizatZilnic> esantion = istoricAnterior.stream()
					.filter(r -> r.getData().getDayOfWeek() == ziSaptamana)
					.sorted(Comparator.comparing(RealizatZilnic::getData).reversed())
					.limit(minSaptamani)
					.toList();
			if (esantion.isEmpty())
				esantion = istoricAnterior.stream()
						.sorted(Comparator.comparing(RealizatZilnic::getData).reversed())
						.limit(minSaptamani)
						.toList();

			BigDecimal medieCash = medie(esantion.stream().map(r -> r.getVanzariNumerar().getValoare()).toList())
					.multiply(factorCalendar).setScale(2, RoundingMode.HALF_UP);
			BigDecimal medieCard = medie(esantion.stream().map(r -> r.getVanzariCard().getValoare()).toList())
					.multiply(factorCalendar).setScale(2, RoundingMode.HALF_UP);
			peZi.put(zi, new BigDecimal[] { medieCash, medieCard });
		}
		return peZi;
	}

	// Metoda (c): aceeasi perioada din anul precedent, ajustata cu evolutia ultimelor 3 luni
	private Map<LocalDate, BigDecimal[]> metodaSezonalitate(Perioada perioada, List<RealizatZilnic> istoricAnterior,
			List<EvenimentCalendar> calendar) {
		int minLuni = parametri.getMinLuniSezonalitate();
		LocalDate pragMinim = perioada.getInceput().minusMonths(minLuni);
		if (istoricAnterior.isEmpty() || istoricAnterior.get(0).getData().isAfter(pragMinim))
			throw new IstoricInsuficientException(MetodaPrognoza.SEZONALITATE,
					"Istoric insuficient pentru metoda aleasă (minimum " + minLuni + " luni)");

		BigDecimal factorEvolutie = calculeazaFactorEvolutie3Luni(perioada.getInceput(), istoricAnterior);

		Map<LocalDate, RealizatZilnic> indexDupaData = new HashMap<>();
		for (RealizatZilnic r : istoricAnterior)
			indexDupaData.put(r.getData(), r);

		Map<LocalDate, BigDecimal[]> peZi = new HashMap<>();
		for (LocalDate zi = perioada.getInceput(); !zi.isAfter(perioada.getSfarsit()); zi = zi.plusDays(1)) {
			BigDecimal factorCalendar = factorCalendar(zi, calendar);
			if (factorCalendar.signum() == 0) {
				peZi.put(zi, new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
				continue;
			}

			BigDecimal[] bazaAnAnterior = gasesteVanzariAnAnterior(zi, indexDupaData, istoricAnterior);
			BigDecimal factorTotal = factorEvolutie.multiply(factorCalendar);
			BigDecimal cashEst = bazaAnAnterior[0].multiply(factorTotal).setScale(2, RoundingMode.HALF_UP);
			BigDecimal cardEst = bazaAnAnterior[1].multiply(factorTotal).setScale(2, RoundingMode.HALF_UP);
			peZi.put(zi, new BigDecimal[] { cashEst, cardEst });
		}
		return peZi;
	}

	private static BigDecimal calculeazaFactorEvolutie3Luni(LocalDate inceput, List<RealizatZilnic> istoricAnterior) {
		LocalDate startRecent = inceput.minusMonths(3);
		LocalDate startAnTrecut = inceput.minusMonths(15);
		LocalDate endAnTrecut = inceput.minusMonths(12);

		List<BigDecimal> recent = istoricAnterior.stream()
				.filter(r -> !r.getData().isBefore(startRecent) && r.getData().isBefore(inceput))
				.map(r -> r.totalVanzari().getValoare())
				.toList();
		List<BigDecimal> anTrecut = istoricAnterior.stream()
				.filter(r -> !r.getData().isBefore(startAnTrecut) && r.getData().isBefore(endAnTrecut))
				.map(r -> r.totalVanzari().getValoare())
				.toList();

		if (recent.isEmpty() || anTrecut.isEmpty())
			return BigDecimal.ONE;

		BigDecimal medieRecent = medie(recent);
		BigDecimal medieAnTrecut = medie(anTrecut);
		if (medieAnTrecut.signum() <= 0 || medieRecent.signum() <= 0)
			return BigDecimal.ONE;
		return medieRecent.divide(medieAnTrecut, 4, RoundingMode.HALF_UP);
	}

	private static BigDecimal[] gasesteVanzariAnAnterior(LocalDate zi, Map<LocalDate, RealizatZilnic> index,
			List<RealizatZilnic> istoricAnterior) {
		LocalDate acumUnAn = zi.minusYears(1);
		RealizatZilnic exact = index.get(acumUnAn);
		if (exact != null)
			return new BigDecimal[] { exact.getVanzariNumerar().getValoare(), exact.getVanzariCard().getValoare() };

		// fallback: cea mai apropiata zi in fereastra +/- 3 zile cu aceeasi zi a saptamanii, altfel media ferestrei
		List<RealizatZilnic> fereastra = istoricAnterior.stream()
				.filter(r -> !r.getData().isBefore(acumUnAn.minusDays(3)) && !r.getData().isAfter(acumUnAn.plusDays(3)))
				.toList();
		for (RealizatZilnic r : fereastra)
			if (r.getData().getDayOfWeek() == zi.getDayOfWeek())
				return new BigDecimal[] { r.getVanzariNumerar().getValoare(), r.getVanzariCard().getValoare() };

		List<RealizatZilnic> sursa = fereastra.isEmpty() ? istoricAnterior : fereastra;
		BigDecimal cash = medie(sursa.stream().map(r -> r.getVanzariNumerar().getValoare()).toList());
		BigDecimal card = medie(sursa.stream().map(r -> r.getVanzariCard().getValoare()).toList());
		return new BigDecimal[] { cash, card };
	}

	private List<EstimareZi> construiesteEstimariCuIncasari(Perioada perioada, List<RealizatZilnic> istoricAnterior,
			Map<LocalDate, BigDecimal[]> vanzariPeZi, BigDecimal procentComisionCard, BigDecimal marjaEroareMape) {
		BigDecimal comision = procentComisionCard == null ? parametri.getProcentComisionCard() : procentComisionCard;
		BigDecimal factorNetCard = BigDecimal.ONE.subtract(comision.divide(O_SUTA, 6, RoundingMode.HALF_UP));
		if (factorNetCard.signum() < 0)
			factorNetCard = BigDecimal.ZERO;

		Map<LocalDate, BigDecimal> incasariPeZi = new HashMap<>();
		for (LocalDate d = perioada.getInceput(); !d.isAfter(perioada.getSfarsit()); d = d.plusDays(1))
			incasariPeZi.put(d, BigDecimal.ZERO);

		// cardurile din ultimele zile anterioare (ex. vineri/sambata/duminica) care se deconteaza in perioada curenta
		for (RealizatZilnic r : istoricAnterior) {
			LocalDate dataDecontare = urmatoareaZiLucratoare(r.getData());
			if (perioada.contine(dataDecontare)) {
				BigDecimal netCard = r.getVanzariCard().getValoare().multiply(factorNetCard)
						.setScale(2, RoundingMode.HALF_UP);
				incasariPeZi.merge(dataDecontare, netCard, BigDecimal::add);
			}
		}

		// numerarul intra in ziua T; cardul estimat in ziua T intra in T+1 zi lucratoare (minus comision)
		for (LocalDate zi = perioada.getInceput(); !zi.isAfter(perioada.getSfarsit()); zi = zi.plusDays(1)) {
			BigDecimal[] v = vanzariPeZi.get(zi);
			BigDecimal cash = v[0];
			BigDecimal card = v[1];

			incasariPeZi.merge(zi, cash, BigDecimal::add);
			LocalDate ziDecontareCard = urmatoareaZiLucratoare(zi);
			if (perioada.contine(ziDecontareCard)) {
				BigDecimal netCard = card.multiply(factorNetCard).setScale(2, RoundingMode.HALF_UP);
				incasariPeZi.merge(ziDecontareCard, netCard, BigDecimal::add);
			}
		}

		BigDecimal rataMarja = (marjaEroareMape == null || marjaEroareMape.signum() <= 0) ? BigDecimal.ZERO
				: marjaEroareMape.divide(O_SUTA, 6, RoundingMode.HALF_UP);

		List<EstimareZi> estimari = new ArrayList<>();
		for (LocalDate zi = perioada.getInceput(); !zi.isAfter(perioada.getSfarsit()); zi = zi.plusDays(1)) {
			BigDecimal[] v = vanzariPeZi.get(zi);
			Suma totalVanzari = Suma.lei(v[0].add(v[1]));
			Suma incasariNete = Suma.lei(incasariPeZi.get(zi));

			BigDecimal delta = incasariNete.getValoare().multiply(rataMarja).setScale(2, RoundingMode.HALF_UP);
			BigDecimal minVal = incasariNete.getValoare().subtract(delta).max(BigDecimal.ZERO);
			BigDecimal maxVal = incasariNete.getValoare().add(delta);
			IntervalSold interval = new IntervalSold(Suma.lei(minVal), Suma.lei(maxVal));

			estimari.add(new EstimareZi(zi, totalVanzari, incasariNete, interval));
		}
		return estimari;
	}

	@Override
	public BigDecimal calculeazaMape(Prognoza prognoza, List<EvenimentCalendar> calendar) {
		if (prognoza == null || prognoza.getMetoda() == MetodaPrognoza.DOAR_OBLIGATII)
			return null;

		List<ZiPrognozata> zile = prognoza.getZile().stream()
				.sorted(Comparator.comparing(ZiPrognozata::getData))
				.toList();
		List<Suma> prognozate = zile.stream().map(ZiPrognozata::getVanzariEstimate).toList();
		return calculeazaMapeSaptamanal(zile, prognozate, calendar);
	}

	@Override
	public Map<MetodaPrognoza, BigDecimal> calculeazaMapePeMetode(Prognoza prognoza, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar, BigDecimal procentComisionCard) {
		Map<MetodaPrognoza, BigDecimal> rezultat = new EnumMap<>(MetodaPrognoza.class);
		if (prognoza == null)
			return rezultat;

		List<ZiPrognozata> zile = prognoza.getZile().stream()
				.sorted(Comparator.comparing(ZiPrognozata::getData))
				.toList();
		List<EvenimentCalendar> calendarSigur = calendar == null ? List.of() : calendar;

		for (MetodaPrognoza metodaEvaluata : List.of(MetodaPrognoza.MEDIE_MOBILA, MetodaPrognoza.SEZONALITATE)) {
			try {
				List<Suma> vanzariEstimateMetoda;
				if (prognoza.getMetoda() == metodaEvaluata) {
					vanzariEstimateMetoda = zile.stream().map(ZiPrognozata::getVanzariEstimate).toList();
				} else {
					List<EstimareZi> estimari = estimeaza(prognoza.getPerioada(), metodaEvaluata, istoric,
							calendarSigur, procentComisionCard, BigDecimal.ZERO);
					vanzariEstimateMetoda = estimari.stream().map(EstimareZi::vanzari).toList();
				}
				BigDecimal mape = calculeazaMapeSaptamanal(zile, vanzariEstimateMetoda, calendarSigur);
				if (mape != null)
					rezultat.put(metodaEvaluata, mape);
			} catch (IstoricInsuficientException ignorat) {
				// metoda nu are istoric suficient pentru aceasta perioada -> nu intra in comparatie
			}
		}
		return rezultat;
	}

	@Override
	public Optional<MetodaPrognoza> recomandaMetoda(List<Prognoza> prognozeInchise) {
		if (prognozeInchise == null)
			return Optional.empty();
		List<Prognoza> inchise = prognozeInchise.stream()
				.filter(p -> p.getStare() == StarePrognoza.INCHISA)
				.toList();
		if (inchise.size() < parametri.getMinPerioadeInchiseRecomandare())
			return Optional.empty();

		BigDecimal medieMobilaMape = medieMape(inchise, MetodaPrognoza.MEDIE_MOBILA);
		BigDecimal sezonalitateMape = medieMape(inchise, MetodaPrognoza.SEZONALITATE);

		if (medieMobilaMape == null && sezonalitateMape == null)
			return Optional.empty();
		if (medieMobilaMape == null)
			return Optional.of(MetodaPrognoza.SEZONALITATE);
		if (sezonalitateMape == null)
			return Optional.of(MetodaPrognoza.MEDIE_MOBILA);
		return sezonalitateMape.compareTo(medieMobilaMape) < 0
				? Optional.of(MetodaPrognoza.SEZONALITATE)
				: Optional.of(MetodaPrognoza.MEDIE_MOBILA);
	}

	private static BigDecimal medieMape(List<Prognoza> inchise, MetodaPrognoza metoda) {
		List<BigDecimal> valori = inchise.stream()
				.map(p -> p.getMapePentruMetoda(metoda))
				.filter(v -> v != null)
				.toList();
		if (valori.isEmpty())
			return null;
		return medie(valori).setScale(2, RoundingMode.HALF_UP);
	}

	/*
	 * CU4 pasii 2-3 & Exceptie 1:
	 * - grupare in saptamani de 7 zile; o saptamana incompleta de la sfarsit se adauga la cea dinainte;
	 * - zilele cu mallul inchis nu intra in totalurile saptamanale; o saptamana fara zile deschise se exclude;
	 * - MAPE = media valorilor (|realizat - prognozat| / realizat * 100) pe saptamani.
	 */
	private BigDecimal calculeazaMapeSaptamanal(List<ZiPrognozata> zile, List<Suma> vanzariPrognozate,
			List<EvenimentCalendar> calendar) {
		if (zile.isEmpty() || zile.size() != vanzariPrognozate.size())
			return null;

		List<List<Integer>> blocuri = new ArrayList<>();
		for (int i = 0; i < zile.size(); i += ZILE_IN_SAPTAMANA) {
			List<Integer> bloc = new ArrayList<>();
			for (int j = i; j < Math.min(i + ZILE_IN_SAPTAMANA, zile.size()); j++)
				bloc.add(j);
			blocuri.add(bloc);
		}
		if (blocuri.size() > 1 && blocuri.get(blocuri.size() - 1).size() < ZILE_IN_SAPTAMANA) {
			List<Integer> ultim = blocuri.remove(blocuri.size() - 1);
			blocuri.get(blocuri.size() - 1).addAll(ultim);
		}

		List<BigDecimal> eroriSaptamanale = new ArrayList<>();
		for (List<Integer> bloc : blocuri) {
			BigDecimal sumRealizat = BigDecimal.ZERO;
			BigDecimal sumPrognozat = BigDecimal.ZERO;
			int zileDeschise = 0;

			for (int idx : bloc) {
				ZiPrognozata zi = zile.get(idx);
				if (esteMallInchis(zi.getData(), calendar) || zi.getVanzariRealizate() == null)
					continue;
				zileDeschise++;
				sumRealizat = sumRealizat.add(zi.getVanzariRealizate().getValoare());
				sumPrognozat = sumPrognozat.add(vanzariPrognozate.get(idx).getValoare());
			}

			if (zileDeschise == 0 || sumRealizat.signum() <= 0)
				continue;

			BigDecimal eroare = sumRealizat.subtract(sumPrognozat).abs()
					.multiply(O_SUTA)
					.divide(sumRealizat, 6, RoundingMode.HALF_UP);
			eroriSaptamanale.add(eroare);
		}

		if (eroriSaptamanale.isEmpty())
			return null;
		return medie(eroriSaptamanale).setScale(2, RoundingMode.HALF_UP);
	}

	private BigDecimal factorCalendar(LocalDate zi, List<EvenimentCalendar> calendar) {
		BigDecimal factor = BigDecimal.ONE;
		for (EvenimentCalendar ev : calendar) {
			if (!ev.afecteaza(zi))
				continue;
			switch (ev.getTip()) {
			case MALL_INCHIS -> {
				return BigDecimal.ZERO;
			}
			case PROGRAM_REDUS -> factor = factor.multiply(parametri.getFactorProgramRedus());
			case PROGRAM_PRELUNGIT -> factor = factor.multiply(parametri.getFactorProgramPrelungit());
			case CAMPANIE -> factor = factor.multiply(parametri.getFactorCampanie());
			}
		}
		return factor;
	}

	private static boolean esteMallInchis(LocalDate zi, List<EvenimentCalendar> calendar) {
		return calendar != null && calendar.stream()
				.anyMatch(ev -> ev.getTip() == TipEveniment.MALL_INCHIS && ev.afecteaza(zi));
	}

	public static LocalDate urmatoareaZiLucratoare(LocalDate data) {
		LocalDate d = data.plusDays(1);
		while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY)
			d = d.plusDays(1);
		return d;
	}

	private static int numaraSaptamaniDistincte(List<RealizatZilnic> inregistrari) {
		Set<String> saptamani = new HashSet<>();
		for (RealizatZilnic r : inregistrari) {
			LocalDate d = r.getData();
			saptamani.add(d.get(IsoFields.WEEK_BASED_YEAR) + "-" + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
		}
		return saptamani.size();
	}

	private static BigDecimal medie(List<BigDecimal> valori) {
		if (valori.isEmpty())
			return BigDecimal.ZERO;
		BigDecimal suma = BigDecimal.ZERO;
		for (BigDecimal v : valori)
			suma = suma.add(v);
		return suma.divide(BigDecimal.valueOf(valori.size()), 6, RoundingMode.HALF_UP);
	}
}

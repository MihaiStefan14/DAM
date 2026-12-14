package org.vivias.domain.services;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.ObligatieFiscala;
import org.vivias.domain.plati.StatPlata;
import org.vivias.domain.plati.TipObligatie;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IObligatieFiscalaRepository;
import org.vivias.infrastructure.IStatPlataRepository;

// Serviciu de domeniu care unifica facturile, obligatiile fiscale si salariile in scadente, muta weekendul pe luni si converteste EUR.
@Service
public class ScadentarDomainServiceImpl implements IScadentarDomainService {

	private final IFacturaFurnizorRepository facturaRepository;
	private final IObligatieFiscalaRepository obligatieRepository;
	private final IStatPlataRepository statPlataRepository;

	public ScadentarDomainServiceImpl(
			IFacturaFurnizorRepository facturaRepository,
			IObligatieFiscalaRepository obligatieRepository,
			IStatPlataRepository statPlataRepository) {
		this.facturaRepository = facturaRepository;
		this.obligatieRepository = obligatieRepository;
		this.statPlataRepository = statPlataRepository;
	}

	@Override
	public List<Scadenta> listaScadente(Perioada perioada) {
		return listaScadente(perioada, null);
	}

	@Override
	public List<Scadenta> listaScadente(Perioada perioada, CursBNR cursEur) {
		if (perioada == null)
			throw new IllegalArgumentException("Perioada scadentarului este obligatorie.");

		List<Scadenta> scadente = new ArrayList<>();
		LocalDate cautaIncepandCu = perioada.getInceput().minusDays(2); // prinde sambata/duminica mutate luni

		for (FacturaFurnizor factura : facturaRepository.findNeachitateCuScadentaIntre(cautaIncepandCu,
				perioada.getSfarsit())) {
			LocalDate dataEfectiva = mutaDinWeekendPeLuni(factura.getScadenta());
			if (perioada.contine(dataEfectiva)) {
				Suma sumaInLei = convertesteInLei(factura.getSuma(), cursEur);
				scadente.add(new Scadenta(factura.getIdFactura(), TipScadenta.FACTURA, sumaInLei, dataEfectiva));
			}
		}

		for (ObligatieFiscala obligatie : obligatieRepository
				.findByScadentaBetweenOrderByScadentaAsc(cautaIncepandCu, perioada.getSfarsit())) {
			LocalDate dataEfectiva = mutaDinWeekendPeLuni(obligatie.getScadenta());
			if (perioada.contine(dataEfectiva)) {
				Suma sumaInLei = convertesteInLei(obligatie.getSuma(), cursEur);
				scadente.add(new Scadenta(null, mapeazaTipObligatie(obligatie.getTip()), sumaInLei, dataEfectiva));
			}
		}

		// Statul de plata al unei luni se plateste pe 10 ale lunii urmatoare (mutat luni daca e weekend)
		YearMonth lunaStart = YearMonth.from(perioada.getInceput()).minusMonths(1);
		YearMonth lunaEnd = YearMonth.from(perioada.getSfarsit());
		for (YearMonth ym = lunaStart; !ym.isAfter(lunaEnd); ym = ym.plusMonths(1)) {
			LocalDate dataPlataSalarii = mutaDinWeekendPeLuni(ym.plusMonths(1).atDay(10));
			if (perioada.contine(dataPlataSalarii)) {
				StatPlata stat = statPlataRepository.findByLuna(ym);
				if (stat != null && stat.totalNet().semn() > 0)
					scadente.add(new Scadenta(null, TipScadenta.SALARII, stat.totalNet(), dataPlataSalarii));
			}
		}

		scadente.sort(Comparator.comparing(Scadenta::data));
		return scadente;
	}

	private static LocalDate mutaDinWeekendPeLuni(LocalDate data) {
		if (data.getDayOfWeek() == DayOfWeek.SATURDAY)
			return data.plusDays(2);
		if (data.getDayOfWeek() == DayOfWeek.SUNDAY)
			return data.plusDays(1);
		return data;
	}

	private static Suma convertesteInLei(Suma suma, CursBNR cursEur) {
		if (suma.getMoneda() == Moneda.RON)
			return suma;
		if (cursEur == null)
			throw new IllegalStateException("Lipseste cursul BNR pentru conversia din " + suma.getMoneda() + ".");
		return cursEur.converteste(suma);
	}

	private static TipScadenta mapeazaTipObligatie(TipObligatie tip) {
		return switch (tip) {
		case D112 -> TipScadenta.D112;
		case TVA -> TipScadenta.TVA;
		case IMPOZIT_MICRO -> TipScadenta.IMPOZIT_MICRO;
		};
	}
}

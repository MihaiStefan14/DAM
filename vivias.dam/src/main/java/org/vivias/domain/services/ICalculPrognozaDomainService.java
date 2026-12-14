package org.vivias.domain.services;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.EvenimentCalendar;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.shared.Perioada;

/**
 * Domain Service (APOO, Figura 6.a - Core Domain): calculeaza estimarile zilnice
 * de vanzari si incasari (cash in T, card in T+1 zi lucratoare minus comision)
 * pentru cele trei metode (DoarObligatii, MedieMobila, Sezonalitate),
 * calculeaza eroarea medie procentuala pe totaluri saptamanale (MAPE) si recomanda
 * metoda cu acuratetea cea mai buna dupa cel putin 3 perioade inchise.
 */
public interface ICalculPrognozaDomainService {

	List<EstimareZi> estimeaza(Perioada perioada, MetodaPrognoza metoda, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar);

	List<EstimareZi> estimeaza(Perioada perioada, MetodaPrognoza metoda, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar, BigDecimal procentComisionCard, BigDecimal marjaEroareMape);

	BigDecimal calculeazaMape(Prognoza prognoza, List<EvenimentCalendar> calendar);

	Map<MetodaPrognoza, BigDecimal> calculeazaMapePeMetode(Prognoza prognoza, List<RealizatZilnic> istoric,
			List<EvenimentCalendar> calendar, BigDecimal procentComisionCard);

	Optional<MetodaPrognoza> recomandaMetoda(List<Prognoza> prognozeInchise);
}

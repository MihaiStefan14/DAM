package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.application.services.IPrognozaBusinessWorkflowService;
import org.vivias.domain.plati.CursBNR;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.IBAN;
import org.vivias.domain.plati.ObligatieFiscala;
import org.vivias.domain.plati.StatPlata;
import org.vivias.domain.plati.TipObligatie;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.PragAbatere;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.prognoza.TipScadenta;
import org.vivias.domain.services.IScadentarDomainService;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IFacturaFurnizorRepository;
import org.vivias.infrastructure.IObligatieFiscalaRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;
import org.vivias.infrastructure.IStatPlataRepository;

/*
 * Teste de integrare pentru Core Domain Prognoza (CU1-CU4) si ScadentarService.
 */
@SpringBootTest
@Transactional
public class Test3_PrognozaWorkflowAndScadentar {

	private static final String IBAN_VALID = "RO49AAAA1B31007593840000";

	@Autowired private IPrognozaBusinessWorkflowService prognozaService;
	@Autowired private IScadentarDomainService scadentarService;
	@Autowired private IPrognozaRepository prognozaRepository;
	@Autowired private IRealizatZilnicRepository realizatRepository;
	@Autowired private IFacturaFurnizorRepository facturaRepository;
	@Autowired private IObligatieFiscalaRepository obligatieRepository;
	@Autowired private IStatPlataRepository statPlataRepository;

	private void seedIstoricMedieMobila(LocalDate panaLa, long card, long numerar) {
		for (LocalDate d = panaLa.minusWeeks(9); !d.isAfter(panaLa); d = d.plusDays(1)) {
			realizatRepository.save(new RealizatZilnic(d, Suma.lei(card), Suma.lei(numerar), SursaRealizat.IMPORT, null));
		}
	}

	// Scadentarul unifica factura EUR (mutata din weekend pe luni + curs BNR), TVA si salariile din StatPlata.
	@Test
	void scadentar_mutaWeekendPeLuniSiConvertesteEur() {
		facturaRepository.save(new FacturaFurnizor(20L, "F-EUR", LocalDate.of(2035, 7, 15),
				LocalDate.of(2035, 8, 11), Suma.euro("100"))); // sambata -> luni 2035-08-13
		obligatieRepository.save(new ObligatieFiscala(TipObligatie.TVA,
				new Perioada(LocalDate.of(2035, 7, 1), LocalDate.of(2035, 7, 31)),
				Suma.lei(800), LocalDate.of(2035, 8, 14)));
		StatPlata stat = new StatPlata(YearMonth.of(2035, 7));
		stat.adaugaLinie(1L, Suma.lei(4000), new IBAN(IBAN_VALID));
		statPlataRepository.save(stat);

		List<Scadenta> scadente = scadentarService.listaScadente(
				new Perioada(LocalDate.of(2035, 8, 9), LocalDate.of(2035, 8, 15)),
				new CursBNR(Moneda.EUR, new BigDecimal("5.00"), LocalDate.of(2035, 8, 13)));
		assertEquals(3, scadente.size());
		assertEquals(LocalDate.of(2035, 8, 13), scadente.get(1).data());
		assertEquals(Suma.lei(500), scadente.get(1).suma());
	}

	// Regula "o singura prognoza activa pe aceleasi zile" respinge aprobarea unei prognoze suprapuse.
	@Test
	void aproba_refuzaSuprapunereCuPrognozaActiva() {
		LocalDate start = LocalDate.of(2036, 6, 2);
		Long id1 = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000), List.of());
		Long id2 = prognozaService.genereazaPrognoza(new Perioada(start.plusDays(3), start.plusDays(9)),
				MetodaPrognoza.DOAR_OBLIGATII, Suma.lei(5000), Suma.lei(1000), List.of());
		assertEquals(StarePrognoza.APROBATA, prognozaService.aprobaPrognoza(id1, List.of()));
		assertThrows(IllegalStateException.class, () -> prognozaService.aprobaPrognoza(id2, List.of()));
	}

	// Primirea de doua ori a aceluiasi eventSursaId pastreaza prima valoare (idempotenta).
	@Test
	void monitorizeazaRealizat_esteIdempotentPeEventSursaId() {
		LocalDate start = LocalDate.of(2036, 12, 1);
		seedIstoricMedieMobila(start.minusDays(1), 500, 500);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());

		UUID evId = UUID.randomUUID();
		prognozaService.monitorizeazaRealizat(start, Suma.lei(100), Suma.lei(100), Suma.lei(2000), Suma.lei(4000), evId);
		prognozaService.monitorizeazaRealizat(start, Suma.lei(9999), Suma.lei(9999), Suma.lei(2000), Suma.lei(4000), evId);
		assertEquals(Suma.lei(200), prognozaService.getPrognoza(id).getZile().get(0).getVanzariRealizate());
	}

	// La inchidere (CU4), calculeaza MAPE si recomanda metoda optima dupa 3 perioade inchise.
	@Test
	void inchide_calculeazaMapeSiRecomandaMetodaDupa3Perioade() {
		for (int idx = 0; idx < 2; idx++) {
			LocalDate s = LocalDate.of(2037, 2 + idx, 2);
			Perioada p = new Perioada(s, s.plusDays(6));
			var est = p.getInceput().datesUntil(p.getSfarsit().plusDays(1))
					.map(d -> new EstimareZi(d, Suma.lei(1000), Suma.lei(1000), null)).toList();
			Prognoza pr = Prognoza.creeaza(p, MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), est, List.of());
			pr.aproba(List.of());
			pr.inregistreazaRealizat(s.plusDays(6), Suma.lei(1000), Suma.lei(6000), false, PragAbatere.implicit());
			pr.inchide(Map.of(MetodaPrognoza.MEDIE_MOBILA, new BigDecimal("7.00"),
					MetodaPrognoza.SEZONALITATE, new BigDecimal("12.00")));
			prognozaRepository.save(pr);
		}
		LocalDate start = LocalDate.of(2037, 5, 4);
		seedIstoricMedieMobila(start.minusDays(1), 0, 900);
		Long id = prognozaService.genereazaPrognoza(new Perioada(start, start.plusDays(6)),
				MetodaPrognoza.MEDIE_MOBILA, Suma.lei(5000), Suma.lei(1000), List.of());
		prognozaService.aprobaPrognoza(id, List.of());
		for (int i = 0; i < 7; i++) {
			prognozaService.monitorizeazaRealizat(start.plusDays(i), Suma.lei(0), Suma.lei(1000),
					Suma.lei(6000), Suma.lei(0), null);
		}
		assertEquals(Optional.of(MetodaPrognoza.MEDIE_MOBILA), prognozaService.inchidePrognoza(id));
		assertEquals(new BigDecimal("10.00"), prognozaService.getPrognoza(id).getMape());
	}
}

package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.services.IRegistruCasaDomainService;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * DOMAIN Service Tests (Strategy: Simple-Facade).
 * Fiecare @Test isi creeaza propriul registru intr-o tranzactie cu rollback (fara ID-uri hardcodate).
 */
@SpringBootTest
@Transactional
public class Test1_SimpleDomainService {

	@Autowired @Qualifier("RegistruCasaDomainService")
	private IRegistruCasaDomainService service;

	@Autowired
	private IRegistruCasaRepository repository;

	private RegistruCasa registruCuDouaOperatiuni(LocalDate data) {
		RegistruCasa r = new RegistruCasa(null, data, Suma.lei(800));
		r.ataseazaRaportZ(new RaportZ(1, Suma.lei(120), Suma.lei(250)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Dispozitie de plata nr. 1");
		return repository.save(r);
	}

	@Test
	void getNumarOperatiuni_dupaIdRegistru_numaraOperatiunileDinBazaDeDate() {
		RegistruCasa salvat = registruCuDouaOperatiuni(LocalDate.of(2030, 1, 10));
		assertEquals(2, service.getNumarOperatiuni(salvat.getIdRegistru()));
	}

	@Test
	void getNumarOperatiuni_peAgregat_intoarceNumarulTotalDeOperatiuni() {
		RegistruCasa r = new RegistruCasa(null, LocalDate.of(2030, 1, 11), Suma.lei(800));
		r.ataseazaRaportZ(new RaportZ(1, Suma.lei(0), Suma.lei(250)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Disp 1");
		r.inregistreazaOperatiune(TipOperatiune.DEPUNERE, Suma.lei(100), "Foaie varsamant 1");

		assertEquals(3, service.getNumarOperatiuni(r));
	}

	@Test
	void getOperatii_dupaTip_filtreazaCorect() {
		RegistruCasa r = new RegistruCasa(null, LocalDate.of(2030, 1, 12), Suma.lei(800));
		r.ataseazaRaportZ(new RaportZ(1, Suma.lei(0), Suma.lei(250)));
		r.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Disp 1");

		assertEquals(1, service.getOperatii(r, TipOperatiune.AVANS).size());
		assertEquals(1, service.getOperatii(r, TipOperatiune.INCASARE_NUMERAR).size());
		assertEquals(0, service.getOperatii(r, TipOperatiune.PLATA_FURNIZOR).size());
	}
}

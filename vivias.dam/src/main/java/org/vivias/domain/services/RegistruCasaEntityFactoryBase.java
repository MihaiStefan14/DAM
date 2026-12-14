package org.vivias.domain.services;

import java.time.LocalDate;
import java.util.logging.Logger;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.vivias.domain.casierie.PlafoaneNumerar;
import org.vivias.domain.casierie.RaportZ;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.TipOperatiune;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IRegistruCasaRepository;

// Aggregate Entity Factory (SDI Bean Component)
@Component("RegistruCasaEntityFactoryBase")
@Scope("singleton")
public class RegistruCasaEntityFactoryBase implements IRegistruCasaEntityFactory {

	private static final Logger logger = Logger.getLogger(RegistruCasaEntityFactoryBase.class.getName());

	private IRegistruCasaRepository entityRepository;
	private final PlafoaneNumerar plafoane;

	@Autowired
	public RegistruCasaEntityFactoryBase(IRegistruCasaRepository entityRepository, PlafoaneNumerar plafoane) {
		this.entityRepository = entityRepository;
		this.plafoane = plafoane;
		logger.info(">>> BEAN: RegistruCasaEntityFactoryBase instantiated!");
	}

	@Override
	public void setRegistruCasaRepository(IRegistruCasaRepository repository) {
		this.entityRepository = repository;
	}

	@Override
	public RegistruCasa buildRegistruCasa(LocalDate data, Suma soldDeschidere) {
		// idRegistru se genereaza la salvare (@GeneratedValue)
		return new RegistruCasa(null, data, soldDeschidere);
	}

	@PostConstruct
	@Override
	public void initDomainServiceEntities() {
		logger.info(">> PostConstruct :: initDomainServiceEntities");
		// datele initiale se scriu o singura data, cand baza de date e goala
		if (entityRepository.count() > 0)
			return;

		// Ziua de ieri, INCHISA: 800 + 250 (numerar din raport Z) - 50 (avans) = 1000.
		// Cardul (120) apare in raportul Z, dar nu intra in casa.
		RegistruCasa ieri = buildRegistruCasa(LocalDate.now().minusDays(1), Suma.lei(800));
		ieri.ataseazaRaportZ(new RaportZ(1, Suma.lei(120), Suma.lei(250)));
		ieri.inregistreazaOperatiune(TipOperatiune.AVANS, Suma.lei(50), "Dispozitie de plata nr. 1");
		ieri.incepeInchiderea();
		ieri.introduceSoldFaptic(Suma.lei(1000));
		ieri.inchide(plafoane);
		ieri = entityRepository.save(ieri);

		// Ziua de azi, DESCHISA, cu soldul de deschidere = soldul final de ieri.
		// Seed identic cu scenariul Gherkin din User Story 5 (DAM Sprint 1):
		// sold 1000, incasari 500, plati 300 -> sold scriptic 1200
		RegistruCasa azi = buildRegistruCasa(LocalDate.now(), ieri.getSoldFaptic());
		azi.ataseazaRaportZ(new RaportZ(2, Suma.lei(300), Suma.lei(500)));
		azi.inregistreazaOperatiune(TipOperatiune.PLATA_FURNIZOR, Suma.lei(300), "Dispozitie de plata nr. 2", 98L, null);
		entityRepository.save(azi);

		logger.info(">> EntityRepository registru.count :: " + entityRepository.count());
	}
}

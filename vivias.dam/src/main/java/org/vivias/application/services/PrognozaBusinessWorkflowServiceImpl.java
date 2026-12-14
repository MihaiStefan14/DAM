package org.vivias.application.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vivias.domain.casierie.ZiCasaInchisaEvent;
import org.vivias.domain.prognoza.AbatereDepasitaEvent;
import org.vivias.domain.prognoza.EstimareZi;
import org.vivias.domain.prognoza.EvenimentCalendar;
import org.vivias.domain.prognoza.MetodaPrognoza;
import org.vivias.domain.prognoza.ParametriPrognoza;
import org.vivias.domain.prognoza.Prognoza;
import org.vivias.domain.prognoza.PrognozaInvalidataEvent;
import org.vivias.domain.prognoza.RealizatZilnic;
import org.vivias.domain.prognoza.Scadenta;
import org.vivias.domain.prognoza.StarePrognoza;
import org.vivias.domain.prognoza.SursaRealizat;
import org.vivias.domain.services.ICalculPrognozaDomainService;
import org.vivias.domain.services.IScadentarDomainService;
import org.vivias.domain.shared.EvenimentDomeniu;
import org.vivias.domain.shared.Perioada;
import org.vivias.domain.shared.Suma;
import org.vivias.infrastructure.IEvenimentCalendarRepository;
import org.vivias.infrastructure.IPrognozaRepository;
import org.vivias.infrastructure.IRealizatZilnicRepository;

// Serviciu tranzactional de aplicatie pentru Prognoza (CU1-CU4): generare, aprobare, realizat idempotent si MAPE.
@Service
@Transactional
public class PrognozaBusinessWorkflowServiceImpl implements IPrognozaBusinessWorkflowService {

	private final IPrognozaRepository prognozaRepository;
	private final IRealizatZilnicRepository realizatRepository;
	private final IEvenimentCalendarRepository calendarRepository;
	private final ICalculPrognozaDomainService calculPrognozaService;
	private final IScadentarDomainService scadentarService;
	private final ParametriPrognoza parametri;
	private final ApplicationEventPublisher eventPublisher;

	public PrognozaBusinessWorkflowServiceImpl(
			IPrognozaRepository prognozaRepository,
			IRealizatZilnicRepository realizatRepository,
			IEvenimentCalendarRepository calendarRepository,
			ICalculPrognozaDomainService calculPrognozaService,
			IScadentarDomainService scadentarService,
			ParametriPrognoza parametri,
			ApplicationEventPublisher eventPublisher) {
		this.prognozaRepository = prognozaRepository;
		this.realizatRepository = realizatRepository;
		this.calendarRepository = calendarRepository;
		this.calculPrognozaService = calculPrognozaService;
		this.scadentarService = scadentarService;
		this.parametri = parametri;
		this.eventPublisher = eventPublisher;
	}

	// CU1: genereaza prognoza (preia scadentarul din contextul Plati)
	@Override
	public Long genereazaPrognoza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim) {
		List<Scadenta> scadente = scadentarService.listaScadente(perioada);
		return genereazaPrognoza(perioada, metoda, soldInitial, soldMinim, scadente);
	}

	@Override
	public Long genereazaPrognoza(Perioada perioada, MetodaPrognoza metoda, Suma soldInitial, Suma soldMinim,
			List<Scadenta> scadente) {
		List<RealizatZilnic> istoric = realizatRepository.findByDataBeforeOrderByDataAsc(perioada.getInceput());
		List<EvenimentCalendar> calendar = calendarRepository.findInPerioada(perioada.getInceput(),
				perioada.getSfarsit());
		BigDecimal marjaMape = calculeazaMarjaIstorica(metoda);

		List<EstimareZi> estimari = calculPrognozaService.estimeaza(perioada, metoda, istoric, calendar,
				parametri.getProcentComisionCard(), marjaMape);
		Prognoza prognoza = Prognoza.creeaza(perioada, metoda, soldInitial, soldMinim, estimari, scadente);
		prognoza = prognozaRepository.save(prognoza);
		return prognoza.getIdPrognoza();
	}

	// CU1 alternativa 1: schimbarea metodei cat prognoza este inca CIORNA
	@Override
	public void schimbaMetoda(Long idPrognoza, MetodaPrognoza metodaNoua) {
		Prognoza prognoza = getPrognoza(idPrognoza);
		Perioada perioada = prognoza.getPerioada();
		List<RealizatZilnic> istoric = realizatRepository.findByDataBeforeOrderByDataAsc(perioada.getInceput());
		List<EvenimentCalendar> calendar = calendarRepository.findInPerioada(perioada.getInceput(),
				perioada.getSfarsit());
		BigDecimal marjaMape = calculeazaMarjaIstorica(metodaNoua);

		List<EstimareZi> estimari = calculPrognozaService.estimeaza(perioada, metodaNoua, istoric, calendar,
				parametri.getProcentComisionCard(), marjaMape);
		prognoza.schimbaMetoda(metodaNoua, estimari);
		prognozaRepository.save(prognoza);
	}

	// CU2: aprobare cu verificarea regulii "o singura prognoza activa pe aceleasi zile"
	@Override
	public StarePrognoza aprobaPrognoza(Long idPrognoza) {
		Prognoza prognoza = getPrognoza(idPrognoza);
		List<Scadenta> scadente = scadentarService.listaScadente(prognoza.getPerioada());
		return aprobaPrognoza(idPrognoza, scadente);
	}

	@Override
	public StarePrognoza aprobaPrognoza(Long idPrognoza, List<Scadenta> scadente) {
		Prognoza prognoza = getPrognoza(idPrognoza);
		Perioada p = prognoza.getPerioada();
		boolean existaSuprapunere = prognozaRepository.findActiveSuprapuse(p.getInceput(), p.getSfarsit()).stream()
				.anyMatch(alta -> !alta.getIdPrognoza().equals(prognoza.getIdPrognoza()));
		if (existaSuprapunere)
			throw new IllegalStateException("Există deja o prognoză activă pe această perioadă");

		List<EvenimentDomeniu> evenimente = prognoza.aproba(scadente);
		prognozaRepository.save(prognoza);
		evenimente.forEach(eventPublisher::publishEvent);
		return prognoza.getStare();
	}

	// CU3: monitorizare zilnica (idempotenta dupa eventSursaId)
	@Override
	public Optional<AbatereDepasitaEvent> monitorizeazaRealizat(ZiCasaInchisaEvent event, Suma soldBanca) {
		return monitorizeazaRealizat(event.getData(), event.getVanzariCard(), event.getVanzariNumerar(),
				event.getSoldCasa(), soldBanca, event.getEventId());
	}

	@Override
	public Optional<AbatereDepasitaEvent> monitorizeazaRealizat(LocalDate data, Suma vanzariCard, Suma vanzariNumerar,
			Suma soldCasa, Suma soldBanca, UUID eventSursaId) {
		if (eventSursaId != null && realizatRepository.existsByEventSursaId(eventSursaId))
			return Optional.empty();

		RealizatZilnic existent = realizatRepository.findByData(data);
		if (existent == null) {
			RealizatZilnic nou = new RealizatZilnic(data, vanzariCard, vanzariNumerar,
					SursaRealizat.RAPORT_Z, eventSursaId);
			if (soldCasa != null)
				nou.inregistreazaSoldCasa(soldCasa);
			if (soldBanca != null)
				nou.inregistreazaSoldBanca(soldBanca);
			realizatRepository.save(nou);
		} else {
			if (soldCasa != null)
				existent.inregistreazaSoldCasa(soldCasa);
			if (soldBanca != null)
				existent.inregistreazaSoldBanca(soldBanca);
			realizatRepository.save(existent);
		}

		Suma vanzariTotale = vanzariCard.aduna(vanzariNumerar);
		boolean incompleta = (soldBanca == null);
		Suma soldTotal = (soldBanca == null) ? soldCasa : soldCasa.aduna(soldBanca);

		Optional<AbatereDepasitaEvent> primaAlerta = Optional.empty();
		for (Prognoza activa : prognozaRepository.findActiveSuprapuse(data, data)) {
			Optional<AbatereDepasitaEvent> alerta = activa.inregistreazaRealizat(data, vanzariTotale, soldTotal,
					incompleta, parametri.getPragAbatere());
			prognozaRepository.save(activa);
			if (alerta.isPresent()) {
				eventPublisher.publishEvent(alerta.get());
				if (primaAlerta.isEmpty())
					primaAlerta = alerta;
			}
		}
		return primaAlerta;
	}

	// Invalidare prognoza (APOO CU3 alternativa 2)
	@Override
	public StarePrognoza invalideazaPrognoza(Long idPrognoza, String motiv) {
		Prognoza prognoza = getPrognoza(idPrognoza);
		PrognozaInvalidataEvent event = prognoza.invalideaza(motiv);
		prognozaRepository.save(prognoza);
		eventPublisher.publishEvent(event);
		return prognoza.getStare();
	}

	// CU4: inchide prognoza, calculeaza MAPE pentru toate metodele si recomanda metoda optima
	@Override
	public Optional<MetodaPrognoza> inchidePrognoza(Long idPrognoza) {
		Prognoza prognoza = getPrognoza(idPrognoza);
		Perioada p = prognoza.getPerioada();
		List<RealizatZilnic> istoric = realizatRepository.findByDataBeforeOrderByDataAsc(p.getInceput());
		List<EvenimentCalendar> calendar = calendarRepository.findInPerioada(p.getInceput(), p.getSfarsit());

		Map<MetodaPrognoza, BigDecimal> mapePeMetode = calculPrognozaService.calculeazaMapePeMetode(
				prognoza, istoric, calendar, parametri.getProcentComisionCard());
		prognoza.inchide(mapePeMetode);
		prognozaRepository.save(prognoza);

		List<Prognoza> inchise = prognozaRepository.findByStare(StarePrognoza.INCHISA);
		return calculPrognozaService.recomandaMetoda(inchise);
	}

	@Override
	@Transactional(readOnly = true)
	public Prognoza getPrognoza(Long idPrognoza) {
		return prognozaRepository.findById(idPrognoza)
				.orElseThrow(() -> new IllegalArgumentException("Prognoza " + idPrognoza + " nu exista!"));
	}

	private BigDecimal calculeazaMarjaIstorica(MetodaPrognoza metoda) {
		if (metoda == MetodaPrognoza.DOAR_OBLIGATII)
			return BigDecimal.ZERO;
		List<BigDecimal> mapes = prognozaRepository.findByStare(StarePrognoza.INCHISA).stream()
				.map(p -> p.getMapePentruMetoda(metoda))
				.filter(m -> m != null)
				.toList();
		if (mapes.isEmpty())
			return BigDecimal.ZERO;
		BigDecimal sum = BigDecimal.ZERO;
		for (BigDecimal m : mapes)
			sum = sum.add(m);
		return sum.divide(BigDecimal.valueOf(mapes.size()), 2, RoundingMode.HALF_UP);
	}
}

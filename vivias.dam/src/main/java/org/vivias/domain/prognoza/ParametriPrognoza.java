package org.vivias.domain.prognoza;

import java.math.BigDecimal;

/**
 * Value Object: parametrii configurabili ai modulului de prognoza
 * (comision card, factori calendar, prag de abatere, cerinte minime de istoric).
 * Definit ca bean in AppScanConfig, nu valori hardcodate in logica de domeniu.
 */
public final class ParametriPrognoza {

	private final BigDecimal procentComisionCard;
	private final BigDecimal factorProgramRedus;
	private final BigDecimal factorProgramPrelungit;
	private final BigDecimal factorCampanie;
	private final PragAbatere pragAbatere;
	private final int minSaptamaniMedieMobila;
	private final int minLuniSezonalitate;
	private final int minPerioadeInchiseRecomandare;

	public ParametriPrognoza(BigDecimal procentComisionCard, BigDecimal factorProgramRedus,
			BigDecimal factorProgramPrelungit, BigDecimal factorCampanie, PragAbatere pragAbatere,
			int minSaptamaniMedieMobila, int minLuniSezonalitate, int minPerioadeInchiseRecomandare) {
		this.procentComisionCard = procentComisionCard;
		this.factorProgramRedus = factorProgramRedus;
		this.factorProgramPrelungit = factorProgramPrelungit;
		this.factorCampanie = factorCampanie;
		this.pragAbatere = pragAbatere;
		this.minSaptamaniMedieMobila = minSaptamaniMedieMobila;
		this.minLuniSezonalitate = minLuniSezonalitate;
		this.minPerioadeInchiseRecomandare = minPerioadeInchiseRecomandare;
	}

	public static ParametriPrognoza implicit() {
		return new ParametriPrognoza(
				new BigDecimal("1.50"),
				new BigDecimal("0.70"),
				new BigDecimal("1.15"),
				new BigDecimal("1.30"),
				PragAbatere.implicit(),
				8,
				15,
				3);
	}

	public BigDecimal getProcentComisionCard() {
		return procentComisionCard;
	}

	public BigDecimal getFactorProgramRedus() {
		return factorProgramRedus;
	}

	public BigDecimal getFactorProgramPrelungit() {
		return factorProgramPrelungit;
	}

	public BigDecimal getFactorCampanie() {
		return factorCampanie;
	}

	public PragAbatere getPragAbatere() {
		return pragAbatere;
	}

	public int getMinSaptamaniMedieMobila() {
		return minSaptamaniMedieMobila;
	}

	public int getMinLuniSezonalitate() {
		return minLuniSezonalitate;
	}

	public int getMinPerioadeInchiseRecomandare() {
		return minPerioadeInchiseRecomandare;
	}
}

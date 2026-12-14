package org.vivias.domain.prognoza;

/**
 * Exceptie de domeniu aruncata cand istoricul disponibil nu ajunge pentru
 * metoda de prognoza aleasa (APOO CU1, scenariul de exceptie 1).
 */
public class IstoricInsuficientException extends IllegalStateException {

	private final MetodaPrognoza metodaAleasa;
	private final MetodaPrognoza metodaSugerata;

	public IstoricInsuficientException(MetodaPrognoza metodaAleasa, String mesaj) {
		this(metodaAleasa, MetodaPrognoza.DOAR_OBLIGATII, mesaj);
	}

	public IstoricInsuficientException(MetodaPrognoza metodaAleasa, MetodaPrognoza metodaSugerata, String mesaj) {
		super(mesaj);
		this.metodaAleasa = metodaAleasa;
		this.metodaSugerata = metodaSugerata;
	}

	public MetodaPrognoza getMetodaAleasa() {
		return metodaAleasa;
	}

	public MetodaPrognoza getMetodaSugerata() {
		return metodaSugerata;
	}
}

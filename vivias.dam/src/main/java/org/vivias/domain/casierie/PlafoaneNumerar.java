package org.vivias.domain.casierie;

import org.vivias.domain.shared.Suma;

/**
 * Value Object: plafoanele de numerar ale casei (APOO, Figura 6.b, p. 25).
 * Sunt parametri ai aplicatiei, nu valori scrise in cod (APOO, cap. 1.1):
 * instanta folosita e definita in AppScanConfig.
 *
 * Contine limitele din Legea nr. 70/2015 (5.000 lei/zi/furnizor, 10.000 lei/zi
 * total plati, 5.000 lei/zi din avansul unei persoane, 50.000 lei sold maxim
 * in casierie la sfarsitul zilei) si plafonul intern de casa (2.000 lei).
 */
public final class PlafoaneNumerar {

	private final Suma plataFurnizor;
	private final Suma totalPlatiZi;
	private final Suma avansPersoanaZi;
	private final Suma soldMaximCasa;
	private final Suma plafonIntern;

	public PlafoaneNumerar(Suma plafonIntern) {
		this(Suma.lei(5000), Suma.lei(10000), Suma.lei(5000), Suma.lei(50000), plafonIntern);
	}

	public PlafoaneNumerar(Suma plataFurnizor, Suma totalPlatiZi, Suma avansPersoanaZi, Suma soldMaximCasa,
			Suma plafonIntern) {
		valideazaPlafon(plataFurnizor, "Plafonul pe furnizor");
		valideazaPlafon(totalPlatiZi, "Plafonul total zilnic de plati");
		valideazaPlafon(avansPersoanaZi, "Plafonul de avans pe persoana");
		valideazaPlafon(soldMaximCasa, "Plafonul legal maxim in casa");
		valideazaPlafon(plafonIntern, "Plafonul intern de casa");
		this.plataFurnizor = plataFurnizor;
		this.totalPlatiZi = totalPlatiZi;
		this.avansPersoanaZi = avansPersoanaZi;
		this.soldMaximCasa = soldMaximCasa;
		this.plafonIntern = plafonIntern;
	}

	public static PlafoaneNumerar implicit() {
		return new PlafoaneNumerar(Suma.lei(5000), Suma.lei(10000), Suma.lei(5000), Suma.lei(50000), Suma.lei(2000));
	}

	private static void valideazaPlafon(Suma plafon, String denumire) {
		if (plafon == null || plafon.getValoare() == null || plafon.semn() < 0)
			throw new IllegalArgumentException(denumire + " trebuie sa fie >= 0!");
	}

	public Suma getPlataFurnizor() {
		return plataFurnizor;
	}

	public Suma getTotalPlatiZi() {
		return totalPlatiZi;
	}

	public Suma getAvansPersoanaZi() {
		return avansPersoanaZi;
	}

	public Suma getSoldMaximCasa() {
		return soldMaximCasa;
	}

	public Suma getPlafonIntern() {
		return plafonIntern;
	}

	// Suma propusa spre depunere la banca la inchiderea zilei: ce trece de plafonul intern (CU5, alternativa 2)
	public Suma sumaDeDepus(Suma soldCasa) {
		Suma surplus = soldCasa.scade(plafonIntern);
		return surplus.semn() > 0 ? surplus : Suma.zero(soldCasa.getMoneda());
	}

	@Override
	public String toString() {
		return "PlafoaneNumerar [plataFurnizor=" + plataFurnizor + ", totalPlatiZi=" + totalPlatiZi
				+ ", avansPersoanaZi=" + avansPersoanaZi + ", soldMaximCasa=" + soldMaximCasa
				+ ", plafonIntern=" + plafonIntern + "]";
	}
}

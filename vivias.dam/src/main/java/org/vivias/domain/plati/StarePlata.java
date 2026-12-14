package org.vivias.domain.plati;

// Ciclul de viata al unei plati bancare: PROPUSA -> APROBATA -> TRIMISA_LA_BANCA -> EXECUTATA / RESPINSA / ANULATA.
public enum StarePlata {
	PROPUSA, APROBATA, TRIMISA_LA_BANCA, EXECUTATA, RESPINSA, ANULATA;
}

package org.vivias.domain.casierie;

import org.vivias.domain.shared.Suma;

// Value Object (APOO, Figura 6.b): raspunsul VerificarePlafoaneService
public record RezultatVerificare(boolean permisa, Suma maximNumerar, String motiv) {
}

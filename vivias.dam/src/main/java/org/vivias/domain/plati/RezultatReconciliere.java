package org.vivias.domain.plati;

import java.time.LocalDate;
import java.util.List;

// Value Object (APOO, Figura 6.c): sumarul reconcilierii unui extras de cont
public record RezultatReconciliere(int reconciliate, int faraPereche, LocalDate data,
		List<PlataExecutataEvent> platiExecutate) {
}

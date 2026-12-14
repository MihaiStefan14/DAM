package org.vivias.infrastructure;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;
import org.vivias.domain.plati.FacturaFurnizor;
import org.vivias.domain.plati.StareFactura;

// Spring Data JPA & Data REST Repository
@RepositoryRestResource(path = "facturi", collectionResourceRel = "facturi", itemResourceRel = "factura")
public interface IFacturaFurnizorRepository extends JpaRepository<FacturaFurnizor, Long> {

	@RestResource(exported = false)
	FacturaFurnizor findByIdFurnizorAndNumar(Long idFurnizor, String numar);

	@RestResource(path = "byStare", rel = "byStare")
	List<FacturaFurnizor> findByStare(@Param("stare") StareFactura stare);

	// ScadentarService: facturile neachitate cu scadenta in perioada prognozei
	@RestResource(exported = false)
	@Query("SELECT f FROM FacturaFurnizor f WHERE f.stare = org.vivias.domain.plati.StareFactura.NEACHITATA "
			+ "AND f.scadenta BETWEEN :inceput AND :sfarsit ORDER BY f.scadenta")
	List<FacturaFurnizor> findNeachitateCuScadentaIntre(@Param("inceput") LocalDate inceput,
			@Param("sfarsit") LocalDate sfarsit);
}

package org.vivias.infrastructure;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;
import org.vivias.domain.plati.Furnizor;

// Spring Data JPA & Data REST Repository
@RepositoryRestResource(path = "furnizori", collectionResourceRel = "furnizori", itemResourceRel = "furnizor")
public interface IFurnizorRepository extends JpaRepository<Furnizor, Long> {

	@RestResource(path = "byCif", rel = "byCif")
	Furnizor findByCifValoare(@Param("cif") String cif);

	@RestResource(path = "byDenumire", rel = "byDenumire")
	List<Furnizor> findByDenumireContainingIgnoreCase(@Param("denumire") String denumire);
}

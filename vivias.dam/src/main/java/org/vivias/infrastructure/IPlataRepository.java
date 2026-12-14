package org.vivias.infrastructure;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;
import org.vivias.domain.plati.Plata;
import org.vivias.domain.plati.StarePlata;

// Spring Data JPA & Data REST Repository
@RepositoryRestResource(path = "plati", collectionResourceRel = "plati", itemResourceRel = "plata")
public interface IPlataRepository extends JpaRepository<Plata, Long> {

	@RestResource(path = "byStare", rel = "byStare")
	List<Plata> findByStare(@Param("stare") StarePlata stare);

	@RestResource(exported = false)
	List<Plata> findByIdFactura(Long idFactura);

	// la invalidarea prognozei se anuleaza platile propuse din ea
	@RestResource(exported = false)
	List<Plata> findByIdPrognozaSursaAndStare(Long idPrognozaSursa, StarePlata stare);

	// idempotenta la primirea RecomandariPlataEvent (CU7)
	@RestResource(exported = false)
	boolean existsByEventSursaId(UUID eventSursaId);
}

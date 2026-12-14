package org.vivias.infrastructure;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;
import org.vivias.domain.casierie.OperatiuneCasa;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;

// Spring Data JPA & Data REST Repository
@RepositoryRestResource(path = "registre", collectionResourceRel = "registre", itemResourceRel = "registru")
public interface IRegistruCasaRepository extends JpaRepository<RegistruCasa, Long> {

	// Queryable Named Operations
	// un singur registru pe zi: null daca ziua nu are inca registru
	@RestResource(path = "byData", rel = "byData")
	RegistruCasa findByData(@Param("data") LocalDate data);

	@RestResource(path = "byStare", rel = "byStare")
	List<RegistruCasa> findByStare(@Param("stare") StareRegistru stare);

	// Queryable Annotated Operations
	// zilele INCHISE dinaintea datei, cea mai recenta prima: soldul ei faptic devine soldul de deschidere
	@RestResource(exported = false)
	@Query("SELECT r FROM RegistruCasa r WHERE r.stare = org.vivias.domain.casierie.StareRegistru.INCHIS "
			+ "AND r.data < :data ORDER BY r.data DESC")
	List<RegistruCasa> findInchiseInainte(@Param("data") LocalDate data);

	@RestResource(exported = false)
	@Query("SELECT o FROM RegistruCasa r JOIN r.operatii o WHERE r.idRegistru = :id ORDER BY o.operatiuneId")
	List<OperatiuneCasa> findOperatiiByIdRegistru(@Param("id") Long idRegistru);
}

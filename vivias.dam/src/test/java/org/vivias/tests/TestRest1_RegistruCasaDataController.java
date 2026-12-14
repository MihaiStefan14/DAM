package org.vivias.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.vivias.application.rest.dto.RegistruCasaCreateDTO;
import org.vivias.application.rest.dto.RegistruCasaUpdateDTO;
import org.vivias.domain.casierie.RegistruCasa;
import org.vivias.domain.casierie.StareRegistru;
import org.vivias.domain.shared.Suma;
import org.vivias.domain.shared.Suma.Moneda;
import org.vivias.infrastructure.IRegistruCasaRepository;

/*
 * Teste REST pentru RegistruCasaRESTDataController (/rest/data/registre).
 * Fiecare @Test verifica o singura operatie REST si isi curata datele in finally.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TestRest1_RegistruCasaDataController {

	@LocalServerPort
	private int port;

	@Autowired
	private IRegistruCasaRepository registruRepository;

	private final RestClient restClient = RestClient.create();

	private String baseUrl() {
		return "http://localhost:" + port + "/vivias/rest/data/registre";
	}

	private void authAdmin(HttpHeaders headers) {
		headers.setBasicAuth("admin", "admin123");
	}

	private RegistruCasa creeazaViaRest(LocalDate data, BigDecimal soldDeschidere) {
		return restClient.post()
				.uri(baseUrl())
				.headers(this::authAdmin)
				.contentType(MediaType.APPLICATION_JSON)
				.body(new RegistruCasaCreateDTO(data, soldDeschidere, Moneda.RON))
				.retrieve()
				.body(RegistruCasa.class);
	}

	private void stergeDacaExista(LocalDate... date) {
		for (LocalDate d : date) {
			RegistruCasa r = registruRepository.findByData(d);
			if (r != null) {
				registruRepository.deleteById(r.getIdRegistru());
			}
		}
	}

	@Test
	void post_creeazaRegistruNouReturneaza201() {
		LocalDate data = LocalDate.of(2040, 1, 10);
		try {
			ResponseEntity<RegistruCasa> resp = restClient.post()
					.uri(baseUrl())
					.headers(this::authAdmin)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new RegistruCasaCreateDTO(data, new BigDecimal("500.00"), Moneda.RON))
					.retrieve()
					.toEntity(RegistruCasa.class);

			assertEquals(HttpStatus.CREATED, resp.getStatusCode());
			assertNotNull(resp.getBody());
			assertNotNull(resp.getBody().getIdRegistru());
			assertEquals(data, resp.getBody().getData());
			assertEquals(Suma.lei(500), resp.getBody().getSoldScriptic());
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void getById_returneazaRegistrulCreat() {
		LocalDate data = LocalDate.of(2040, 1, 11);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("750.00"));

			RegistruCasa gasit = restClient.get()
					.uri(baseUrl() + "/{id}", creat.getIdRegistru())
					.headers(this::authAdmin)
					.retrieve()
					.body(RegistruCasa.class);

			assertNotNull(gasit);
			assertEquals(creat.getIdRegistru(), gasit.getIdRegistru());
			assertEquals(StareRegistru.DESCHIS, gasit.getStare());
			assertEquals(Suma.lei(750), gasit.getSoldDeschidere());
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void getByData_gasesteRegistrulDupaData() {
		LocalDate data = LocalDate.of(2040, 1, 12);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("300.00"));

			RegistruCasa gasit = restClient.get()
					.uri(baseUrl() + "/data/{data}", data.toString())
					.headers(this::authAdmin)
					.retrieve()
					.body(RegistruCasa.class);

			assertNotNull(gasit);
			assertEquals(creat.getIdRegistru(), gasit.getIdRegistru());
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void getCollection_contineRegistrulCreat() {
		LocalDate data = LocalDate.of(2040, 1, 13);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("420.00"));

			RegistruCasa[] lista = restClient.get()
					.uri(baseUrl())
					.headers(this::authAdmin)
					.retrieve()
					.body(RegistruCasa[].class);

			assertNotNull(lista);
			List<Long> ids = Arrays.stream(lista).map(RegistruCasa::getIdRegistru).toList();
			assertTrue(ids.contains(creat.getIdRegistru()));
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void getByStare_filtreazaDupaStareDeschis() {
		LocalDate data = LocalDate.of(2040, 1, 14);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("600.00"));

			RegistruCasa[] deschise = restClient.get()
					.uri(baseUrl() + "/stare/{stare}", StareRegistru.DESCHIS.name())
					.headers(this::authAdmin)
					.retrieve()
					.body(RegistruCasa[].class);

			assertNotNull(deschise);
			assertTrue(Arrays.stream(deschise).anyMatch(r -> creat.getIdRegistru().equals(r.getIdRegistru())));
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void put_actualizeazaSoldDeschiderePeRegistruDeschis() {
		LocalDate data = LocalDate.of(2040, 1, 15);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("500.00"));

			RegistruCasa actualizat = restClient.put()
					.uri(baseUrl() + "/{id}", creat.getIdRegistru())
					.headers(this::authAdmin)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new RegistruCasaUpdateDTO(new BigDecimal("850.00"), Moneda.RON))
					.retrieve()
					.body(RegistruCasa.class);

			assertNotNull(actualizat);
			assertEquals(Suma.lei(850), actualizat.getSoldDeschidere());
			assertEquals(Suma.lei(850), actualizat.getSoldScriptic());
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void delete_stergeRegistrulReturneaza204SiApoi404() {
		LocalDate data = LocalDate.of(2040, 1, 16);
		try {
			RegistruCasa creat = creeazaViaRest(data, new BigDecimal("100.00"));

			HttpStatusCode statusDelete = restClient.delete()
					.uri(baseUrl() + "/{id}", creat.getIdRegistru())
					.headers(this::authAdmin)
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.NO_CONTENT, statusDelete);

			HttpStatusCode statusGet = restClient.get()
					.uri(baseUrl() + "/{id}", creat.getIdRegistru())
					.headers(this::authAdmin)
					.exchange((req, res) -> res.getStatusCode());

			assertEquals(HttpStatus.NOT_FOUND, statusGet);
		} finally {
			stergeDacaExista(data);
		}
	}

	@Test
	void getById_inexistentReturneaza404() {
		HttpStatusCode status = restClient.get()
				.uri(baseUrl() + "/{id}", 9999999L)
				.headers(this::authAdmin)
				.exchange((req, res) -> res.getStatusCode());

		assertEquals(HttpStatus.NOT_FOUND, status);
	}
}

package org.vivias.spring;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.rest.core.config.RepositoryRestConfiguration;
import org.springframework.data.rest.webmvc.config.RepositoryRestConfigurer;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.Type;

// Configureaza Spring Data REST (/data/**) sa expuna ID-urile entitatilor JPA in JSON-ul HAL.
@Configuration
public class RestRepositoryConfig implements RepositoryRestConfigurer {

	private final EntityManager entityManager;

	public RestRepositoryConfig(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Override
	public void configureRepositoryRestConfiguration(RepositoryRestConfiguration config, CorsRegistry cors) {
		config.exposeIdsFor(
				entityManager.getMetamodel().getEntities().stream()
						.map(Type::getJavaType)
						.toArray(Class[]::new));
	}
}

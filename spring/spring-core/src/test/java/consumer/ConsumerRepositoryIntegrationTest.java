package consumer;

import org.apized.core.context.ApizedContext;
import org.apized.spring.context.SpringContextProvider;
import jakarta.persistence.EntityManager;
import org.junit.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

public class ConsumerRepositoryIntegrationTest {
  @Configuration
  @EnableAutoConfiguration
  @EntityScan(basePackages = "consumer")
  @EnableJpaRepositories(basePackages = "consumer")
  static class ConsumerApplication { }

  @Test
  public void discoversGeneratedRepositoryFragmentOutsideFrameworkPackage() {
    SpringApplication app = new SpringApplication(ConsumerApplication.class);
    app.setDefaultProperties(Map.of(
      "spring.main.web-application-type", "none",
      "spring.flyway.enabled", "false",
      "spring.jpa.hibernate.ddl-auto", "none"
    ));
    var previousProvider = ApizedContext.provider;
    ApizedContext.provider = new SpringContextProvider();
    try (ConfigurableApplicationContext context = app.run("--spring.flyway.enabled=false")) {
      JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
      String columns = "id uuid primary key, version bigint not null, created_at timestamp, created_by uuid, last_updated_at timestamp, last_updated_by uuid, metadata jsonb";
      jdbc.execute("create table consumer_article (" + columns + ")");
      jdbc.execute("create table consumer_tag (" + columns + ")");
      jdbc.execute("create table consumer_article_tags (article_id uuid not null, tag_id uuid not null)");
      ConsumerArticleRepository repository = context.getBean(ConsumerArticleRepository.class);
      EntityManager entityManager = context.getBean(EntityManager.class);
      TransactionTemplate transaction = new TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
      UUID[] ids = {UUID.randomUUID(), UUID.randomUUID()};
      jdbc.update("insert into consumer_article (id, version) values (?, 0)", ids[0]);
      jdbc.update("insert into consumer_tag (id, version) values (?, 0)", ids[1]);
      repository.add("tags", ids[0], ids[1]);
      transaction.executeWithoutResult(status -> assertEquals(1, entityManager.find(ConsumerArticle.class, ids[0]).getTags().size()));
      repository.remove("tags", ids[0], ids[1]);
      transaction.executeWithoutResult(status -> assertEquals(0, entityManager.find(ConsumerArticle.class, ids[0]).getTags().size()));
    } finally {
      ApizedContext.destroy();
      ApizedContext.provider = previousProvider;
    }
  }
}

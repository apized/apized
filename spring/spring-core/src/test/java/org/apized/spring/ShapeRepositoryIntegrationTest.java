package org.apized.spring;

import org.apized.core.mvc.ManyToManyTuple;
import org.apized.spring.server.Application;
import org.apized.spring.server.api.shape.ShapeArticleRepository;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

/** Exercises the generated repository against the PostgreSQL test database. */
public class ShapeRepositoryIntegrationTest {
  private static ConfigurableApplicationContext context;
  private static JdbcTemplate jdbc;
  private static ShapeArticleRepository repository;
  private UUID article;
  private UUID firstTag;
  private UUID secondTag;

  @BeforeClass
  public static void start() {
    SpringApplication application = new SpringApplication(Application.class);
    application.setAdditionalProfiles("test");
    context = application.run();
    jdbc = context.getBean(JdbcTemplate.class);
    repository = context.getBean(ShapeArticleRepository.class);
  }

  @AfterClass
  public static void stop() {
    if (context != null) context.close();
  }

  @Before
  public void setUp() {
    article = UUID.randomUUID();
    firstTag = UUID.randomUUID();
    secondTag = UUID.randomUUID();
    jdbc.update("insert into shape_article (id, version, name) values (?, 0, ?)", article, "article");
    jdbc.update("insert into shape_tag (id, version, name) values (?, 0, ?)", firstTag, "first");
    jdbc.update("insert into shape_tag (id, version, name) values (?, 0, ?)", secondTag, "second");
  }

  @After
  public void cleanUp() {
    jdbc.update("delete from shape_article_tags where article_id = ?", article);
    jdbc.update("delete from shape_article where id = ?", article);
    jdbc.update("delete from shape_tag where id in (?, ?)", firstTag, secondTag);
  }

  @Test
  public void addsAndRemovesSingleAndBatchRelationships() {
    repository.add("tags", article, firstTag);
    assertEquals(1, count(firstTag));
    repository.addMany("tags", List.of(new ManyToManyTuple(article, secondTag)));
    assertEquals(1, count(secondTag));
    repository.remove("tags", article, firstTag);
    assertEquals(0, count(firstTag));
    assertEquals(1, count(secondTag));
    repository.removeMany("tags", List.of(new ManyToManyTuple(article, secondTag)));
    assertEquals(0, count(secondTag));
  }

  @Test
  public void repositoryMutationsRollBackWithOuterTransaction() {
    TransactionTemplate transaction = new TransactionTemplate(context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
    assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
      repository.addMany("tags", List.of(new ManyToManyTuple(article, firstTag), new ManyToManyTuple(article, secondTag)));
      assertEquals(1, count(firstTag));
      assertEquals(1, count(secondTag));
      throw new IllegalStateException("force rollback");
    }));
    assertEquals(0, count(firstTag));
    assertEquals(0, count(secondTag));
  }

  private int count(UUID tag) {
    return jdbc.queryForObject("select count(*) from shape_article_tags where article_id = ? and tag_id = ?", Integer.class, article, tag);
  }
}

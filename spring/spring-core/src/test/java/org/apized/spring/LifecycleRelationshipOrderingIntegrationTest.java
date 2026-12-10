package org.apized.spring;

import org.apized.core.context.ApizedContext;
import org.apized.core.model.Action;
import org.apized.core.security.model.User;
import org.apized.spring.server.Application;
import org.apized.spring.server.api.shape.LifecycleOwnerProbeBehaviour;
import org.apized.spring.server.api.shape.ShapeArticle;
import org.apized.spring.server.api.shape.ShapeArticleService;
import org.apized.spring.server.api.shape.ShapeTag;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

public class LifecycleRelationshipOrderingIntegrationTest {
  private static ConfigurableApplicationContext context;
  private static JdbcTemplate jdbc;

  @BeforeClass
  public static void start() {
    SpringApplication application = new SpringApplication(Application.class);
    application.setAdditionalProfiles("test");
    context = application.run();
    jdbc = context.getBean(JdbcTemplate.class);
  }

  @AfterClass
  public static void stop() {
    if (context != null) context.close();
  }

  @Test
  public void mixedUpdateCreatesNewTargetsBeforeOwnerPersistenceAndPreservesCallbackOrder() {
    UUID ownerId = UUID.randomUUID();
    UUID retainedId = UUID.randomUUID();
    UUID removedId = UUID.randomUUID();
    String newName = "added-" + UUID.randomUUID();
    jdbc.update("insert into shape_article (id, version, name) values (?, 0, 'old')", ownerId);
    jdbc.update("insert into shape_tag (id, version, name) values (?, 0, 'retained'), (?, 0, 'removed')", retainedId, removedId);
    jdbc.update("insert into shape_article_tags (article_id, tag_id) values (?, ?), (?, ?)", ownerId, retainedId, ownerId, removedId);
    User previous = ApizedContext.getSecurity().getUser();
    User admin = new User();
    admin.setId(UUID.randomUUID());
    admin.setPermissions(List.of("server"));
    ApizedContext.getSecurity().setUser(admin);
    LifecycleOwnerProbeBehaviour.activeId = ownerId;
    LifecycleOwnerProbeBehaviour.calls.clear();
    try {
      ShapeTag retained = tag(retainedId, "retained", Action.NO_OP);
      ShapeTag removed = tag(removedId, "removed", Action.NO_OP);
      ShapeTag added = tag(null, newName, Action.CREATE);
      ShapeArticle original = new ShapeArticle();
      original.setId(ownerId);
      original.setTags(new ArrayList<>(List.of(retained, removed)));
      ShapeArticle input = new ShapeArticle();
      input.setId(ownerId);
      input.setVersion(0L);
      input.setName("updated");
      input.setTags(new ArrayList<>(List.of(retained, added)));
      input._getModelMetadata().setAction(Action.UPDATE);
      input._getModelMetadata().setOriginal(original);
      input._getModelMetadata().getTouched().addAll(List.of("name", "tags"));
      context.getBean(ShapeArticleService.class).update(ownerId, input);
      assertEquals(List.of("owner-before", "target-before:" + newName, "target-after:" + newName, "owner-after"), LifecycleOwnerProbeBehaviour.calls);
      assertEquals("updated", jdbc.queryForObject("select name from shape_article where id = ?", String.class, ownerId));
      UUID newId = jdbc.queryForObject("select id from shape_tag where name = ?", UUID.class, newName);
      assertEquals(List.of(newId, retainedId).stream().sorted().toList(), jdbc.queryForList("select tag_id from shape_article_tags where article_id = ?", UUID.class, ownerId).stream().sorted().toList());
      assertEquals(1, (int) jdbc.queryForObject("select count(*) from shape_tag where id = ?", Integer.class, removedId));
    } finally {
      LifecycleOwnerProbeBehaviour.activeId = null;
      LifecycleOwnerProbeBehaviour.calls.clear();
      ApizedContext.getSecurity().setUser(previous);
      jdbc.update("delete from shape_article_tags where article_id = ?", ownerId);
      jdbc.update("delete from shape_article where id = ?", ownerId);
      jdbc.update("delete from shape_tag where id in (?, ?) or name = ?", retainedId, removedId, newName);
    }
  }

  private ShapeTag tag(UUID id, String name, Action action) {
    ShapeTag result = new ShapeTag();
    result.setId(id);
    result.setName(name);
    result._getModelMetadata().setAction(action);
    result._getModelMetadata().getTouched().add("name");
    return result;
  }
}

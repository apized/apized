package org.apized.spring;

import org.apized.core.context.ApizedContext;
import org.apized.core.security.model.User;
import org.apized.spring.server.Application;
import org.apized.spring.server.api.shape.FailAfterDeleteBehaviour;
import org.apized.spring.server.api.shape.ShapeCascadeRemoveService;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class AfterDeleteRollbackIntegrationTest {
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
  public void directDeleteRollsBackWhenAfterBehaviourFails() {
    UUID owner = UUID.randomUUID();
    UUID target = UUID.randomUUID();
    jdbc.update("insert into shape_cascade_target (id, version, name) values (?, 0, ?)", target, "target");
    jdbc.update("insert into shape_cascade_remove (id, version, name) values (?, 0, ?)", owner, "owner");
    jdbc.update("insert into shape_cascade_remove_targets (owner_id, target_id) values (?, ?)", owner, target);
    User previous = ApizedContext.getSecurity().getUser();
    User admin = new User();
    admin.setId(UUID.randomUUID());
    admin.setPermissions(List.of("server"));
    ApizedContext.getSecurity().setUser(admin);
    FailAfterDeleteBehaviour.failId = owner;
    FailAfterDeleteBehaviour.observedDeletion = false;
    try {
      RuntimeException failure = assertThrows(RuntimeException.class, () -> context.getBean(ShapeCascadeRemoveService.class).delete(owner));
      Throwable cause = failure;
      while (cause.getCause() != null) cause = cause.getCause();
      assertEquals("intentional AFTER delete failure", cause.getMessage());
      assertTrue("AFTER behaviour must observe the flushed deletion", FailAfterDeleteBehaviour.observedDeletion);
      assertEquals(1, (int) jdbc.queryForObject("select count(*) from shape_cascade_remove where id = ?", Integer.class, owner));
      assertEquals(1, (int) jdbc.queryForObject("select count(*) from shape_cascade_target where id = ?", Integer.class, target));
      assertEquals(1, (int) jdbc.queryForObject("select count(*) from shape_cascade_remove_targets where owner_id = ? and target_id = ?", Integer.class, owner, target));
    } finally {
      FailAfterDeleteBehaviour.failId = null;
      ApizedContext.getSecurity().setUser(previous);
      jdbc.update("delete from shape_cascade_remove_targets where owner_id = ?", owner);
      jdbc.update("delete from shape_cascade_remove where id = ?", owner);
      jdbc.update("delete from shape_cascade_target where id = ?", target);
    }
  }
}

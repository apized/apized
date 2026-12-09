package org.apized.spring.server.api.shape;

import jakarta.persistence.EntityManager;
import org.apized.core.behaviour.BehaviourHandler;
import org.apized.core.behaviour.annotation.Behaviour;
import org.apized.core.execution.Execution;
import org.apized.core.model.Action;
import org.apized.core.model.Layer;
import org.apized.core.model.When;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Behaviour(model = ShapeCascadeRemove.class, layer = Layer.SERVICE, when = When.AFTER, actions = Action.DELETE)
public class FailAfterDeleteBehaviour implements BehaviourHandler<ShapeCascadeRemove> {
  public static UUID failId;
  public static boolean observedDeletion;
  private final EntityManager entityManager;
  private final JdbcTemplate jdbc;

  public FailAfterDeleteBehaviour(EntityManager entityManager, JdbcTemplate jdbc) {
    this.entityManager = entityManager;
    this.jdbc = jdbc;
  }

  @Override
  public void postDelete(Execution<ShapeCascadeRemove> execution, UUID id, ShapeCascadeRemove output) {
    if (!id.equals(failId)) return;
    entityManager.flush();
    observedDeletion = jdbc.queryForObject("select count(*) from shape_cascade_remove where id = ?", Integer.class, id) == 0;
    throw new IllegalStateException("intentional AFTER delete failure");
  }
}

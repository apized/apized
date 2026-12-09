package org.apized.spring.server.api.shape;

import org.apized.core.behaviour.BehaviourHandler;
import org.apized.core.behaviour.annotation.Behaviour;
import org.apized.core.execution.Execution;
import org.apized.core.model.Action;
import org.apized.core.model.Layer;
import org.apized.core.model.When;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@Behaviour(model = ShapeArticle.class, layer = Layer.SERVICE, when = {When.BEFORE, When.AFTER}, actions = Action.UPDATE)
public class LifecycleOwnerProbeBehaviour implements BehaviourHandler<ShapeArticle> {
  public static UUID activeId;
  public static final List<String> calls = new ArrayList<>();

  @Override
  public void preUpdate(Execution<ShapeArticle> execution, UUID id, ShapeArticle input) {
    if (id.equals(activeId)) calls.add("owner-before");
  }

  @Override
  public void postUpdate(Execution<ShapeArticle> execution, UUID id, ShapeArticle input, ShapeArticle output) {
    if (id.equals(activeId)) calls.add("owner-after");
  }
}

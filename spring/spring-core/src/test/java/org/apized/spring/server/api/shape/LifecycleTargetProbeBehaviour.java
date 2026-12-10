package org.apized.spring.server.api.shape;

import org.apized.core.behaviour.BehaviourHandler;
import org.apized.core.behaviour.annotation.Behaviour;
import org.apized.core.execution.Execution;
import org.apized.core.model.Action;
import org.apized.core.model.Layer;
import org.apized.core.model.When;
import org.springframework.stereotype.Component;

@Component
@Behaviour(model = ShapeTag.class, layer = Layer.SERVICE, when = {When.BEFORE, When.AFTER}, actions = Action.CREATE)
public class LifecycleTargetProbeBehaviour implements BehaviourHandler<ShapeTag> {
  @Override
  public void preCreate(Execution<ShapeTag> execution, ShapeTag input) {
    if (LifecycleOwnerProbeBehaviour.activeId != null) LifecycleOwnerProbeBehaviour.calls.add("target-before:" + input.getName());
  }

  @Override
  public void postCreate(Execution<ShapeTag> execution, ShapeTag input, ShapeTag output) {
    if (LifecycleOwnerProbeBehaviour.activeId != null) LifecycleOwnerProbeBehaviour.calls.add("target-after:" + input.getName());
  }
}

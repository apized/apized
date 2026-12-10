package org.apized.spring.server;

import io.micronaut.core.annotation.Introspected;
import org.apized.core.model.BaseModel;

import java.util.Set;

@Introspected
public class RemoteSetModel extends BaseModel {
  private Set<String> labels;

  public Set<String> getLabels() { return labels; }
  public void setLabels(Set<String> labels) { this.labels = labels; }
}

package org.apized.micronaut;

import org.apized.core.federation.Federated;
import org.apized.core.model.BaseModel;

@Federated
public class RoundtripModel extends BaseModel {
  private String name;
  private RoundtripModel child;
  private java.util.List<RoundtripModel> children;

  public RoundtripModel getChild() { return child; }
  public void setChild(RoundtripModel child) { this.child = child; }
  public java.util.List<RoundtripModel> getChildren() { return children; }
  public void setChildren(java.util.List<RoundtripModel> children) { this.children = children; }

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
}

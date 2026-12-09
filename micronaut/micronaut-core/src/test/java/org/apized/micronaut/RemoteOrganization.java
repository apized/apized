package org.apized.micronaut;

import org.apized.core.federation.Federated;
import org.apized.core.model.BaseModel;

@Federated(value = "remote-test", uri = "/organizations")
public class RemoteOrganization extends BaseModel {
  private String name;

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
}

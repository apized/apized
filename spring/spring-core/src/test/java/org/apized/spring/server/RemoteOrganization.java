package org.apized.spring.server;

import org.apized.core.federation.Federated;
import org.apized.core.model.BaseModel;
import org.apized.spring.server.api.organization.Billing;

@Federated(value = "remote-test", uri = "/organizations")
public class RemoteOrganization extends BaseModel {
  private String name;
  private Billing billing;

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public Billing getBilling() { return billing; }
  public void setBilling(Billing billing) { this.billing = billing; }
}

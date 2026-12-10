package org.apized.micronaut.server.api.shape;

import jakarta.persistence.Entity;
import jakarta.persistence.ManyToMany;
import java.util.List;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.apized.core.model.Apized;
import org.apized.core.model.BaseModel;

@Getter
@Setter
@Entity
@Apized
public class ShapeCascadeTarget extends BaseModel {
  @NotBlank
  private String name;

  @ManyToMany(mappedBy = "targets")
  private List<ShapeCascadeRemove> removeOwners;

  @ManyToMany(mappedBy = "targets")
  private List<ShapeCascadeAll> allOwners;
}

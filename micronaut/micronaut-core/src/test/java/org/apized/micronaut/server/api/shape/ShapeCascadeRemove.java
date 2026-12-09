package org.apized.micronaut.server.api.shape;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.apized.core.model.Apized;
import org.apized.core.model.BaseModel;

import java.util.List;

@Getter
@Setter
@Entity
@Apized
public class ShapeCascadeRemove extends BaseModel {
  @NotBlank
  private String name;

  @ManyToMany(cascade = CascadeType.REMOVE)
  @JoinTable(name = "shape_cascade_remove_targets", joinColumns = @JoinColumn(name = "owner_id"),
    inverseJoinColumns = @JoinColumn(name = "target_id"))
  private List<ShapeCascadeTarget> targets;
}

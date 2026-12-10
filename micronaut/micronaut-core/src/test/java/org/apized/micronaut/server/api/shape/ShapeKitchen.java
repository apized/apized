package org.apized.micronaut.server.api.shape;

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
public class ShapeKitchen extends BaseModel {
  @NotBlank
  private String name;

  @ManyToMany
  @JoinTable(name = "shape_kitchen_primary_tags", joinColumns = @JoinColumn(name = "owner_id"),
    inverseJoinColumns = @JoinColumn(name = "tag_id"))
  private List<ShapeTag> primaryTags;

  @ManyToMany
  @JoinTable(name = "shape_kitchen_secondary_tags", joinColumns = @JoinColumn(name = "owner_id"),
    inverseJoinColumns = @JoinColumn(name = "tag_id"))
  private List<ShapeTag> secondaryTags;
}

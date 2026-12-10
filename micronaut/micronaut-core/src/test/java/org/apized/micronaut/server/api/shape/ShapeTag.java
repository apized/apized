package org.apized.micronaut.server.api.shape;

import jakarta.persistence.Entity;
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
public class ShapeTag extends BaseModel {
  @NotBlank
  private String name;

  @ManyToMany(mappedBy = "tags")
  private List<ShapeArticle> articles;

  // Inverse sides exist so both engines can resolve the owning collections.
  @ManyToMany(mappedBy = "primaryTags")
  private List<ShapeKitchen> primaryKitchens;

  @ManyToMany(mappedBy = "secondaryTags")
  private List<ShapeKitchen> secondaryKitchens;
}

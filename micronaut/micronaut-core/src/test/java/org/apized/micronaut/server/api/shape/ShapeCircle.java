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
public class ShapeCircle extends BaseModel {
  @NotBlank
  private String name;

  @ManyToMany
  @JoinTable(name = "shape_circle_peers", joinColumns = @JoinColumn(name = "owner_id"),
    inverseJoinColumns = @JoinColumn(name = "peer_id"))
  private List<ShapeCircle> peers;

  @ManyToMany(mappedBy = "peers")
  private List<ShapeCircle> peerOf;
}

package consumer;

import jakarta.persistence.Entity;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import lombok.Getter;
import lombok.Setter;
import org.apized.core.model.Apized;
import org.apized.core.model.BaseModel;
import org.apized.core.model.Layer;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Apized(layers = Layer.REPOSITORY)
public class ConsumerArticle extends BaseModel {
  @ManyToMany
  @JoinTable(name = "consumer_article_tags", joinColumns = @JoinColumn(name = "article_id"),
    inverseJoinColumns = @JoinColumn(name = "tag_id"))
  private List<ConsumerTag> tags = new ArrayList<>();
}

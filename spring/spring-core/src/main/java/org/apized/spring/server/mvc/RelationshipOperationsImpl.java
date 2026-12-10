package org.apized.spring.server.mvc;

import io.micronaut.core.beans.BeanIntrospection;
import io.micronaut.core.beans.BeanWrapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.ManyToMany;
import org.apized.core.model.Action;
import org.apized.core.model.Model;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class RelationshipOperationsImpl implements RelationshipOperations {
  private final EntityManager entityManager;

  public RelationshipOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  @Transactional
  @SuppressWarnings({"unchecked", "rawtypes"})
  public void normalizeDetachedRelationships(Model owner) {
    if (entityManager.contains(owner)) return;
    var wrapper = BeanWrapper.getWrapper(owner);
    BeanIntrospection.getIntrospection(owner.getClass()).getBeanProperties().stream()
      .filter(property -> property.hasAnnotation(ManyToMany.class))
      .filter(property -> property.getAnnotation(ManyToMany.class).stringValue("mappedBy").isEmpty())
      .filter(property -> owner._getModelMetadata().getTouched().contains(property.getName()))
      .forEach(property -> {
        Collection<Model> values = (Collection<Model>) wrapper.getProperty(property.getName(), Collection.class).orElse(null);
        if (values == null) return;
        Class<? extends Model> targetType = (Class<? extends Model>) property.asArgument().getTypeParameters()[0].getType();
        // A NO_OP member is a plain link: the plan only persists CREATE, UPDATE and DELETE
        // targets, so replacing one with a managed reference cannot lose a scheduled write.
        var normalized = values.stream().map(value -> value.getId() != null && value._getModelMetadata().getAction() == Action.NO_OP
          ? entityManager.getReference(targetType, value.getId()) : value).toList();
        // Use a replacement collection: callers may provide immutable lists, and the
        // detached graph must not be modified through a shared collection instance.
        wrapper.setProperty(property.getName(), values instanceof Set ? new LinkedHashSet<>(normalized) : new ArrayList<>(normalized));
      });
  }

  @Override
  @Transactional
  @SuppressWarnings("unchecked")
  public void addRelationship(Class<? extends Model> ownerType, String field, UUID ownerId, UUID targetId) {
    Model owner = entityManager.find(ownerType, ownerId);
    if (owner == null) throw new IllegalArgumentException("Owner not found: " + ownerId);
    var property = BeanIntrospection.getIntrospection(ownerType).getProperty(field).orElseThrow();
    Class<? extends Model> targetType = (Class<? extends Model>) property.asArgument().getTypeParameters()[0].getType();
    Model target = entityManager.find(targetType, targetId);
    if (target == null) throw new IllegalArgumentException("Target not found: " + targetId);
    Collection<Model> values = (Collection<Model>) BeanWrapper.getWrapper(owner).getProperty(field, Collection.class).orElseThrow();
    if (values.stream().anyMatch(value -> targetId.equals(value.getId()))) throw new IllegalStateException("Relationship already exists: " + field);
    values.add(target);
    entityManager.flush();
  }

  @Override
  @Transactional
  @SuppressWarnings("unchecked")
  public void removeRelationship(Class<? extends Model> ownerType, String field, UUID ownerId, UUID targetId) {
    Model owner = entityManager.find(ownerType, ownerId);
    if (owner == null) throw new IllegalArgumentException("Owner not found: " + ownerId);
    Collection<Model> values = (Collection<Model>) BeanWrapper.getWrapper(owner).getProperty(field, Collection.class).orElseThrow();
    values.removeIf(value -> targetId.equals(value.getId()));
    entityManager.flush();
  }
}

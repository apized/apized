package org.apized.spring.server.mvc;

import io.micronaut.core.beans.BeanIntrospection;
import io.micronaut.core.beans.BeanWrapper;
import jakarta.persistence.EntityManager;
import org.apized.core.model.Model;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.UUID;

public class RelationshipOperationsImpl implements RelationshipOperations {
  private final EntityManager entityManager;

  public RelationshipOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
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

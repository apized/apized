package org.apized.spring.server.mvc;

import org.apized.core.model.Model;

import java.util.UUID;

public interface RelationshipOperations {
  void addRelationship(Class<? extends Model> ownerType, String field, UUID ownerId, UUID targetId);
  void removeRelationship(Class<? extends Model> ownerType, String field, UUID ownerId, UUID targetId);
  void normalizeDetachedRelationships(Model owner);
}

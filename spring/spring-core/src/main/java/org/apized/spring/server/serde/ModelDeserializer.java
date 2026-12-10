/*
 * Copyright 2022 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apized.spring.server.serde;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import io.micronaut.core.annotation.AnnotationValue;
import io.micronaut.core.beans.BeanIntrospection;
import io.micronaut.core.beans.BeanProperty;
import io.micronaut.core.beans.BeanWrapper;
import io.micronaut.core.naming.Named;
import jakarta.inject.Inject;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import org.apized.core.StringHelper;
import org.apized.core.context.ApizedContext;
import org.apized.core.context.SerdeStackEntry;
import org.apized.core.model.Action;
import org.apized.core.model.ApiContext;
import org.apized.core.model.Apized;
import org.apized.core.model.Model;
import org.apized.core.mvc.ModelService;
import org.apized.core.security.annotation.Owner;
import org.apized.core.tracing.Traced;
import org.apized.spring.federation.RemoteResponseContext;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.*;

public class ModelDeserializer<T extends Model> extends ValueDeserializer<T> {
  @Inject
  ApplicationContext appContext;

  @Getter
  private final Class<T> type;

  public ModelDeserializer(Class<T> type) {
    this.type = type;
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  @Override
  @Traced(attributes = {
    @Traced.Attribute(key = "serde.entity", arg = "type")
  })
  public T deserialize(JsonParser parser, DeserializationContext deserializationContext) throws JacksonException {
    var introspection = BeanIntrospection.getIntrospection(type);
    if (RemoteResponseContext.isActive()) {
      return deserializeRemote(parser, deserializationContext, introspection);
    }
    boolean isId = parser.currentToken().equals(JsonToken.VALUE_STRING);
    // Capture the addressed record before parsing: nested members of the same type
    // clear their scope from the request while they are read.
    UUID selfId = ApizedContext.getRequest().getPathVariables().get(StringHelper.uncapitalize(type.getSimpleName()));
    T model = null;

    if (parser.currentToken().equals(JsonToken.VALUE_STRING)) {
      String id = parser.getText();
      model = (T) getModelServiceFor(type).get().get(UUID.fromString(id));
    } else {
      model = introspection.getConstructor().instantiate();
    }

    BeanWrapper<Model> deserializationWrapper = BeanWrapper.getWrapper(model);
    List<BeanProperty<T, Object>> touched = new ArrayList<>();
    AnnotationValue<Apized> annotation = introspection.getAnnotation(Apized.class);
    List<Class<?>> scopes = annotation != null ? List.of(annotation.classValues("scope")) : List.of();

    if (!ApizedContext.getSerde().getStack().isEmpty()) {
      Model peekedValue = ApizedContext.getSerde().getStack().peek().getValue();
      BeanProperty<?, ?> peekedProperty = ApizedContext.getSerde().getStack().peek().getProperty();
      Class<?> peekedPropertyType = Collection.class.isAssignableFrom(peekedProperty.getType()) ? peekedProperty.asArgument().getTypeParameters()[0].getType() : peekedProperty.getType();

      introspection.getBeanProperties().stream()
        .filter(p -> scopes.isEmpty() || !scopes.stream().map(Class::getSimpleName).toList().contains(p.getName()))
        .filter(p -> !p.hasAnnotation(ApiContext.class))
        .filter(p -> p.hasAnnotation(ManyToOne.class))
        .filter(p -> !isId)
        .filter(p -> peekedValue.getClass().equals(p.getType()))
        .forEach(p -> deserializationWrapper.setProperty(p.getName(), peekedValue));

      introspection.getBeanProperties().stream()
        .filter(p -> p.getAnnotation(ApiContext.class) != null)
        .filter(p -> {
          String property = p.getAnnotation(ApiContext.class).getRequiredValue("property", String.class);
          return (peekedPropertyType.equals(p.getType())
            || peekedValue.getClass().equals(p.getType())) && (property.isEmpty() || peekedProperty.getName().equals(property));
        })
        .forEach(p -> deserializationWrapper.setProperty(p.getName(), peekedValue));
    }

    for (Class<?> scope : scopes) {
      BeanIntrospection<?> scopeIntrospection = BeanIntrospection.getIntrospection(scope);
      String scopeTypeName = StringHelper.uncapitalize(scope.getSimpleName());
      UUID scopeId = ApizedContext.getRequest().getPathVariables().get(scopeTypeName);
      if (scopeId != null) {
        deserializationWrapper.setProperty(
          scopeTypeName,
          ((ModelService<Model>) appContext.getBean(appContext.getBeanNamesForType(ResolvableType.forClassWithGenerics(ModelService.class, scope))[0])).get(scopeId)
        );
      } else if (ApizedContext.getSerde().getStack().stream().anyMatch(e -> StringHelper.uncapitalize(e.getValue().getClass().getSimpleName().replaceAll("\\$Proxy", "")).equals(scopeTypeName))) {
        deserializationWrapper.setProperty(
          scopeTypeName,
          ApizedContext.getSerde().getStack().stream().map(SerdeStackEntry::getValue).filter(e -> StringHelper.uncapitalize(e.getClass().getSimpleName().replaceAll("\\$Proxy", "")).equals(scopeTypeName)).findFirst().orElse(null)
        );
      }
    }

    if (isId) {
      return model;
    }

    while (parser.nextToken() != JsonToken.END_OBJECT) {
      String key = parser.getText();
      parser.nextToken();
      var propOpt = introspection.getProperty(key);
      if (
        propOpt.isPresent()
          && propOpt.get().getAnnotation(JsonIgnore.class) == null
          && (
          key.equals("id") ||
            propOpt.get().getAnnotation(JsonProperty.class) == null
            || !propOpt.get().getAnnotation(JsonProperty.class)
            .enumValue("access", JsonProperty.Access.class)
            .get()
            .equals(JsonProperty.Access.READ_ONLY)
        )
      ) {
        var property = propOpt.get();
        if (key.equals("id")) {
          model.setId(parser.readValueAs(UUID.class));
          continue;
        }
        touched.add(property);
        ApizedContext.getSerde().getStack().push(new SerdeStackEntry(model, property));
        if (Collection.class.isAssignableFrom(property.getType()) && parser.currentToken() == JsonToken.VALUE_NULL) {
          throw new IllegalArgumentException("Collection property cannot be null: " + key);
        } else if (Collection.class.isAssignableFrom(property.getType())) {
          Class subType = property.asArgument().getTypeParameters()[0].getType();
          List<Object> subValues = new ArrayList<>();

          while (parser.nextToken() != JsonToken.END_ARRAY) {
            Object subValue = parser.readValueAs(subType);
            // A repeated reference to the same persisted record describes one link.
            // New records have no id yet and stay distinct.
            if (!(subValue instanceof Model subModel) || subModel.getId() == null || subValues.stream()
              .noneMatch(existing -> existing instanceof Model existingModel && subModel.getId().equals(existingModel.getId()))) {
              subValues.add(subValue);
            }
            ApizedContext.getRequest().getPathVariables().remove(StringHelper.uncapitalize(subType.getSimpleName()));
          }

          deserializationWrapper.setProperty(key, subValues);
        } else if (Model.class.isAssignableFrom(property.getType())) {
          deserializationWrapper.setProperty(key, parser.readValueAs(property.getType()));
        } else if (Map.class.isAssignableFrom(property.getType())) {
          deserializationWrapper.setProperty(key, parser.readValueAs(Map.class));
        } else {
          deserializationWrapper.setProperty(key, parser.getValueAsString());
        }
        ApizedContext.getSerde().getStack().pop();
      } else {
        System.out.println();
//        parser.skipValue();
      }
    }

    model.setId(model.getId() != null ? model.getId() : selfId);
    var service = getModelServiceFor(type);
    if (service.isPresent() && model.getId() != null) {
      model = (T) service.get().get(model.getId());
      BeanWrapper<Model> wrapper = BeanWrapper.getWrapper(model);
      T original = introspection.getConstructor().instantiate();
      BeanWrapper<Model> originalWrapper = BeanWrapper.getWrapper(original);
      original.setId(model.getId());
      touched.forEach(p -> originalWrapper.setProperty(p.getName(),
        snapshotValue(wrapper.getProperty(p.getName(), p.getType()).orElse(null))));
      model._getModelMetadata().setOriginal(original);
      rejectStaleVersion(touched, wrapper, deserializationWrapper);
      var originalJsonValues = model._getModelMetadata().getOriginalJsonValues();
      touched.stream()
        .filter(p -> Map.class.isAssignableFrom(p.getType()))
        .forEach(p -> originalJsonValues.put(p.getName(), snapshotValue(wrapper.getProperty(p.getName(), p.getType()).orElse(null))));
      touched.forEach(p ->
        wrapper.setProperty(p.getName(), deserializationWrapper.getProperty(p.getName(), p.getType()).orElse(null))
      );
      model._getModelMetadata().setAction(Action.UPDATE);
    } else {
      model._getModelMetadata().setAction(Action.CREATE);
    }

    for (BeanProperty<T, Object> property : introspection.getBeanProperties().stream().filter(p -> p.getAnnotation(Owner.class) != null).toList()) {
      BeanWrapper<Model> wrapper = BeanWrapper.getWrapper(model);
      boolean replace = property.getAnnotation(Owner.class).isTrue("replace");
      if (replace || wrapper.getProperty(property.getName(), UUID.class).isEmpty()) {
        wrapper.setProperty(property.getName(), ApizedContext.getSecurity().getUser().getId());
      }
    }

    model._getModelMetadata().getTouched().addAll(touched.stream().map(Named::getName).toList());

    return model;
  }

  /**
   * A client that sends a version is asking for optimistic concurrency: writing over a
   * newer stored record must lose the update instead of replacing it. The loaded entity
   * is managed by Hibernate, so its version cannot be moved backwards for the lock check;
   * detect the mismatch here and let the usual conflict response handle it.
   */
  private void rejectStaleVersion(List<BeanProperty<T, Object>> touched, BeanWrapper<Model> wrapper, BeanWrapper<Model> submitted) {
    if (touched.stream().noneMatch(property -> property.getName().equals("version"))) return;
    Long current = (Long) wrapper.getProperty("version", Long.class).orElse(null);
    Long supplied = (Long) submitted.getProperty("version", Long.class).orElse(null);
    if (current != null && supplied != null && !current.equals(supplied)) {
      throw new OptimisticLockingFailureException(
        String.format("%s %s was modified by another request (submitted version %s, current version %s)", type.getSimpleName(), wrapper.getProperty("id", UUID.class).orElse(null), supplied, current)
      );
    }
  }

  private Object snapshotValue(Object value) {
    if (value instanceof Map<?, ?> map) {
      Map<Object, Object> copy = new LinkedHashMap<>();
      map.forEach((key, entry) -> copy.put(key, snapshotValue(entry)));
      return copy;
    }
    if (value instanceof List<?> list) {
      return list.stream().map(this::snapshotValue).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }
    return value;
  }

  private T deserializeRemote(JsonParser parser, DeserializationContext ctxt, BeanIntrospection<T> introspection) {
    T model = introspection.getConstructor().instantiate();
    BeanWrapper<T> wrapper = BeanWrapper.getWrapper(model);
    if (parser.currentToken() == JsonToken.VALUE_STRING) {
      model.setId(UUID.fromString(parser.getText()));
      return model;
    }
    if (parser.currentToken() != JsonToken.START_OBJECT) {
      throw new IllegalArgumentException("Invalid federated model response");
    }
    while (parser.nextToken() != JsonToken.END_OBJECT) {
      String key = parser.currentName();
      parser.nextToken();
      if ("id".equals(key)) {
        model.setId(parser.currentToken() == JsonToken.VALUE_NULL ? null : UUID.fromString(parser.getText()));
        continue;
      }
      var property = introspection.getProperty(key);
      if (property.isEmpty() || property.get().isReadOnly() || property.get().hasAnnotation(JsonIgnore.class)) {
        parser.skipChildren();
        continue;
      }
      var prop = property.get();
      Object value;
      if (parser.currentToken() == JsonToken.VALUE_NULL) {
        value = null;
      } else if (Collection.class.isAssignableFrom(prop.getType())) {
        Class<?> elementType = prop.asArgument().getTypeParameters()[0].getType();
        if (parser.currentToken() != JsonToken.START_ARRAY) throw new IllegalArgumentException("Invalid federated collection");
        var collectionType = ctxt.getTypeFactory().constructCollectionType(
          (Class<? extends Collection>) (Class<?>) prop.getType(), elementType);
        value = ctxt.readValue(parser, collectionType);
      } else {
        value = parser.readValueAs(prop.getType());
      }
      wrapper.setProperty(key, value);
    }
    return model;
  }

  private Optional<ModelService<? extends Model>> getModelServiceFor(Class<? extends Model> type) {
    try {
      List<String> names = List.of(appContext.getBeanNamesForType(ResolvableType.forClassWithGenerics(ModelService.class, type)));
      return Optional.ofNullable(names.isEmpty() ? null : (ModelService<? extends Model>) appContext.getBean(names.getFirst()));
    } catch (NoSuchBeanDefinitionException e) {
      return Optional.empty();
    }
  }
}

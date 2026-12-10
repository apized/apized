/*
 * Copyright 2022 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 */
package org.apized.core.federation;

import org.apized.core.error.exception.NotFoundException;
import org.apized.core.model.Action;
import org.apized.core.model.Model;
import org.apized.core.model.Page;
import org.apized.core.mvc.ExecutionPlan;
import org.apized.core.mvc.ModelService;
import org.apized.core.search.SearchTerm;
import org.apized.core.search.SortTerm;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A standalone remote service; it does not participate in local execution plans. */
public abstract class AbstractFederatedModelService<T extends Model> implements ModelService<T> {
  protected abstract ModelClient<T> getClient();

  public abstract Class<T> getType();

  @FunctionalInterface
  private interface RemoteCall<R> {
    R execute() throws Exception;
  }

  private <R> R call(RemoteCall<R> action) {
    try {
      return action.execute();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Federation request interrupted", e);
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new IllegalStateException("Federation request failed", e);
    }
  }

  @Override
  public Page<T> list(int page, int pageSize, List<SearchTerm> search, List<SortTerm> sort, boolean skipAutoFilters) {
    if (skipAutoFilters) {
      throw new UnsupportedOperationException("Remote requests cannot bypass automatic filters");
    }
    return call(() -> getClient().list(page, pageSize, search, sort));
  }

  @Override
  public Optional<T> searchOne(List<SearchTerm> search) {
    List<T> content = list(1, 1, search, List.of()).getContent();
    return content.isEmpty() ? Optional.empty() : Optional.of(content.get(0));
  }

  @Override
  public Page<T> list(List<SearchTerm> search, List<SortTerm> sort, boolean skipAutoFilters) {
    throw new UnsupportedOperationException("Unbounded remote lists are not supported; use paginated list");
  }

  @Override
  public T find(UUID id) {
    return get(id);
  }

  @Override
  public T get(UUID id) {
    T result = call(() -> getClient().get(id));
    if (result == null) {
      throw new NotFoundException();
    }
    return result;
  }

  @Override
  public T create(T model) {
    return call(() -> getClient().create(model));
  }

  @Override
  public T update(UUID id, T model) {
    return call(() -> getClient().update(id, model));
  }

  @Override
  public T delete(UUID id) {
    return call(() -> getClient().delete(id));
  }

  @Override
  public void planExecutions(ExecutionPlan plan, Action action, T model, boolean isBefore) {
    throw new UnsupportedOperationException("Remote services do not participate in local execution plans");
  }
}

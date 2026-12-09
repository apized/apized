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

package org.apized.micronaut.federation;

import io.micronaut.serde.ObjectMapper;
import org.apized.core.ApizedConfig;
import org.apized.core.federation.AbstractFederatedModelService;
import org.apized.core.federation.ModelClient;
import org.apized.core.model.Model;

public abstract class MicronautFederatedModelService<T extends Model> extends AbstractFederatedModelService<T> {
  private final ModelClient<T> client;

  protected MicronautFederatedModelService(String modelBaseUrl, Class<T> type, ObjectMapper mapper, ApizedConfig config, String alias) {
    client = new MicronautModelClient<>(modelBaseUrl, type, mapper, config, alias);
  }

  @Override
  protected ModelClient<T> getClient() {
    return client;
  }
}

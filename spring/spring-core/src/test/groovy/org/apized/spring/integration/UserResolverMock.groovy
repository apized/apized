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

package org.apized.spring.integration

import org.apized.core.security.model.User
import org.apized.spring.test.integration.mocks.AbstractSpringUserResolverMock
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component

@Component
@Primary
class UserResolverMock extends AbstractSpringUserResolverMock {
  @Override
  Map<String, User> getKnownUsers() {
    [ admin: new User(username: "admin@apized.com", name: "Apized Admin", permissions: [ '*' ]),
      reader: new User(username: "reader@apized.com", name: "Reader", permissions: [ 'server.organization.get', 'server.organization.list' ]),
      author: new User(username: "author@apized.com", name: "Author", permissions: [ 'server.shapeArticle.*' ]),
      metadataEditor: new User(username: "editor@apized.com", name: "Metadata Editor", permissions: [ 'server.organization.get', 'server.organization.update.*.metadata.allowed', 'server.department.get', 'server.department.update.*.metadata.allowed' ]) ]
  }
}

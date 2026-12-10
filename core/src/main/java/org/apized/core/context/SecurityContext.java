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

package org.apized.core.context;

import lombok.Getter;
import lombok.Setter;
import org.apized.core.security.model.User;

import java.util.UUID;

@Getter
@Setter
public class SecurityContext {
  private User user;
  private String token;
  @Getter(lombok.AccessLevel.NONE)
  @Setter(lombok.AccessLevel.NONE)
  private User authenticatedUser;
  @Getter(lombok.AccessLevel.NONE)
  @Setter(lombok.AccessLevel.NONE)
  private String authenticatedToken;
  @Getter(lombok.AccessLevel.NONE)
  @Setter(lombok.AccessLevel.NONE)
  private UUID authenticatedUserId;

  /** Bind a credential to the identity returned by the authentication resolver. */
  public void setAuthenticated(User user, String token) {
    this.user = user;
    this.token = token;
    this.authenticatedUser = user;
    this.authenticatedToken = token;
    this.authenticatedUserId = user == null ? null : user.getId();
  }

  /** Only return a credential while the authenticated identity is still effective. */
  public String getDelegatedToken() {
    return user != null && user == authenticatedUser && authenticatedUserId != null
      && authenticatedUserId.equals(user.getId()) && token != null && token.equals(authenticatedToken)
      ? token : null;
  }

  public User getUser() {
    if (user == null) {
      user = new User();
      user.setId(UUID.randomUUID());
      user.setName("Anonymous");
      user.setUsername("anonymous@apized.com");
    }
    return user;
  }
}

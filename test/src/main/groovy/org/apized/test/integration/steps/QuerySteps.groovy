/*
 * Copyright 2022 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 */
package org.apized.test.integration.steps

import io.cucumber.datatable.DataTable
import io.cucumber.java.en.When
import io.restassured.response.Response

class QuerySteps extends AbstractSteps {
  @When('^I request the list at "([^"]+)" with query parameters$')
  void listWithQuery(String path, DataTable table) {
    def client = testRunner.getClient(context)
    table.asMap(String, String).each { key, value ->
      client.queryParam(key, value.contains('${') ? context.eval(value) : value)
    }
    Response response = client.get(context.eval(path) as String)
    context.addResponse('query', response.statusCode().intdiv(100) == 2,
      response.asString(), null, response.statusCode())
  }
}

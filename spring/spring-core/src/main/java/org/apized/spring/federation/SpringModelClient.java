package org.apized.spring.federation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apized.core.ApizedConfig;
import org.apized.core.FederationConfig;
import org.apized.core.context.ApizedContext;
import org.apized.core.error.exception.NotFoundException;
import org.apized.core.federation.ModelClient;
import org.apized.core.model.Model;
import org.apized.core.model.Page;
import org.apized.core.search.SearchTerm;
import org.apized.core.search.SortTerm;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public class SpringModelClient<T extends Model> implements ModelClient<T> {
  private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  private final String baseUrl;
  private final Class<T> type;
  private final ObjectMapper mapper;
  private final FederationConfig federation;

  public SpringModelClient(String modelBaseUrl, Class<T> type, ObjectMapper mapper, ApizedConfig config, String alias) {
    this.baseUrl = Objects.requireNonNull(modelBaseUrl, "modelBaseUrl");
    this.type = Objects.requireNonNull(type, "type");
    this.mapper = Objects.requireNonNull(mapper, "mapper");
    Objects.requireNonNull(config, "config");
    this.federation = alias == null || alias.isEmpty() ? null : config.getFederation().get(alias);
    if (alias != null && !alias.isEmpty() && federation == null) {
      throw new IllegalArgumentException("Unknown federation alias: " + alias);
    }
  }

  @Override
  @SuppressWarnings("unchecked")
  public Page<T> list(int page, int pageSize, List<SearchTerm> search, List<SortTerm> sort, List<String> fields) throws URISyntaxException, IOException, InterruptedException {
    List<String> query = new ArrayList<>();
    query.add(param("page", String.valueOf(page)));
    query.add(param("pageSize", String.valueOf(pageSize)));
    if (search != null && !search.isEmpty()) {
      query.add(param("search", search.stream().map(SpringModelClient::searchTerm).collect(Collectors.joining(","))));
    }
    if (sort != null && !sort.isEmpty()) {
      query.add(param("sort", sort.stream().map(it -> it.getField() + it.getDirection().getKey()).collect(Collectors.joining(","))));
    }
    String body = send("GET", null, null, fields, query);
    Map<String, Object> response = mapper.readValue(body, new TypeReference<Map<String, Object>>() {});
    Object content = response.get("content");
    if (!(content instanceof List<?> entries)) throw new IOException("Invalid federated page content");
    List<T> models = new ArrayList<>();
    for (Object entry : entries) {
      models.add(read(mapper.writeValueAsString(entry)));
    }
    return Page.<T>builder()
      .content(models)
      .page(pageValue(response, "page").intValue())
      .pageSize(pageValue(response, "pageSize").intValue())
      .totalPages(pageValue(response, "totalPages").intValue())
      .total(pageValue(response, "total").longValue())
      .build();
  }

  @Override
  public T get(UUID id, List<String> fields) throws URISyntaxException, IOException, InterruptedException {
    return read(send("GET", Objects.requireNonNull(id, "id"), null, fields, new ArrayList<>()));
  }

  @Override
  public T create(T value, List<String> fields) throws URISyntaxException, IOException, InterruptedException {
    return read(send("POST", null, write(value, false), fields, new ArrayList<>()));
  }

  @Override
  public T update(UUID id, T value, List<String> fields) throws URISyntaxException, IOException, InterruptedException {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(value, "value");
    if (value.getId() != null && !id.equals(value.getId())) throw new IllegalArgumentException("Model id does not match update id");
    return read(send("PUT", id, write(value, true), fields, new ArrayList<>()));
  }

  @Override
  public T delete(UUID id, List<String> fields) throws URISyntaxException, IOException, InterruptedException {
    return read(send("DELETE", Objects.requireNonNull(id, "id"), null, fields, new ArrayList<>()));
  }

  private String write(T value, boolean update) throws IOException {
    if (update && value._getModelMetadata().getTouched().isEmpty()) {
      throw new IllegalArgumentException("Remote update requires explicitly touched fields");
    }
    try (RemoteRequestContext ignored = update ? RemoteRequestContext.openUpdate() : RemoteRequestContext.open()) {
      return mapper.writeValueAsString(value);
    }
  }

  private static Number pageValue(Map<String, Object> response, String key) throws IOException {
    Object value = response.get(key);
    if (!(value instanceof Number number)) throw new IOException("Invalid federated page " + key);
    return number;
  }

  private T read(String body) throws IOException {
    if (body == null || body.isBlank()) return null;
    try (RemoteResponseContext ignored = RemoteResponseContext.open()) {
      return mapper.readValue(body, type);
    }
  }

  private String send(String method, UUID id, String body, List<String> fields, List<String> query) throws URISyntaxException, IOException, InterruptedException {
    if (fields != null && !fields.isEmpty()) query.add(param("fields", String.join(",", fields)));
    if (federation != null && federation.getQueryParams() != null) query.addAll(federation.getQueryParams());
    URI base = new URI(baseUrl);
    if (base.getFragment() != null) throw new IllegalArgumentException("Model URL must not contain a fragment");
    String path = base.getRawPath();
    if (id != null) path = (path.endsWith("/") ? path : path + "/") + id;
    String url = base.getScheme() + "://" + base.getRawAuthority() + path;
    List<String> allQuery = new ArrayList<>();
    if (base.getRawQuery() != null && !base.getRawQuery().isEmpty()) allQuery.add(base.getRawQuery());
    allQuery.addAll(query);
    if (!allQuery.isEmpty()) url += "?" + String.join("&", allQuery);
    HttpRequest.Builder request = HttpRequest.newBuilder(new URI(url)).timeout(Duration.ofSeconds(30));
    Map<String, String> headers = federation == null || federation.getHeaders() == null ? Map.of() : federation.getHeaders();
    String token = ApizedContext.provider == null ? null : ApizedContext.getSecurity().getDelegatedToken();
    if (token == null || token.isBlank() || token.chars().anyMatch(Character::isWhitespace)) {
      throw new IllegalStateException("A caller bearer token is required for federation");
    }
    headers.forEach((key, value) -> {
      if (!key.equalsIgnoreCase("Authorization")) request.header(key, value);
    });
    request.header("Authorization", "Bearer " + token);
    if (body != null) {
      if (headers.keySet().stream().noneMatch(it -> it.equalsIgnoreCase("Content-Type"))) request.header("Content-Type", "application/json");
      request.method(method, HttpRequest.BodyPublishers.ofString(body));
    } else {
      request.method(method, HttpRequest.BodyPublishers.noBody());
    }
    HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() == 404) throw new NotFoundException();
    if (response.statusCode() < 200 || response.statusCode() >= 300) {
      throw new IOException("Federated request failed with HTTP status " + response.statusCode());
    }
    return response.body();
  }

  private static String param(String key, String value) {
    return URLEncoder.encode(key, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private static String searchTerm(SearchTerm term) {
    String field = Objects.requireNonNull(term.getField(), "search field");
    String value = searchValue(Objects.requireNonNull(term.getValue(), "search value"));
    if (field.isEmpty() || value.isEmpty() || field.matches(".*[<>=!,~].*") || value.matches(".*[<>=!,~].*")) {
      throw new IllegalArgumentException("Search term cannot be represented unambiguously");
    }
    return field + Objects.requireNonNull(term.getOp(), "search operation").getKey() + value;
  }

  private static String searchValue(Object value) {
    if (value instanceof Iterable<?>) {
      List<String> values = new ArrayList<>();
      ((Iterable<?>) value).forEach(it -> values.add(String.valueOf(it)));
      return String.join(",", values);
    }
    return String.valueOf(value);
  }
}

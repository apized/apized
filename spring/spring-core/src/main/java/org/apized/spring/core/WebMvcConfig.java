package org.apized.spring.core;

import tools.jackson.databind.module.SimpleModule;
import org.apized.core.model.Model;
import org.apized.spring.federation.FederationResolver;
import org.apized.spring.server.serde.ModelDeserializer;
import org.apized.spring.server.serde.ModelSerializer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.CacheControl;
import org.springframework.web.filter.ShallowEtagHeaderFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.WebContentInterceptor;

import java.util.List;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
  @Bean
  @SuppressWarnings({"unchecked", "rawtypes"})
  public SimpleModule apizedModelModule(List<ModelDeserializer<? extends Model>> deserializers, @Lazy FederationResolver resolver) {
    SimpleModule module = new SimpleModule("ApizedModel");
    module.addSerializer(new ModelSerializer(resolver));
    for (ModelDeserializer<? extends Model> deserializer : deserializers) {
      module.addDeserializer((Class) deserializer.getType(), deserializer);
    }
    return module;
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry
      .addMapping("/**")
      .allowedOriginPatterns("*")
      .allowedMethods("GET", "PUT", "POST", "PATCH", "DELETE", "OPTIONS")
      .allowCredentials(true);
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    WebContentInterceptor cache = new WebContentInterceptor();
    cache.setCacheControl(CacheControl.noCache().cachePrivate());
    registry.addInterceptor(cache);
  }

  @Bean
  public FilterRegistrationBean<ShallowEtagHeaderFilter> shallowEtagHeaderFilter() {
    FilterRegistrationBean<ShallowEtagHeaderFilter> frb = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
    frb.addUrlPatterns("/**");
    frb.setOrder(Integer.MIN_VALUE);
    return frb;
  }
}

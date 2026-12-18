package com.github.harisherdiansyah.taskflowapi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.github.harisherdiansyah.taskflowapi.project.ActiveProjectInterceptor;

import lombok.RequiredArgsConstructor;

/**
 * Registers MVC interceptors scoped specifically to project endpoints.
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

  private final ActiveProjectInterceptor activeProjectInterceptor;

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(activeProjectInterceptor)
        .addPathPatterns("/api/projects/**");
  }
}

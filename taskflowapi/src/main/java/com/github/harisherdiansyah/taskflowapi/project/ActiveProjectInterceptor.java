package com.github.harisherdiansyah.taskflowapi.project;

import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Express-style route middleware that blocks mutating requests on archived
 * projects for endpoints annotated with {@link RequireActiveProject}.
 */
@Component
@RequiredArgsConstructor
public class ActiveProjectInterceptor implements HandlerInterceptor {

  private final ProjectRepository projectRepo;

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!(handler instanceof HandlerMethod handlerMethod)) {
      return true;
    }

    boolean requiresActive = handlerMethod.hasMethodAnnotation(RequireActiveProject.class)
        || handlerMethod.getBeanType().isAnnotationPresent(RequireActiveProject.class);
    if (!requiresActive) {
      return true;
    }

    Object attribute = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
    if (!(attribute instanceof Map<?, ?> uriVariables)) {
      return true;
    }

    Object rawCodePrefix = uriVariables.get("codePrefix");
    if (!(rawCodePrefix instanceof String codePrefix) || !StringUtils.hasText(codePrefix)) {
      return true;
    }

    Project project = projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));

    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is archived and cannot be modified.", codePrefix));
    }

    return true;
  }
}

package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;

@ExtendWith(MockitoExtension.class)
class ActiveProjectInterceptorTest {

  @Mock
  private ProjectRepository projectRepo;

  private ActiveProjectInterceptor interceptor;
  private DummyController controller;

  @BeforeEach
  void setUp() {
    interceptor = new ActiveProjectInterceptor(projectRepo);
    controller = new DummyController();
  }

  @Test
  void preHandle_allowsNonAnnotatedMethodWithoutQueryingProject() throws Exception {
    Method method = DummyController.class.getMethod("readOnly");
    HandlerMethod handlerMethod = new HandlerMethod(controller, method);
    MockHttpServletRequest request = requestWithCodePrefix("TFC");

    assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handlerMethod));
    verifyNoInteractions(projectRepo);
  }

  @Test
  void preHandle_allowsActiveProjectAndRejectsArchivedOrMissingProject() throws Exception {
    Method method = DummyController.class.getMethod("mutate", String.class, UpdateProjectRequest.class, UserPrincipal.class);
    HandlerMethod handlerMethod = new HandlerMethod(controller, method);
    MockHttpServletRequest request = requestWithCodePrefix("TFC");

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(
        Project.builder().codePrefix("TFC").status(ProjectStatus.on_going).build()));
    assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handlerMethod));

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(
        Project.builder().codePrefix("TFC").status(ProjectStatus.archived).build()));
    assertThrows(
        ForbiddenException.class,
        () -> interceptor.preHandle(request, new MockHttpServletResponse(), handlerMethod));

    MockHttpServletRequest missingRequest = requestWithCodePrefix("NONE");
    when(projectRepo.findByCodePrefix("NONE")).thenReturn(Optional.empty());
    assertThrows(
        DataNotFoundException.class,
        () -> interceptor.preHandle(missingRequest, new MockHttpServletResponse(), handlerMethod));
  }

  private MockHttpServletRequest requestWithCodePrefix(String codePrefix) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("codePrefix", codePrefix));
    return request;
  }

  static class DummyController {
    public void readOnly() {
    }

    @RequireActiveProject
    public void mutate(String codePrefix, UpdateProjectRequest req, UserPrincipal user) {
    }
  }
}

package com.github.harisherdiansyah.taskflowapi.common.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ClassPathResource;
import org.springframework.web.util.HtmlUtils;

/**
 * Loads and renders shared HTML email templates from classpath resources.
 */
public final class EmailTemplates {

  private static final String ACTION_EMAIL_PATH = "templates/email/action-email.html";
  private static final String ACTION_EMAIL_TEMPLATE = loadTemplate(ACTION_EMAIL_PATH);

  private EmailTemplates() {
  }

  /**
   * Renders the shared action-card HTML email with escaped dynamic values.
   */
  public static String renderActionEmail(
      String title,
      String bodyText,
      String buttonText,
      String actionLink) {
    return ACTION_EMAIL_TEMPLATE
        .replace("{{title}}", escape(title))
        .replace("{{body}}", escape(bodyText))
        .replace("{{buttonText}}", escape(buttonText))
        .replace("{{actionLink}}", escape(actionLink));
  }

  private static String escape(String value) {
    return value == null ? "" : HtmlUtils.htmlEscape(value);
  }

  private static String loadTemplate(String path) {
    ClassPathResource resource = new ClassPathResource(path);
    try (InputStream stream = resource.getInputStream()) {
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to load email template: " + path, ex);
    }
  }
}

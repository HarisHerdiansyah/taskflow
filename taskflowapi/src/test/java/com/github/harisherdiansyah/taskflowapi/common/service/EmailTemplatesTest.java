package com.github.harisherdiansyah.taskflowapi.common.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EmailTemplatesTest {

  @Test
  void renderActionEmail_interpolatesAndEscapesHtml() {
    String html = EmailTemplates.renderActionEmail(
        "Invite <script>alert(1)</script>",
        "Join project & collaborate",
        "Accept",
        "http://localhost:3000/invitations/abc");

    assertFalse(html.contains("<script>"));
    assertFalse(html.contains("{{title}}"));
    assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    assertTrue(html.contains("Join project &amp; collaborate"));
    assertTrue(html.contains("http://localhost:3000/invitations/abc"));
  }
}

package com.github.harisherdiansyah.taskflowapi.common.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {
  @Value("${app.mail.from:no-reply@taskflow.local}")
  private String mailFrom;

  private final JavaMailSender mailSender;

  /**
   * Dispatches an HTML email asynchronously using the configured SMTP sender
   * address.
   */
  @Async
  public void sendEmail(SendEmailDTO sendEmailDTO) {
    try {
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
      helper.setFrom(mailFrom);
      helper.setTo(sendEmailDTO.to());
      helper.setSubject(sendEmailDTO.subject());
      helper.setText(sendEmailDTO.content(), true);

      mailSender.send(message);
    } catch (MessagingException | MailException ex) {
      log.error("Failed to send email to {}: {}", sendEmailDTO.to(), ex.getMessage(), ex);
    }
  }
}

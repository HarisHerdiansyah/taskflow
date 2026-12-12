package com.github.harisherdiansyah.taskflowapi.common.service;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EmailService {
  private final JavaMailSender mailSender;

  @Async
  public void sendEmail(SendEmailDTO sendEmailDTO) {
    try {
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
      helper.setFrom("noreply@taskflow.com");
      helper.setTo(sendEmailDTO.to());
      helper.setSubject(sendEmailDTO.subject());
      helper.setText(sendEmailDTO.content(), true);

      mailSender.send(message);
    } catch (MessagingException ex) {
      System.err.println(ex.getMessage());
    }
  }
}

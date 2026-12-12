package com.github.harisherdiansyah.taskflowapi.auth.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class AuthDtoValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  void registerRequest_acceptsValidInput() {
    var request = new RegisterRequest(
        "harisdev",
        "Haris",
        "Herdiansyah",
        "haris@example.com",
        "Str0ng!Pass");

    assertTrue(validator.validate(request).isEmpty());
  }

  @Test
  void registerRequest_rejectsInvalidLengthEmailAndWeakPasswords() {
    assertFalse(validator.validate(new RegisterRequest("short77", "Har", "Her", "haris@example.com", "Str0ng!Pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("a".repeat(101), "Har", "Her", "haris@example.com", "Str0ng!Pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Ha", "Her", "haris@example.com", "Str0ng!Pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "He", "haris@example.com", "Str0ng!Pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "not-an-email", "Str0ng!Pass")).isEmpty());

    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "haris@example.com", "str0ng!pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "haris@example.com", "STR0NG!PASS")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "haris@example.com", "Strong!Pass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "haris@example.com", "Str0ngPass")).isEmpty());
    assertFalse(validator.validate(new RegisterRequest("harisdev", "Har", "Her", "haris@example.com", "St0!a")).isEmpty());
  }

  @Test
  void loginRequest_validatesEmailAndRequiredPassword() {
    assertTrue(validator.validate(new LoginRequest("haris@example.com", "anypass")).isEmpty());
    assertFalse(validator.validate(new LoginRequest("bad-email", "anypass")).isEmpty());
    assertFalse(validator.validate(new LoginRequest("haris@example.com", "  ")).isEmpty());
  }

  @Test
  void forgotPasswordRequest_validatesEmail() {
    assertTrue(validator.validate(new ForgotPasswordRequest("haris@example.com")).isEmpty());
    assertFalse(validator.validate(new ForgotPasswordRequest("bad-email")).isEmpty());
    assertFalse(validator.validate(new ForgotPasswordRequest("")).isEmpty());
  }

  @Test
  void resetPasswordRequest_appliesSamePasswordComplexityAsRegister() {
    assertTrue(validator.validate(new ResetPasswordRequest("reset-token", "Str0ng!Pass")).isEmpty());
    assertFalse(validator.validate(new ResetPasswordRequest("reset-token", "weakpass")).isEmpty());
    assertFalse(validator.validate(new ResetPasswordRequest("", "Str0ng!Pass")).isEmpty());
  }
}


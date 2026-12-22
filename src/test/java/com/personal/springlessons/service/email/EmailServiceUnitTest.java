package com.personal.springlessons.service.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.personal.springlessons.exception.SpringLessonsApplicationException;
import com.personal.springlessons.model.dto.external.AccountDTO;
import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class EmailServiceUnitTest {

  private static final AccountDTO ACCOUNT =
      new AccountDTO("account-42", "Ada", "Lovelace", "British", "ada.lovelace@example.com",
          "+44-20-0000-0000", "12 St James's Square", "Mathematician", null);

  @Mock
  private JavaMailSender javaMailSender;

  private TestObservationRegistry observationRegistry;

  private EmailService emailService;

  @BeforeEach
  void setUp() {
    this.observationRegistry = TestObservationRegistry.create();
    this.emailService = new EmailService(this.javaMailSender, this.observationRegistry);
  }

  @Test
  void givenAccount_whenSendEmail_thenLogsContainAccountIdOnly(CapturedOutput output) {
    this.emailService.sendEmail(ACCOUNT);

    verify(this.javaMailSender).send(any(SimpleMailMessage.class));
    assertThat(output).contains("Sending email to account: 'account-42'")
        .contains("Email notified to account: 'account-42'")
        .doesNotContain(ACCOUNT.email(), ACCOUNT.phone(), ACCOUNT.address(), ACCOUNT.surname());
  }

  @Test
  void givenCurrentObservation_whenSendEmail_thenObservationContainsAccountIdOnly() {
    Observation.createNotStarted("email.send", this.observationRegistry)
        .observe(() -> this.emailService.sendEmail(ACCOUNT));

    TestObservationRegistryAssert.assertThat(this.observationRegistry).hasSingleObservationThat()
        .hasHighCardinalityKeyValue(Constants.SPAN_KEY_ID_ACCOUNT, ACCOUNT.id())
        .satisfies(context -> assertThat(context.getAllKeyValues()).extracting(KeyValue::getValue)
            .doesNotContain(ACCOUNT.email(), ACCOUNT.phone(), ACCOUNT.address()));
  }

  @Test
  void givenMailSenderFailure_whenSendEmail_thenExceptionMessageContainsAccountIdOnly() {
    doThrow(new MailSendException("SMTP server unavailable")).when(this.javaMailSender)
        .send(any(SimpleMailMessage.class));

    SpringLessonsApplicationException exception = assertThrows(
        SpringLessonsApplicationException.class, () -> this.emailService.sendEmail(ACCOUNT));

    assertThat(exception).hasMessage("Failed to send email to account: account-42");
    TestObservationRegistryAssert.assertThat(this.observationRegistry).doesNotHaveAnyObservation();
  }
}

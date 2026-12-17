package com.vftech.fluxopro.notification;

import com.vftech.fluxopro.notification.service.PasswordResetMailer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PasswordResetMailerTest {

    @Mock
    JavaMailSender mail;

    @Test
    void sendsTheResetLinkToTheUser() {
        PasswordResetMailer mailer = new PasswordResetMailer(mail, "no-reply@fluxopro.test", "https://app.fluxopro.test");

        mailer.send("maria@empresa.com", "Maria", "tok123");

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getFrom()).isEqualTo("no-reply@fluxopro.test");
        assertThat(sent.getValue().getTo()).containsExactly("maria@empresa.com");
        assertThat(sent.getValue().getText())
                .contains("Maria")
                .contains("https://app.fluxopro.test/redefinir-senha?token=tok123")
                .contains("30 minutos");
    }
}

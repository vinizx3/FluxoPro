package com.vftech.fluxopro.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetMailer {

    private final JavaMailSender mail;
    private final String from;
    private final String frontendUrl;

    public PasswordResetMailer(JavaMailSender mail, @Value("${app.mail.from}") String from, @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.mail = mail;
        this.from = from;
        this.frontendUrl = frontendUrl;
    }

    public void send(String to, String name, String rawToken) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("FluxoPro: redefinir sua senha");
        message.setText(body(name, frontendUrl + "/redefinir-senha?token=" + rawToken));
        mail.send(message);
    }

    private static String body(String name, String link) {
        return "Olá, " + name + "!\n\n"
                + "Recebemos um pedido para redefinir a senha da sua conta no FluxoPro. "
                + "Use o link abaixo para criar uma nova senha. Ele vale por 30 minutos e só funciona uma vez:\n\n"
                + link + "\n\n"
                + "Se você não pediu isso, ignore este e-mail: sua senha continua a mesma.";
    }
}

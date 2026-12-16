package com.streamflix.api.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class ActivationMailer
{
    private static final String SENDER = "no-reply@streamflix.example";
    private static final String SUBJECT = "Activate your StreamFlix account";
    private final JavaMailSender mailSender;
    private final String webUrl;

    public ActivationMailer(JavaMailSender mailSender, @Value("${streamflix.web-url}") String webUrl)
    {
        this.mailSender = mailSender;
        this.webUrl = webUrl;
    }

    public void sendActivationMail(String email, String token)
    {
        String link = this.webUrl + "/#verify?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(SENDER);
        message.setTo(email);
        message.setSubject(SUBJECT);
        message.setText("Welcome to StreamFlix!\n\n"
                + "Open this link within 24 hours to activate your account:\n"
                + link + "\n\n"
                + "If you did not create this account, you can ignore this email.");

        this.mailSender.send(message);
    }
}

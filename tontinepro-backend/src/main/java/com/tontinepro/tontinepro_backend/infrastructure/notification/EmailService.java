package com.tontinepro.tontinepro_backend.infrastructure.notification;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    /** Null si spring.mail.host n'est pas configuré. */
    private final JavaMailSender mailSender;
    private final EmailLayout layout;

    @Value("${spring.mail.from:noreply@tontinepro.com}")
    private String from;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender, EmailLayout layout) {
        this.mailSender = mailSender;
        this.layout = layout;
    }

    /**
     * Envoie un email de manière asynchrone, en version HTML (mise en page
     * TontinePro) avec le texte brut en alternative.
     * Un échec n'est jamais propagé — il est uniquement journalisé.
     */
    @Async("notificationExecutor")
    public void envoyer(String destinataire, String sujet, String corps) {
        if (mailSender == null) {
            log.warn("Email non configuré — ignoré. À: {} | Sujet: {}", destinataire, sujet);
            return;
        }
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setFrom(from, "TontinePro");
            helper.setTo(destinataire);
            helper.setSubject("[TontinePro] " + sujet);
            helper.setText(corps, layout.html(sujet, corps));
            mailSender.send(msg);
            log.debug("Email envoyé à {}", destinataire);
        } catch (MessagingException | MailException | java.io.UnsupportedEncodingException e) {
            log.error("Échec envoi email à {} — {}", destinataire, e.getMessage());
        }
    }
}

package br.com.medclinic.infrastructure;

import br.com.medclinic.application.InvitationMail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpInvitationMail implements InvitationMail {
    private final JavaMailSender sender;
    private final String from;

    public SmtpInvitationMail(JavaMailSender sender, @Value("${clinic.mail-from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(String recipient, String link) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject("Convite de acesso — Med Clinic");
        message.setText(
                "Você foi convidado a acessar o Med Clinic. Defina sua senha pelo link abaixo, válido por 48 horas:\n\n"
                        + link + "\n\nSe não esperava este convite, ignore esta mensagem.");
        sender.send(message);
    }
}

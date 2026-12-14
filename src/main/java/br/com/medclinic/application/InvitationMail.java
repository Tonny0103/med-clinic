package br.com.medclinic.application;

public interface InvitationMail {
    void send(String recipient, String link);
}

package com.stockpilot.service;

import com.stockpilot.database.SmtpConfig;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.Properties;

public class SmtpEmailSender implements EmailSender {
    private final SmtpConfig config;
    public SmtpEmailSender(SmtpConfig config){this.config=config;}
    @Override public void send(String recipient,String subject,String body) {
        Properties properties=new Properties();
        properties.put("mail.smtp.auth","true");
        properties.put("mail.smtp.starttls.enable","true");
        properties.put("mail.smtp.host",config.host());
        properties.put("mail.smtp.port",Integer.toString(config.port()));
        properties.put("mail.smtp.connectiontimeout","10000");
        properties.put("mail.smtp.timeout","10000");
        properties.put("mail.smtp.writetimeout","10000");
        Session session=Session.getInstance(properties,new jakarta.mail.Authenticator(){
            @Override protected PasswordAuthentication getPasswordAuthentication(){
                return new PasswordAuthentication(config.username(),config.password().replace(" ",""));
            }
        });
        try {
            MimeMessage message=new MimeMessage(session);
            message.setFrom(new InternetAddress(config.sender()));
            message.setRecipients(Message.RecipientType.TO,InternetAddress.parse(recipient,false));
            message.setSubject(subject,"UTF-8");
            message.setText(body,"UTF-8");
            Transport.send(message);
        } catch(Exception exception) {
            throw new EmailDeliveryException("The recovery email could not be sent. Check the local Gmail SMTP settings and try again.",exception);
        }
    }
}

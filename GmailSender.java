package com.example.smartmotoristandcyclistsafetyapplication;

import android.os.AsyncTask;
import android.util.Log;

import java.util.List;
import java.util.Properties;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

public class GmailSender {

    private final String fromEmail;
    private final String appPassword;

    public GmailSender(String fromEmail, String appPassword) {
        this.fromEmail = fromEmail;
        this.appPassword = appPassword;
    }

    public void sendEmail(List<String> toEmails, String subject, String body) {
        new SendMailTask(toEmails, subject, body).execute();
    }

    private class SendMailTask extends AsyncTask<Void, Void, Void> {

        private final List<String> toEmails;
        private final String subject;
        private final String body;

        SendMailTask(List<String> toEmails, String subject, String body) {
            this.toEmails = toEmails;
            this.subject = subject;
            this.body = body;
        }

        @Override
        protected Void doInBackground(Void... voids) {
            try {
                Properties props = new Properties();
                props.put("mail.smtp.auth", "true");
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.host", "smtp.gmail.com");
                props.put("mail.smtp.port", "587"); // TLS

                Session session = Session.getInstance(props, new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(fromEmail, appPassword);
                    }
                });

                for (String toEmail : toEmails) {
                    Message message = new MimeMessage(session);
                    message.setFrom(new InternetAddress(fromEmail));
                    message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
                    message.setSubject(subject);
                    message.setText(body);

                    Transport.send(message);
                    Log.d("GmailSender", "Email sent to: " + toEmail);
                }

            } catch (Exception e) {
                Log.e("GmailSender", "Email sending failed", e);
            }
            return null;
        }
    }
}
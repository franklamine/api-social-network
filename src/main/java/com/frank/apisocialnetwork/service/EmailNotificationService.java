package com.frank.apisocialnetwork.service;

import com.frank.apisocialnetwork.entity.Validation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
@Service
public class EmailNotificationService {

//    private final JavaMailSender javaMailSender;
    private final RestClient brevoRestClient;


    @Value("${brevo.api-key}")
    private String apiKey;

    @Value("${brevo.sender-email}")
    private String senderEmail;

    @Value("${brevo.sender-name}")
    private String senderName;

    @Value("${brevo.template-id}")
    private Long templateId;


    public void sendOtp(Validation validation) {

        Map<String, Object> params = Map.of(
                "name", validation.getUtilisateur().getPrenom(),
                "otp", validation.getCode(),
                "expirationMinutes", 10);

        Map<String, Object> body = Map.of(
                "sender", Map.of("email", senderEmail, "name", senderName),
                "to", List.of(Map.of("email", validation.getUtilisateur().getEmail())),
                "templateId", templateId,
                "params", params);

        brevoRestClient.post()
                .uri("/smtp/email")
                .body(body)
                .retrieve()
                .toBodilessEntity();

    }

//    public void sendCode(Validation validation) {
//        SimpleMailMessage message = new SimpleMailMessage();
//        message.setFrom("fokamfranklamine@gmail.com");
//        message.setTo(validation.getUtilisateur().getEmail());
//        message.setSubject("Code de vérification");
//        message.setText("Bonjour votre code de vérification est: " + validation.getCode());
//
//        javaMailSender.send(message);
//        log.info("mail envoyé a " + validation.getUtilisateur().getEmail());
//    }
}

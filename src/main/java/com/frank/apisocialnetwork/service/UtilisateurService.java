package com.frank.apisocialnetwork.service;

import com.frank.apisocialnetwork.dto.AuthResponseDTO;
import com.frank.apisocialnetwork.dto.AuthentificationDTO;
import com.frank.apisocialnetwork.dto.UserProfileDTO;
import com.frank.apisocialnetwork.dto.UserSummaryDTO;
import com.frank.apisocialnetwork.entity.*;
import com.frank.apisocialnetwork.enumerateur.TypeRole;
import com.frank.apisocialnetwork.exception.ApiSocialNetworkException;
import com.frank.apisocialnetwork.repository.PublicationRepository;
import com.frank.apisocialnetwork.repository.UtilisteurRepository;
import com.frank.apisocialnetwork.repository.ValidationRepository;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Slf4j
@Transactional
@AllArgsConstructor
@Service
public class UtilisateurService {

    private UtilisteurRepository utilisateurRepository;
    private PasswordEncoder passwordEncoder;
    private CodeVerificationService codeVerificationService;
    private ValidationRepository validationRepository;
    private AuthenticationManager authenticationManager;
    private TokenService tokenService;
    private LikePostService likePostService;
    private PublicationRepository publicationRepository;


    public ResponseEntity<String> inscription(Utilisateur utilisateur) {
        Optional<Utilisateur> utilisateurOptional = utilisateurRepository.findByEmail(utilisateur.getEmail());
        if (utilisateurOptional.isPresent()) {
            Utilisateur utilisateurExistant = utilisateurOptional.get();
            // Compte déjà activé
            if (utilisateurExistant.isActif()) {
                throw new ApiSocialNetworkException("Cet utilisateur possède déjà un compte actif.", HttpStatus.CONFLICT);
            }
            // Compte existant mais non activé
            return new ResponseEntity<>(utilisateurExistant.getEmail(), HttpStatus.OK);
        }

        utilisateur.setMotDePasse(passwordEncoder.encode(utilisateur.getMotDePasse()));
        utilisateur.setMotDePasseConfirmation(passwordEncoder.encode(utilisateur.getMotDePasseConfirmation()));
        utilisateur.setRole(new Role());
        utilisateur.getRole().setTypeRole(TypeRole.UTILISATEUR);
        utilisateur.setProfile(new Profile());
        utilisateur.getProfile().setUtilisateur(utilisateur);

        utilisateur = utilisateurRepository.save(utilisateur);

        codeVerificationService.genereratedAndSendCode(utilisateur);

        return new ResponseEntity<>(utilisateur.getEmail(), HttpStatus.CREATED);
    }

    public ResponseEntity<String> activation(Map<String, String> codeActivation) {
        Validation validation = codeVerificationService.getValidationByCode(codeActivation.get("code"));
        if (Instant.now().isAfter(validation.getExpiration())) {
            throw new ApiSocialNetworkException("Le code d'activation a expiré. Veuillez en demander un nouveau.", HttpStatus.GONE);
        }
        Optional<Utilisateur> utilisateurAActiver = utilisateurRepository.findById(validation.getUtilisateur().getId());
        if (utilisateurAActiver.isEmpty()) {
            throw new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND); //pas util ici pour l'utilisateur
        }
        utilisateurAActiver.get().setActif(true);
        utilisateurRepository.save(utilisateurAActiver.get());
        validationRepository.delete(validation);
        return new ResponseEntity<>("cher " + utilisateurAActiver.get().getPrenom() + " votre compte a été activé .", HttpStatus.OK);
    }

    public ResponseEntity<String> nouveauCodeActivation(Map<String, String> email) {
        Optional<Utilisateur> utilisateur = utilisateurRepository.findByEmail(email.get("email"));
        if (utilisateur.isEmpty()) {
            throw new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND);
        }
        codeVerificationService.genereratedAndSendCode(utilisateur.get());

        return new ResponseEntity<>("Votre nouveau code d'activation a été envoyé a cet email:" + email, HttpStatus.OK);
    }


    public ResponseEntity<AuthResponseDTO> connexion(AuthentificationDTO authentificationDTO, HttpServletResponse response) {

        try {
            Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(authentificationDTO.email(), authentificationDTO.motDePasse()));

            if (!authentication.isAuthenticated()) {
                throw new BadCredentialsException("Authentification échouée");
            }

            Utilisateur utilisateur = utilisateurRepository.findByEmail(authentificationDTO.email()).orElseThrow();
//            Cookie cookie = new Cookie("refreshToken", tokenService.generateToken(authentificationDTO.email(), false));
//            cookie.setHttpOnly(true);
//            cookie.setPath("/frank-api");
//            cookie.setMaxAge(7 * 24 * 60 * 60);
//            response.addCookie(cookie);
            ResponseCookie cookies = ResponseCookie.from("refreshToken", tokenService.generateToken(authentificationDTO.email(), false))
                    .httpOnly(true)
                    .secure(true)
                    .path("/frank-api")
                    .maxAge(7 * 24 * 60 * 60)
                    .sameSite("None")
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookies.toString());

            UserSummaryDTO userSummary = new UserSummaryDTO(
                    utilisateur.getId(),
                    utilisateur.getNom(),
                    utilisateur.getPrenom(),
                    utilisateur.getEmail(),
                    utilisateur.getProfile().getUrlPhotoProfile()
            );

            AuthResponseDTO authResponseDTO = new AuthResponseDTO(tokenService.generateToken(authentificationDTO.email(), true), userSummary);

            return new ResponseEntity<>(authResponseDTO, HttpStatus.OK);

        } catch (BadCredentialsException e) {
            throw new ApiSocialNetworkException("Email ou mot de passe invalide", HttpStatus.UNAUTHORIZED);

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de l'authentification", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public ResponseEntity<String> deconnexion(Map<String, String> refreshToken) {

        ResponseCookie cookies = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(true)
                .path("/frank-api")
                .maxAge(0)
                .sameSite("None")
                .build();

        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookies.toString()).body("Déconnexion réussie");

    }

    public ResponseEntity<String> modifierMotDePasse(Map<String, String> username) {
        Optional<Utilisateur> utilisateur = utilisateurRepository.findByEmail(username.get("email"));
        if (utilisateur.isEmpty()) {
            throw new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND);
        }
        codeVerificationService.genereratedAndSendCode(utilisateur.get());
        return new ResponseEntity<>("un code de verification vous a été envoyé par email", HttpStatus.OK);
    }

    public ResponseEntity<String> nouveauMotDePasse(Map<String, String> parametres) {
        Validation validation = codeVerificationService.getValidationByCode(parametres.get("code"));
        if (Instant.now().isAfter(validation.getExpiration())) {
            throw new ApiSocialNetworkException("Le code d'activation a expiré. Veuillez en demander un nouveau.", HttpStatus.GONE);
        }
        Optional<Utilisateur> utilisateurAModifierMotDePasse = utilisateurRepository.findById(validation.getUtilisateur().getId());
        if (utilisateurAModifierMotDePasse.isEmpty()) {
            throw new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND); //pas util ici pour l'utilisateur
        }

        String nouveauMotDePasse = parametres.get("nouveauMotDePasse");
        String confirmation = parametres.get("confirmationMotDePasse");

        if (!nouveauMotDePasse.equals(confirmation)) {
            throw new ApiSocialNetworkException("Les mots de passe ne correspondent pas.", HttpStatus.BAD_REQUEST);
        }

        utilisateurAModifierMotDePasse.get().setMotDePasse(passwordEncoder.encode(nouveauMotDePasse));
        utilisateurRepository.save(utilisateurAModifierMotDePasse.get());
        validationRepository.delete(validation);
        return new ResponseEntity<>("cher " + utilisateurAModifierMotDePasse.get().getPrenom() + " votre mot de pass a été réinitialisé.", HttpStatus.OK);
    }


    public ResponseEntity<UserSummaryDTO> getConnectedUser() {

        Utilisateur userConnected = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        UserSummaryDTO userSummaryDTO = new UserSummaryDTO(
                userConnected.getId(),
                userConnected.getNom(),
                userConnected.getPrenom(),
                userConnected.getEmail(),
                userConnected.getProfile().getUrlPhotoProfile()
        );

        return new ResponseEntity<>(userSummaryDTO, HttpStatus.OK);

    }


    public ResponseEntity<UserProfileDTO> getUserProfileById(Integer id) {
        log.info(id.toString());
        Utilisateur userConnected = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Utilisateur userProfile = utilisateurRepository
                .findById(id)
                .orElseThrow(() -> new ApiSocialNetworkException("Utilisateur non trouvé", HttpStatus.NOT_FOUND));

        Profile profile = userProfile.getProfile();
        UserProfileDTO userProfileDTO = new UserProfileDTO(
                userProfile.getId(),
                userProfile.getNom(),
                userProfile.getPrenom(),
                profile.getUrlPhotoProfile(),
                profile.getUrlPhotoCouverture(),
                profile.getBio(),
                publicationRepository.countByUtilisateurId(id),
                userProfile.getFollowers().size(),
                userProfile.getSuivis().size(),
                likePostService.getTotalLikesByUser(id),
                userProfile.getId().equals(userConnected.getId()),
                userProfile.getFollowers().contains(userConnected)
        );

        return new ResponseEntity<>(userProfileDTO, HttpStatus.OK);
    }


    public ResponseEntity<String> deleteUserById(Integer id) {
        utilisateurRepository.deleteById(id);
        return new ResponseEntity<>("utilisateur supprimer", HttpStatus.OK);
    }

    public Long followUser(Integer userIdToFollow, Utilisateur userConnected) {

        Utilisateur userConnectedFromDB = utilisateurRepository.findById(userConnected.getId())
                .orElseThrow(() -> new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND));
        Utilisateur userToFollow = utilisateurRepository.findById(userIdToFollow)
                .orElseThrow(() -> new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND));

        // Empêcher de se suivre soi-même
        if (userToFollow.getId().equals(userConnectedFromDB.getId())) {
            throw new ApiSocialNetworkException("Vous ne pouvez pas vous suivre vous meme", HttpStatus.BAD_REQUEST);
        }

        // Empêcher de suivre deux fois
        if (userConnectedFromDB.getSuivis().contains(userToFollow)) {
            throw new ApiSocialNetworkException("Vous suivez deja cette personne", HttpStatus.CONFLICT);

        }

        userConnectedFromDB.getSuivis().add(userToFollow);
        userToFollow.getFollowers().add(userConnectedFromDB);
        utilisateurRepository.save(userConnectedFromDB);
        utilisateurRepository.save(userToFollow);

        return (long) userConnectedFromDB.getSuivis().size();
    }

    public Long unFollowUser(Integer userIdToUnFollow, Utilisateur userConnected) {
        Utilisateur userConnectedFromDB = utilisateurRepository.findById(userConnected.getId())
                .orElseThrow(() -> new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND));
        Utilisateur userToUnFollow = utilisateurRepository.findById(userIdToUnFollow)
                .orElseThrow(() -> new ApiSocialNetworkException("Utilisateur n'existe pas", HttpStatus.NOT_FOUND));

        // Empêcher de se suivre soi-même
        if (userToUnFollow.getId().equals(userConnectedFromDB.getId())) {
            throw new ApiSocialNetworkException("Vous ne pouvez pas vous suivre vous meme", HttpStatus.BAD_REQUEST);
        }

        // Empêcher de unfoloow une personne quon ne suit pas
        if (!userConnectedFromDB.getSuivis().contains(userToUnFollow)) {
            throw new ApiSocialNetworkException("Vous ne suivez pas cette personne", HttpStatus.CONFLICT);
        }

        userConnectedFromDB.getSuivis().remove(userToUnFollow);
        userToUnFollow.getFollowers().remove(userConnectedFromDB);
        utilisateurRepository.save(userConnectedFromDB);
        utilisateurRepository.save(userToUnFollow);

        return (long) userConnectedFromDB.getSuivis().size();
    }
}


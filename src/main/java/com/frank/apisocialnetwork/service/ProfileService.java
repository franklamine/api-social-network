package com.frank.apisocialnetwork.service;

import com.frank.apisocialnetwork.entity.Profile;
import com.frank.apisocialnetwork.entity.Utilisateur;
import com.frank.apisocialnetwork.exception.ApiSocialNetworkException;
import com.frank.apisocialnetwork.repository.ProfileRepository;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;


@AllArgsConstructor
@Service
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final CloudinaryService cloudinaryService;


    public ResponseEntity<String> addOrUpdatePhotoProfile(MultipartFile photoProfile) {

        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

            if (photoProfile == null || photoProfile.isEmpty() || photoProfile.getContentType() == null || !photoProfile.getContentType().startsWith("image/")) {
                return ResponseEntity.badRequest().body("Image invalide");
            }

            Profile profile = utilisateur.getProfile();

            // Upload de la nouvelle image
            CloudinaryService.UploadResult result = cloudinaryService.uploadFile(photoProfile);

            // Suppression de l'ancienne image
            if (profile.getPublicIdPhotoProfile() != null) {
                cloudinaryService.deleteFile(profile.getPublicIdPhotoProfile(), "image");
            }

            // Mise à jour du profil
            profile.setUrlPhotoProfile(result.url());
            profile.setPublicIdPhotoProfile(result.publicId());

            profileRepository.save(profile);

            return ResponseEntity.status(HttpStatus.CREATED).body(result.url());

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de la mise à jour de la photo de profil", HttpStatus.BAD_REQUEST);
        }
    }


    public ResponseEntity<String> deletePhotoProfile() {

        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

            Profile profile = utilisateur.getProfile();

            // Suppression dans Cloudinary
            cloudinaryService.deleteFile(profile.getPublicIdPhotoProfile(), "image");

            // Suppression dans la base de données
            profile.setUrlPhotoProfile(null);
            profile.setPublicIdPhotoProfile(null);

            profileRepository.save(profile);

            return ResponseEntity.ok("Photo de profil supprimée avec succès !");

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de la suppression de la photo de profil", HttpStatus.BAD_REQUEST);
        }
    }


    public ResponseEntity<String> addOrUpdatephotoCouverture(MultipartFile photoCouverture) {

        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

            if (photoCouverture == null || photoCouverture.isEmpty() || photoCouverture.getContentType() == null || !photoCouverture.getContentType().startsWith("image/")) {
                return ResponseEntity.badRequest().body("Image invalide");
            }

            Profile profile = utilisateur.getProfile();

            // Upload de la nouvelle couverture
            CloudinaryService.UploadResult result = cloudinaryService.uploadFile(photoCouverture);

            // Suppression de l'ancienne couverture
            if (profile.getPublicIdPhotoCouverture() != null) {
                cloudinaryService.deleteFile(profile.getPublicIdPhotoCouverture(), "image");
            }

            profile.setUrlPhotoCouverture(result.url());
            profile.setPublicIdPhotoCouverture(result.publicId());

            profileRepository.save(profile);

            return ResponseEntity.status(HttpStatus.CREATED).body(result.url());

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de la mise à jour de la photo de couverture", HttpStatus.BAD_REQUEST);
        }
    }


    public ResponseEntity<String> deletePhotoCouverture() {

        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

            Profile profile = utilisateur.getProfile();

            cloudinaryService.deleteFile(profile.getPublicIdPhotoCouverture(), "image");

            profile.setUrlPhotoCouverture(null);
            profile.setPublicIdPhotoCouverture(null);

            profileRepository.save(profile);

            return ResponseEntity.ok("Photo de couverture supprimée avec succès !");

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de la suppression de la photo de couverture", HttpStatus.BAD_REQUEST);
        }
    }


    public ResponseEntity<String> addOrUpdateBio(String bio) {

        Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        utilisateur.getProfile().setBio(bio);
        profileRepository.save(utilisateur.getProfile());

        return ResponseEntity.status(HttpStatus.CREATED).body("Bio mise à jour avec succès !");
    }

    public ResponseEntity<String> deleteBio() {

        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            utilisateur.getProfile().setBio(null);
            profileRepository.save(utilisateur.getProfile());

            return ResponseEntity.ok("Bio supprimée avec succès !");

        } catch (Exception e) {
            throw new ApiSocialNetworkException("Erreur lors de la suppression de la bio", HttpStatus.BAD_REQUEST);
        }
    }

}

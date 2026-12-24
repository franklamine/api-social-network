package com.frank.apisocialnetwork.service;

import com.frank.apisocialnetwork.dto.PublicationDTO;
import com.frank.apisocialnetwork.dto.UserSummaryDTO;
import com.frank.apisocialnetwork.entity.Publication;
import com.frank.apisocialnetwork.entity.Utilisateur;
import com.frank.apisocialnetwork.exception.ApiSocialNetworkException;
import com.frank.apisocialnetwork.repository.CommentRepository;
import com.frank.apisocialnetwork.repository.LikePostRepository;
import com.frank.apisocialnetwork.repository.PublicationRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@AllArgsConstructor
@Service
public class PublicationService {
    private final PublicationRepository publicationRepository;
    private final CloudinaryService cloudinaryService;
    private final LikePostRepository likePostRepository;
    private final CommentRepository commentRepository;


    public ResponseEntity<PublicationDTO> creerPublication(String message, MultipartFile photo, MultipartFile video) {
        try {
            Utilisateur utilisateur = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            Publication publication = new Publication();
            publication.setUtilisateur(utilisateur);
            publication.setMessage(message);

            // UPLOAD PHOTO
            if (photo != null && !photo.isEmpty()) {
                if (!photo.getContentType().startsWith("image/")) {
                    throw new ApiSocialNetworkException("Fichier image non valide", HttpStatus.BAD_REQUEST);
                }

                CloudinaryService.UploadResult result = cloudinaryService.uploadFile(photo);
                publication.setUrlPhoto(result.url());
                publication.setPublicIdPhoto(result.publicId());
            }

            // UPLOAD VIDEO
            if (video != null && !video.isEmpty()) {
                if (!video.getContentType().startsWith("video/")) {
                    throw new ApiSocialNetworkException("Fichier vidéo non valide", HttpStatus.BAD_REQUEST);
                }
                CloudinaryService.UploadResult result = cloudinaryService.uploadFile(video);
                publication.setUrlVideo(result.url());
                publication.setPublicIdVideo(result.publicId());
            }

            Publication publicationSauvegardee = publicationRepository.save(publication);

            // Construire le DTO de l'auteur
            UserSummaryDTO author = new UserSummaryDTO(
                    utilisateur.getId(),
                    utilisateur.getNom(),
                    utilisateur.getPrenom(),
                    utilisateur.getEmail(),
                    utilisateur.getProfile().getUrlPhotoProfile()
            );

            // Construire le DTO de la publication
            PublicationDTO publicationDTO = new PublicationDTO(
                    publicationSauvegardee.getId(),
                    publicationSauvegardee.getMessage(),
                    publicationSauvegardee.getUrlPhoto(),
                    publicationSauvegardee.getUrlVideo(),
                    author,
                    0,      // commentCount
                    0,      // likeCount
                    true,   // isAuthor
                    false,  // likedByConnectedUser
                    false,  // followingAuthor
                    publicationSauvegardee.getCreatedAt()
            );

            return new ResponseEntity<>(publicationDTO, HttpStatus.CREATED);

        } catch (ApiSocialNetworkException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiSocialNetworkException("Une erreur est survenue pendant la publication", HttpStatus.BAD_REQUEST
            );
        }
    }

    public ResponseEntity<List<PublicationDTO>> getAllPublications() {

        Utilisateur connectedUser = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        List<PublicationDTO> publicationDTOS = publicationRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(post -> {

                    UserSummaryDTO author = new UserSummaryDTO(
                            post.getUtilisateur().getId(),
                            post.getUtilisateur().getNom(),
                            post.getUtilisateur().getPrenom(),
                            post.getUtilisateur().getEmail(),
                            post.getUtilisateur().getProfile().getUrlPhotoProfile()
                    );

                    return new PublicationDTO(
                            post.getId(),
                            post.getMessage(),
                            post.getUrlPhoto(),
                            post.getUrlVideo(),
                            author,
                            commentRepository.countByPublication(post),
                            likePostRepository.countByPublication(post),
                            post.getUtilisateur().getId().equals(connectedUser.getId()),
                            likePostRepository.existsByUtilisateurAndPublication(connectedUser, post),
                            post.getUtilisateur().getFollowers().contains(connectedUser),
                            post.getCreatedAt()
                    );
                }).collect(Collectors.toList());

        return new ResponseEntity<>(publicationDTOS, HttpStatus.OK);
    }


    public ResponseEntity<List<PublicationDTO>> getAllPublicationsByUserId(Integer userId) {

        Utilisateur connectedUser = (Utilisateur) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        List<PublicationDTO> publicationDTOS = publicationRepository.findByUtilisateurIdOrderByCreatedAtDesc(userId).stream()
                .map(post -> {

                    UserSummaryDTO author = new UserSummaryDTO(
                            post.getUtilisateur().getId(),
                            post.getUtilisateur().getNom(),
                            post.getUtilisateur().getPrenom(),
                            post.getUtilisateur().getEmail(),
                            post.getUtilisateur().getProfile().getUrlPhotoProfile()
                    );

                    return new PublicationDTO(
                            post.getId(),
                            post.getMessage(),
                            post.getUrlPhoto(),
                            post.getUrlVideo(),
                            author,
                            commentRepository.countByPublication(post),
                            likePostRepository.countByPublication(post),
                            post.getUtilisateur().getId().equals(connectedUser.getId()),
                            likePostRepository.existsByUtilisateurAndPublication(connectedUser, post),
                            post.getUtilisateur().getFollowers().contains(connectedUser),
                            post.getCreatedAt()
                    );
                }).collect(Collectors.toList());

        return new ResponseEntity<>(publicationDTOS, HttpStatus.OK);
    }

}

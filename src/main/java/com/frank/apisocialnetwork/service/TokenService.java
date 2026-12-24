package com.frank.apisocialnetwork.service;

import com.frank.apisocialnetwork.entity.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@AllArgsConstructor
@Service
public class TokenService {
    private CustomUserDetailsService customUserDetailsService;


    private long calculExpiration(long duree) {
        return duree * 60 * 1000;
    }

    public String generateToken(String username, boolean isAccessToken) {

        long expiration = isAccessToken ? calculExpiration(15L) : calculExpiration(7L * 24 * 60);
        Utilisateur utilisateur = (Utilisateur) customUserDetailsService.loadUserByUsername(username);
        final Map<String, Object> claims = new HashMap<>(Map.of("nom", utilisateur.getNom(), "prenom", utilisateur.getPrenom(), "roles", utilisateur.getAuthorities()));

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(utilisateur.getUsername())
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    private Key getKey() {
        String ENCRYPTION_KEY = "MaCleSecreteTresLongueQuiFaitAuMoins32Caracteres!";
        final byte[] decoder = Decoders.BASE64.decode(ENCRYPTION_KEY);

        return Keys.hmacShaKeyFor(decoder);
    }

    public String extractUsername(String token) {
        return this.getClaim(token, Claims::getSubject);
    }

    public boolean isTokenExpired(String token) {
        Date expirationDate = getClaim(token, Claims::getExpiration);
        return expirationDate.before(new Date());
    }

    private <T> T getClaim(String token, Function<Claims, T> function) {
        Claims claims = getAllClaims(token);
        return function.apply(claims);
    }

    private Claims getAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(this.getKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public ResponseEntity<Map<String, String>> refreshToken(HttpServletRequest request) {

        // Récupérer les cookies
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            throw new RuntimeException("Aucun cookie trouvé");
        }

        // Récupérer le Refresh Token
        String refreshToken = Arrays.stream(cookies)
                .filter(cookie -> "refreshToken".equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Refresh Token introuvable"));

        if (isTokenExpired(refreshToken)) {
            throw new RuntimeException("le token a expiré");
        }

        String email = this.extractUsername(refreshToken);
        String accessToken = this.generateToken(email, true);
        String newRefreshToken = this.generateToken(email, false);

        // Renouveler le cookie
        ResponseCookie cookie = ResponseCookie.from("refreshToken", newRefreshToken)
                .httpOnly(true)
                .secure(true)
                .path("/frank-api")
                .maxAge(7 * 24 * 60 * 60)
                .sameSite("None")
                .build();

        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(Map.of("accessToken", accessToken));
    }
}

package com.deploymentcontrol.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String SECRET = "clave-solo-para-pruebas-de-al-menos-256-bits-0123456789";

    private static final UserDetails ANA = User.withUsername("ana").password("hash").authorities("ROLE_USER").build();

    private static JwtTokenProvider providerWithExpiration(long expirationMillis) {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpiration", expirationMillis);
        return provider;
    }

    private static SecretKey key() {
        return Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void unTokenGeneradoEsValidoYConservaElUsuario() {
        JwtTokenProvider provider = providerWithExpiration(60_000);

        String token = provider.generateToken(ANA);

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getUsernameFromToken(token)).isEqualTo("ana");
    }

    @Test
    void unTokenExpiradoNoEsValido() {
        JwtTokenProvider provider = providerWithExpiration(60_000);
        String expired = Jwts.builder().subject("ana")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key()).compact();

        assertThat(provider.validateToken(expired)).isFalse();
    }

    @Test
    void unTextoQueNoEsUnJwtNoEsValido() {
        assertThat(providerWithExpiration(60_000).validateToken("no-es-un-jwt")).isFalse();
    }

    @Test
    void unTokenSinFirmaNoEsValido() {
        String unsigned = Jwts.builder().subject("ana").compact();

        assertThat(providerWithExpiration(60_000).validateToken(unsigned)).isFalse();
    }

    @Test
    void unTokenVacioNoEsValido() {
        assertThat(providerWithExpiration(60_000).validateToken("")).isFalse();
    }
}

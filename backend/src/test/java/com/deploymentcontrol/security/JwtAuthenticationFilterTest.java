package com.deploymentcontrol.security;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private UserDetailsServiceImpl userDetailsService;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private static MockHttpServletRequest requestWith(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        return request;
    }

    @Test
    void conTokenValidoAutenticaConLasAuthoritiesDelUsuario() throws ServletException, IOException {
        UserDetails admin = User.withUsername("root").password("hash").authorities("ROLE_ADMIN").build();
        when(jwtTokenProvider.validateToken("tok")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("tok")).thenReturn("root");
        when(userDetailsService.loadUserByUsername("root")).thenReturn(admin);

        filter.doFilter(requestWith("Bearer tok"), response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getName()).isEqualTo("root");
        assertThat(authentication.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void sinCabeceraNoAutenticaYSigueLaCadena() throws ServletException, IOException {
        filter.doFilter(requestWith(null), response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
        verifyNoInteractions(jwtTokenProvider, userDetailsService);
    }

    @Test
    void conTokenInvalidoNoAutentica() throws ServletException, IOException {
        when(jwtTokenProvider.validateToken("malo")).thenReturn(false);

        filter.doFilter(requestWith("Bearer malo"), response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void siFallaLaCargaDelUsuarioNoAutenticaYSigueLaCadena() throws ServletException, IOException {
        when(jwtTokenProvider.validateToken("tok")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("tok")).thenReturn("fantasma");
        when(userDetailsService.loadUserByUsername("fantasma")).thenThrow(new IllegalStateException("sin base"));

        filter.doFilter(requestWith("Bearer tok"), response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }
}

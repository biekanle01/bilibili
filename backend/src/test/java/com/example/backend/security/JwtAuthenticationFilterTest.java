package com.example.backend.security;

import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private UserMapper userMapper;
    private JwtService jwtService;
    private SessionValidator sessionValidator;
    private TokenBlacklistService tokenBlacklistService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("0123456789abcdef0123456789abcdef");
        properties.setIssuer("bilibili-backend");
        properties.setExpireSeconds(3600);
        jwtService = new JwtService(properties);
        userMapper = mock(UserMapper.class);
        sessionValidator = mock(SessionValidator.class);
        when(sessionValidator.isActive(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        tokenBlacklistService = mock(TokenBlacklistService.class);
        when(tokenBlacklistService.isRevoked(org.mockito.ArgumentMatchers.anyString())).thenReturn(false);
        filter = new JwtAuthenticationFilter(jwtService, userMapper, sessionValidator, tokenBlacklistService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validToken_shouldEstablishAuthentication() throws Exception {
        when(userMapper.selectById(7L)).thenReturn(new User());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get()).isNotNull();
        assertThat(captured.get().getName()).isEqualTo("7");
    }

    @Test
    void normalUser_shouldOnlyHaveUserRole() throws Exception {
        User user = new User();
        user.setRole("USER");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_USER");
    }

    @Test
    void adminUser_shouldHaveAdminRoleFromDatabase() throws Exception {
        User user = new User();
        user.setRole("ADMIN");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void superAdminUser_shouldHaveAdminAndSuperAdminRoles() throws Exception {
        User user = new User();
        user.setRole("SUPER_ADMIN");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    @Test
    void bannedUser_shouldNotEstablishAuthentication() throws Exception {
        User user = new User();
        user.setRole("USER");
        user.setStatus("BANNED");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void unknownRole_shouldOnlyHaveUserRole() throws Exception {
        User user = new User();
        user.setRole("UNKNOWN");
        when(userMapper.selectById(7L)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get().getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_USER");
    }

    @Test
    void invalidToken_shouldContinueAnonymously() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer broken-token");
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get()).isNull();
        verify(userMapper, never()).selectById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void deletedUser_shouldContinueAnonymously() throws Exception {
        when(userMapper.selectById(7L)).thenReturn(null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(7L));
        AtomicReference<Authentication> captured = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), capturingChain(captured));

        assertThat(captured.get()).isNull();
    }

    private FilterChain capturingChain(AtomicReference<Authentication> captured) {
        return (request, response) -> captured.set(SecurityContextHolder.getContext().getAuthentication());
    }
}

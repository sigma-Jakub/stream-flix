package com.streamflix.api.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public class TokenAuthenticationFilter extends OncePerRequestFilter
{
    private static final String REQUEST_HEADER = "Authorization";
    private static final String TOKEN_TYPE = "Bearer ";
    private static final String AUTHORITY_PREFIX = "ROLE_";
    private final AuthRepository authRepository;
    private final TokenGenerator tokenGenerator;

    public TokenAuthenticationFilter(AuthRepository authRepository, TokenGenerator tokenGenerator)
    {
        this.authRepository = authRepository;
        this.tokenGenerator = tokenGenerator;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException
    {
        String requestHeader = request.getHeader(REQUEST_HEADER);

        if (requestHeader != null && requestHeader.startsWith(TOKEN_TYPE))
        {
            String token = requestHeader.substring(TOKEN_TYPE.length());
            String hash = this.tokenGenerator.hash(token);
            Optional<TokenAccount> account = this.authRepository.findAccountByTokenHash(hash);

            if (account.isPresent())
            {
                SimpleGrantedAuthority authority = new SimpleGrantedAuthority(AUTHORITY_PREFIX + account.get().role().toUpperCase());

                Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(String
                        .valueOf(account.get().accountId()), null, List.of(authority));

                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }
}

package com.streamflix.api.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

@Component
public class PwnedPasswordsClient
{
    private static final Logger LOGGER = LoggerFactory.getLogger(PwnedPasswordsClient.class);
    private final RestClient restClient;

    public PwnedPasswordsClient()
    {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));

        this.restClient = RestClient.builder()
                .baseUrl("https://api.pwnedpasswords.com")
                .requestFactory(factory)
                .build();
    }

    private String pwnedFor(String prefix)
    {
        return this.restClient.get()
                .uri("/range/{prefix}", prefix)
                .retrieve()
                .body(String.class);
    }

    public boolean isLeaked(String password)
    {
        String hash = sha1Hex(password);
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);

        try
        {
            String response = this.pwnedFor(prefix);
            return response.lines().anyMatch(l -> l.startsWith(suffix + ":"));
        }
        catch (RestClientException ex)
        {
            LOGGER.warn("Pwned Passwords check skipped, password accepted", ex);
        }

        return false;
    }

    private String sha1Hex(String password)
    {
        try
        {
            return HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-1")
                    .digest(password.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException ex)
        {
            throw new IllegalStateException("SHA-1 not available", ex);
        }
    }
}

package com.aplication.rest.SpringBootRest.security.configsecurity;


import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.resource.OAuth2ResourceServerConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true) // habilitar la seguridad a nivel de metodo
public class SecurityConfig {

    @Autowired
    private RsaKeysConfig rsaKeysConfig;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private KeyPair keyPair;

    /**
     * RSA key pair used to sign and verify JWTs.
     * Uses the keys configured in rsa.public-key / rsa.private-key (for example
     * RSA_PUBLICKEY=file:/keys/pub.pem). When they are not configured, a key pair
     * is generated at startup so no private key ever has to live in the repository.
     * Generated keys change on every restart, which invalidates issued tokens.
     */
    private synchronized KeyPair keyPair() {
        if (keyPair == null) {
            if (rsaKeysConfig.publicKey() != null && rsaKeysConfig.privateKey() != null) {
                keyPair = new KeyPair(rsaKeysConfig.publicKey(), rsaKeysConfig.privateKey());
            } else {
                try {
                    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                    generator.initialize(2048);
                    keyPair = generator.generateKeyPair();
                    log.warn("No RSA keys configured: generated an ephemeral key pair. Tokens will not survive a restart.");
                } catch (NoSuchAlgorithmException e) {
                    throw new IllegalStateException("RSA is not available", e);
                }
            }
        }
        return keyPair;
    }



    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    // UserDetailsService permite cargar la informacion sobre los usuarios
    // DaoAuthenticationProvider es un proveedor de autenticacion que verifica usuarios y claves
    @Bean
    public AuthenticationManager authenticationManager (UserDetailsService userDetailsService){
        var authProvider = new DaoAuthenticationProvider();
        authProvider.setPasswordEncoder(passwordEncoder); // como se codifican las claves
        authProvider.setUserDetailsService(userDetailsService);
        return new ProviderManager(authProvider);
    }



    @Bean
    public InMemoryUserDetailsManager inMemoryUserDetailsManager (){
        return new InMemoryUserDetailsManager(
               User.withUsername("user").password(passwordEncoder.encode("1234")).authorities("USER").build(),
                User.withUsername("user2").password(passwordEncoder.encode("1234")).authorities("USER").build(),
                User.withUsername("user3").password(passwordEncoder.encode("1234")).authorities("USER", "ADMIN").build()
        );
    }


    @Bean
    public SecurityFilterChain filterChain (HttpSecurity httpSecurity) throws Exception {
        return httpSecurity
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth-> auth.
                        requestMatchers("/token/**",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/swagger-config**",
                                "/api-docs/**",
                                "/swagger-ui-bundle.js**"
                        ).permitAll())
                .authorizeHttpRequests(// congiguramos la autorizacion para las peticiones Http
                        (auth) ->auth.anyRequest().authenticated()
                )
                .sessionManagement((sess) ->sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //Configura el servidor de recursos para usar JWT como mecanismo de autenticacion
                //.oauth2ResourceServer((oauth2 )-> oauth2.jwt(Customizer.withDefaults()))
                .oauth2ResourceServer(OAuth2ResourceServerConfigurer::jwt)
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    // Decodificar y validar tokens JWT entrantes ( Usan la clave publica)
    @Bean
    JwtDecoder jwtDecoder(){
        return NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair().getPublic()).build();
    }


    // Genera y Firma los tokens JWT Salientes (clave privada y publica)
    @Bean
    JwtEncoder jwtEncoder (){
        JWK jwk = new RSAKey.Builder((RSAPublicKey) keyPair().getPublic()).privateKey(keyPair().getPrivate()).build();
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(jwk));
        return  new NimbusJwtEncoder(jwkSource);
    }

}

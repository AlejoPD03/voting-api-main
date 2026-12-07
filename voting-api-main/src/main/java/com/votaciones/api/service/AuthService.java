package com.votaciones.api.service;

import com.votaciones.api.dto.AuthResponse;
import com.votaciones.api.dto.LoginRequest;
import com.votaciones.api.dto.RegisterRequest;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.model.User;
import com.votaciones.api.model.Voter;
import com.votaciones.api.repository.CandidateRepository;
import com.votaciones.api.repository.UserRepository;
import com.votaciones.api.repository.VoterRepository;
import com.votaciones.api.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final VoterRepository voterRepository;
    private final CandidateRepository candidateRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final CaptchaService captchaService;
    private final IdPhotoValidator idPhotoValidator;

    public AuthService(UserRepository userRepository,
            VoterRepository voterRepository,
            CandidateRepository candidateRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            CaptchaService captchaService,
            IdPhotoValidator idPhotoValidator) {
        this.userRepository = userRepository;
        this.voterRepository = voterRepository;
        this.candidateRepository = candidateRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.captchaService = captchaService;
        this.idPhotoValidator = idPhotoValidator;
    }

    @Transactional
    public AuthResponse registerVoter(RegisterRequest request, String clientIp) {
        // Defensa 1 anti-bots: Honeypot (si viene con texto, es un bot)
        if (request.getWebsite() != null && !request.getWebsite().isBlank()) {
            throw new BusinessRuleException("Registro rechazado por verificacion anti-bot");
        }

        // Defensa 3 anti-bots: Validacion de CAPTCHA Cloudflare Turnstile
        captchaService.verifyToken(request.getCaptchaToken(), clientIp);

        String cleanEmail = request.getEmail().trim().toLowerCase();
        String cleanName = request.getName().trim();
        String cleanDocument = request.getDocumentNumber().trim();

        if (userRepository.existsByEmail(cleanEmail) || voterRepository.existsByEmail(cleanEmail)) {
            throw new BusinessRuleException("Ya existe un usuario registrado con ese email");
        }

        if (voterRepository.existsByDocumentNumber(cleanDocument)) {
            throw new BusinessRuleException("Ya existe un votante registrado con ese numero de cedula");
        }

        if (candidateRepository.findByNameIgnoreCase(cleanName).isPresent()) {
            throw new BusinessRuleException("La persona ya esta registrada como candidato y no puede ser votante");
        }

        // Valida formato, magic bytes y peso maximo (2 MB) de la foto de la cedula
        String validPhoto = idPhotoValidator.validateAndNormalize(request.getIdPhotoData());

        // Queda en estado PENDING hasta que un administrador revise su cedula y lo
        // apruebe
        Voter voter = voterRepository.save(new Voter(
                cleanName,
                cleanEmail,
                cleanDocument,
                validPhoto,
                Voter.STATUS_PENDING));

        User user = new User(
                cleanName,
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                "VOTER",
                voter.getId());
        userRepository.save(user);

        String token = jwtService.generateToken(user.getEmail(), user.getRole());
        return new AuthResponse(
                token,
                user.getEmail(),
                user.getRole(),
                voter.getId(),
                voter.getApprovalStatus(),
                voter.getRejectionReason());
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword()));

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessRuleException("Usuario no encontrado"));

        String token = jwtService.generateToken(user.getEmail(), user.getRole());
        return buildAuthResponse(token, user);
    }

    public AuthResponse getCurrentUserStatus(String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new BusinessRuleException("Usuario autenticado no encontrado"));
        return buildAuthResponse(null, user);
    }

    private AuthResponse buildAuthResponse(String token, User user) {
        String approvalStatus = null;
        String rejectionReason = null;

        if (user.getVoterId() != null && !user.getVoterId().isBlank()) {
            Voter voter = voterRepository.findById(user.getVoterId()).orElse(null);
            if (voter != null) {
                approvalStatus = voter.getApprovalStatus();
                rejectionReason = voter.getRejectionReason();
            }
        }

        return new AuthResponse(
                token,
                user.getEmail(),
                user.getRole(),
                user.getVoterId(),
                approvalStatus,
                rejectionReason);
    }
}
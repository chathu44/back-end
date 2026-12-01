package com.bit.backend.services.impl;


import com.bit.backend.dtos.CredentialsDto;
import com.bit.backend.dtos.SignUpDto;
import com.bit.backend.dtos.UserDto;
import com.bit.backend.entities.UserEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.UserMapper;
import com.bit.backend.repositories.UserRepository;
import com.bit.backend.services.UserServiceI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.CharBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService implements UserServiceI {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("^[\\p{L}\\p{M}][\\p{L}\\p{M}\\s.'’\\-]*$");
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    private static AppException invalid(String message) {
        return new AppException(message, HttpStatus.BAD_REQUEST);
    }

    private static String requiredText(String value, int min, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() < min || text.length() > max) {
            throw invalid(label + " must contain " + min + " to " + max + " characters.");
        }
        return text;
    }

    private static String personName(String value, int max, String label) {
        String text = requiredText(value, 2, max, label);
        if (!PERSON_NAME_PATTERN.matcher(text).matches()) {
            throw invalid(label + " may contain letters, spaces, initials, apostrophes and hyphens only.");
        }
        return text;
    }

    @Override
    public UserDto login(CredentialsDto credentialsDto) {
        logger.debug("Entering login...");
        if (credentialsDto == null || credentialsDto.login() == null
                || credentialsDto.login().trim().isEmpty()
                || !credentialsDto.login().trim().matches("^[A-Za-z0-9._-]{3,50}$")
                || credentialsDto.password() == null || credentialsDto.password().length == 0
                || credentialsDto.password().length > 72) {
            throw new AppException("Login ID and password are required.", HttpStatus.BAD_REQUEST);
        }
        UserEntity userEntity = userRepository.findByLogin(credentialsDto.login().trim())
                .orElseThrow(() -> new AppException("Unknown UserEntity", HttpStatus.NOT_FOUND));

        if (passwordEncoder.matches(CharBuffer.wrap(credentialsDto.password()), userEntity.getPassword())) {
            return userMapper.toUserDto(userEntity);
        }
        throw new AppException("Invalid password", HttpStatus.BAD_REQUEST);
    }

    @Override
    public UserDto register(SignUpDto signUpDto) {
        validateSignUp(signUpDto);
        Optional<UserEntity> existing = userRepository.findByLogin(signUpDto.login().trim());
        if (existing.isPresent()) {
            throw new AppException("UserEntity Already Exists", HttpStatus.BAD_REQUEST);
        }

        SignUpDto normalized = new SignUpDto(
                signUpDto.firstName().trim(), signUpDto.lastName().trim(),
                signUpDto.login().trim(), signUpDto.password());
        UserEntity userEntity = userMapper.signUpToUser(normalized);
        userEntity.setPassword(passwordEncoder.encode(CharBuffer.wrap(signUpDto.password())));
        UserEntity savedUserEntity = userRepository.save(userEntity);
        if (savedUserEntity.getCreatedBy() == null) {
            savedUserEntity.setCreatedBy(savedUserEntity.getId());
            savedUserEntity = userRepository.save(savedUserEntity);
        }
        return userMapper.toUserDto(savedUserEntity);
    }

    private void validateSignUp(SignUpDto dto) {
        if (dto == null) throw new AppException("Registration details are required.", HttpStatus.BAD_REQUEST);
        personName(dto.firstName(), 80, "First name");
        personName(dto.lastName(), 80, "Last name");
        String login = dto.login() == null ? "" : dto.login().trim();
        if (!login.matches("^[A-Za-z0-9._-]{3,50}$")) {
            throw new AppException("Login must be 3-50 characters and use letters, numbers, dots, underscores or hyphens.", HttpStatus.BAD_REQUEST);
        }
        String password = dto.password() == null ? "" : new String(dto.password());
        if (password.length() < 8 || password.length() > 72
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*[a-z].*")
                || !password.matches(".*[0-9].*")) {
            throw new AppException("Password must be 8-72 characters and include uppercase, lowercase and a number.", HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public List<Integer> getAuthIds(long userId) {
        List<Integer> authIds = userRepository.findAuthIdsByUserId(userId);
        return authIds != null ? authIds : Collections.emptyList();
    }

}

package com.training.userregistration.service;

import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.dto.UserResponse;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import com.training.userregistration.model.User;
import com.training.userregistration.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        User user = new User();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setMobileNumber(request.getMobileNumber());

        try {
            return toResponse(userRepository.save(user));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException("An account with this email already exists");
        }
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    public UserResponse getUserById(Long id) {
        return toResponse(findUser(id));
    }

    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = findUser(id);
        String email = request.getEmail().trim().toLowerCase();

        userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateEmailException("That email is already used by another user");
            }
        });

        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setEmail(email);
        user.setMobileNumber(request.getMobileNumber());

        try {
            return toResponse(userRepository.save(user));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException("That email is already used by another user");
        }
    }

    public void deleteUser(Long id) {
        userRepository.delete(findUser(id));
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private UserResponse toResponse(User user) {
        // Never include the password hash in an API response.
        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getMobileNumber(),
                user.getCreatedAt()
        );
    }
}

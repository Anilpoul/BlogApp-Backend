package com.blogapp.services.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import com.blogapp.exceptions.EmailAlreadyExistsException;
import com.blogapp.exceptions.ResourceNotFoundException;
import com.blogapp.models.User;
import com.blogapp.models.Role;
import com.blogapp.payloads.*;
import com.blogapp.repositories.UserRepo;
import com.blogapp.services.UserService;
import com.blogapp.mapper.BlogMapper;
import com.blogapp.security.Ownership;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepo userRepo;
    private final com.blogapp.repositories.CategoryRepo categories;

    private void applyCategories(User user, Set<Integer> ids) {
        if (ids == null) return;
        if (categories.findAllById(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Unknown category");
        }
        user.getCategoryIds().clear();
        user.getCategoryIds().addAll(ids);
    }
    private final BlogMapper mapper;
    private final PasswordEncoder encoder;

    @Override
    @Transactional
    public UserDto createUser(RegisterRequest userDto) {
        if (userRepo.findByEmail(userDto.email()).isPresent()) {
            throw new EmailAlreadyExistsException("Email already registered");
        }

        User user = new User();
        applyCategories(user, userDto.categoryIds());
        user.setEmail(userDto.email());
        user.setName(userDto.name());
        user.setAbout(userDto.about());
        user.setPassword(encoder.encode(userDto.password()));
        user.setRoles(new java.util.HashSet<>(Set.of(Role.ROLE_USER)));

        User savedUser = this.userRepo.save(user);
        return mapper.profile(savedUser);
    }

    @Override
    @Transactional
    public UserDto updateUser(UpdateUserRequest userDto, Integer userId) {
        Ownership.requireOwnerOrAdmin(userId);
        User user = this.userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        applyCategories(user, userDto.categoryIds());
        // Legacy clients may echo the login email, but cannot replace it.
        if (userDto.email() != null && !user.getEmail().equals(userDto.email())) {
            throw new IllegalArgumentException("Login email cannot be changed");
        }
        user.setName(userDto.name());

        if (userDto.password() != null && !userDto.password().isEmpty()) {
            user.setPassword(encoder.encode(userDto.password()));
            user.setSessionVersion(user.getSessionVersion() + 1);
        }

        user.setAbout(userDto.about());

        User updatedUser = this.userRepo.save(user);
        return mapper.profile(updatedUser);
    }

    @Override
    public UserDto getUserById(Integer userId) {
        User user = this.userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        return mapper.profile(user);
    }

    @Override
    public List<UserDto> getAllUsers() {
        List<User> users = this.userRepo.findAll();
        return users.stream().map(mapper::profile).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteUser(Integer userId) {
        User user = this.userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        this.userRepo.delete(user);
    }

    @Override
    public List<UserDto> getUsersByRole(String role) {
        List<User> users = userRepo.findByRoles(Role.valueOf(role.toUpperCase()));
        return users.stream().map(mapper::profile).collect(Collectors.toList());
    }
}

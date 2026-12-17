package com.blogapp.services;

import com.blogapp.payloads.*;
import java.util.List;

public interface UserService {
    UserDto createUser(RegisterRequest user);
    UserDto updateUser(UpdateUserRequest user, Integer userId);
    UserDto getUserById(Integer userId);
    List<UserDto> getAllUsers();
    void deleteUser(Integer userId);

    List<UserDto> getUsersByRole(String role);
}

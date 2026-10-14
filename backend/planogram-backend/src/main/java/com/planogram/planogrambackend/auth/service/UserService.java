package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.CreateUserRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateUserRequest;
import com.planogram.planogrambackend.auth.dto.response.UserResponse;
import com.planogram.planogrambackend.auth.dto.request.UserStatusRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateProfileRequest;
import com.planogram.planogrambackend.auth.dto.request.ChangePasswordRequest;

import java.util.List;

public interface UserService {

    UserResponse createUser(CreateUserRequest request);

    List<UserResponse> getAllUsers();

    UserResponse getUserById(String userId);

    UserResponse updateUser(
            String userId,
            UpdateUserRequest request
    );

    UserResponse updateUserStatus(
            String userId,
            UserStatusRequest request
    );

    void deleteUser(String userId);

    UserResponse getCurrentUser();

    UserResponse updateCurrentProfile(UpdateProfileRequest request);

    void changeCurrentPassword(ChangePasswordRequest request);
}

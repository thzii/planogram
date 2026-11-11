package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.ChangePasswordRequest;
import com.planogram.planogrambackend.auth.dto.request.CreateUserRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateProfileRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateUserRequest;
import com.planogram.planogrambackend.auth.dto.request.UserStatusRequest;
import com.planogram.planogrambackend.auth.dto.response.UserResponse;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;

import java.util.List;

public interface UserService {

    PageResponse<UserResponse> getUsersPage(StatusPageQuery query);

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

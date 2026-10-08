package com.planogram.planogrambackend.auth.mapper;

import com.planogram.planogrambackend.auth.dto.request.CreateUserRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateUserRequest;
import com.planogram.planogrambackend.auth.dto.response.UserResponse;
import com.planogram.planogrambackend.auth.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface UserMapper {


    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "orgId", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "lastLoginAt", ignore = true)
    @Mapping(target = "refreshToken", ignore = true)
    @Mapping(target = "refreshTokenExpiry", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    User toEntity(CreateUserRequest request);

    UserResponse toResponse(User entity);


    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "orgId", ignore = true)
    @Mapping(target = "username", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "lastLoginAt", ignore = true)
    @Mapping(target = "refreshToken", ignore = true)
    @Mapping(target = "refreshTokenExpiry", ignore = true)
    @Mapping(target = "isActive", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    void updateEntityFromRequest(
            UpdateUserRequest request,
            @MappingTarget User entity
    );
}

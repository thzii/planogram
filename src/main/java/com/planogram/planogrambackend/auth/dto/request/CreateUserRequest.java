package com.planogram.planogrambackend.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateUserRequest {

    @NotBlank(message = "Username không được để trống")
    @Size(max = 100, message = "Username không được vượt quá 100 ký tự")
    private String username;

    @NotBlank(message = "Password không được để trống")
    @Size(
            min = 6,
            max = 100,
            message = "Password phải từ 6 đến 100 ký tự"
    )
    private String password;

    @NotBlank(message = "Full name không được để trống")
    @Size(
            max = 255,
            message = "Full name không được vượt quá 255 ký tự"
    )
    private String fullName;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(
            max = 255,
            message = "Email không được vượt quá 255 ký tự"
    )
    private String email;

    @Size(
            max = 50,
            message = "Phone không được vượt quá 50 ký tự"
    )
    private String phone;

    @NotBlank(message = "Role không được để trống")
    private String role;

    @NotNull(message = "isActive không được null")
    private Boolean isActive;
}
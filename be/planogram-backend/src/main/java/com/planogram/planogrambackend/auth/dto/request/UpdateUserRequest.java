package com.planogram.planogrambackend.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUserRequest {

    @NotBlank(message = "Full name không được để trống")
    @Size(
            max = 200,
            message = "Full name must not exceed 200 characters"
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
            max = 30,
            message = "Phone must not exceed 30 characters"
    )
    private String phone;

    @NotBlank(message = "Role không được để trống")
    private String role;
}

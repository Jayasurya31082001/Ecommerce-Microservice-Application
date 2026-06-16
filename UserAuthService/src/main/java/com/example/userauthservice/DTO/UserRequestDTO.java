package com.example.userauthservice.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "DTO for creating/updating user")
public class UserRequestDTO {

    @NotBlank(message = "Username is required")
    @Schema(description = "Username of the user", example = "john_doe", required = true)
    private String username;

    @Email(message = "Email should be valid")
    @NotBlank(message = "Email is required")
    @Schema(description = "Email address of the user", example = "john@example.com", required = true)
    private String email;

    @NotBlank(message = "Password is required")
    @Schema(description = "Password for the user account (will be encrypted)", example = "SecurePass123!", required = true)
    private String password;
}

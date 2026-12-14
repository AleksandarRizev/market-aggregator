package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.model.Role;
import com.aleksandar.marketaggregator.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Внесете име") @Size(max = 100, message = "Името е предолго") String firstName,
            @NotBlank(message = "Внесете презиме") @Size(max = 100, message = "Презимето е предолго") String lastName,
            @NotBlank(message = "Внесете е-пошта") @Email(message = "Невалидна е-пошта") @Size(max = 255) String email,
            @NotBlank(message = "Внесете лозинка")
            @Size(min = 8, max = 100, message = "Лозинката мора да има најмалку 8 знаци")
            @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).+$", message = "Лозинката мора да содржи букви и бројки")
            String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "Внесете е-пошта") String email,
            @NotBlank(message = "Внесете лозинка") String password) {
    }

    public record UserDto(Long id, String email, String firstName, String lastName, Role role, Instant createdAt) {

        public static UserDto of(User user) {
            return new UserDto(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                    user.getRole(), user.getCreatedAt());
        }
    }

    public record AuthResponse(String accessToken, long expiresIn, UserDto user) {
    }
}

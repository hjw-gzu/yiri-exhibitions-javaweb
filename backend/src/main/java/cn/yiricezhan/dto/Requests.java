package cn.yiricezhan.dto;

import cn.yiricezhan.security.Role;
import cn.yiricezhan.validation.Utf8Password;

import jakarta.validation.constraints.*;

public final class Requests {
    private Requests() {}

    public record Register(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,64}") String username,
            @NotBlank @Size(max = 80) String displayName,
            @Utf8Password String password) {}

    public record Login(
            @NotBlank @Size(max = 64) String username,
            @NotBlank @Size(max = 128) String password) {}

    public record UserUpdate(
            @NotNull @Min(0) Integer expectedVersion,
            Role role,
            Boolean enabled,
            @NotBlank @Size(max = 500) String reason) {}
}

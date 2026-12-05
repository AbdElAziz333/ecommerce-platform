package com.aziz.gateway.dto.response;

import com.aziz.gateway.model.User;
import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.enums.Role;

public record UserDto(Long id, String firstName, String lastName, String email,
                      String phoneNumber, Role role, Language preferredLanguage) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(),
                u.getPhoneNumber(), u.getRole(), u.getPreferredLanguage());
    }
}
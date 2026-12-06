package com.aziz.gateway;

import com.aziz.gateway.model.Address;
import com.aziz.gateway.model.User;
import com.aziz.gateway.util.enums.City;
import org.springframework.test.util.ReflectionTestUtils;

public final class TestData {
    private TestData() {}

    public static User user(Long id, String email) {
        User u = User.register("John", "Doe", email, "hash", "01012345678");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    public static User admin(Long id, String email) {
        User u = user(id, email);
        u.makeAdmin();
        return u;
    }

    public static Address address(Long id, User owner, String label, boolean defaultShipping) {
        Address a = new Address(owner, label, "12 Nile St", City.CAIRO, "Cairo", "11511", defaultShipping);
        ReflectionTestUtils.setField(a, "id", id);
        return a;
    }
}
